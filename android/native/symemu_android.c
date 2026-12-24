/*
 * SymEmu: the JNI side of libsymemu-qemu.so, the QEMU engine of the app (android-hosted/, class
 * com.symemu.android.Qemu). Compiled into QEMU only by android/native/build.sh. Made from qembian's
 * syborg_android.c (the "QEMU in an app" proof of concept) and extended for every board of the tree:
 *   - a display listener that shows the board's QEMU console in the app's window (phones whose screen is a plain
 *     frame buffer: S60 1st to 5th Edition, UIQ); boards that present through syborg-gl (present=window) get the window;
 *   - touch as fingers (syborg-pointer) or as QEMU's absolute pointer (the UIQ phones and the Nokia 7710);
 *   - an end state the app can poll instead of exit(): the app closes the emulator screen itself.
 * QEMU runs on its own thread in the app's ":qemu" process. Everything that touches QEMU state runs on QEMU's main
 * loop (a bottom half), never on the Java threads; the window belongs to the presenter thread.
 * Save states need nothing here: the app talks QMP over a private UNIX socket (Qmp.kt, SaveStates.kt).
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
#include "qemu/osdep.h"
#include "qemu/error-report.h"
#include "qemu/main-loop.h"
#include "qemu-main.h"
#include "qemu/aio.h"
#include "system/system.h"
#include "system/runstate.h"
#include "system/replay.h"
#include "ui/console.h"
#include "ui/surface.h"
#include "ui/input.h"
#include "qom/object.h"
#include "qapi/util.h"
#include "qapi/qapi-types-ui.h"
#include "syborg.h"
#include <jni.h>
#include <android/log.h>
#include <android/native_window_jni.h>
#include <pthread.h>
#include <sys/resource.h>

#define TAG "SymEmu"
#define JFN(name) JNICALL Java_com_symemu_android_Qemu_##name

/* bionic has no POSIX shared memory; QEMU's memory backends that ask for it fail cleanly */
int shm_open(const char *name, int flags, mode_t mode)
{
    errno = ENOSYS;
    return -1;
}

int shm_unlink(const char *name)
{
    errno = ENOSYS;
    return -1;
}

/* ---- QEMU's stderr and stdout into the run's log file and logcat (one line per message) */
static int log_file = -1;

static void log_line(char *s, size_t len)
{
    s[len] = 0;
    __android_log_write(ANDROID_LOG_INFO, TAG, s);
    if (log_file >= 0) {
        s[len] = '\n';
        if (write(log_file, s, len + 1) < 0) {
            close(log_file);            /* storage full: logcat goes on */
            log_file = -1;
        }
        s[len] = 0;
    }
}

static void *log_pump(void *arg)
{
    int fd = (int)(intptr_t)arg;
    char buf[1024];
    size_t len = 0;
    for (;;) {
        ssize_t n = read(fd, buf + len, sizeof(buf) - 1 - len);
        if (n <= 0) {
            return NULL;
        }
        len += n;
        char *start = buf, *nl;
        while ((nl = memchr(start, '\n', buf + len - start))) {
            log_line(start, nl - start);
            start = nl + 1;
        }
        len -= start - buf;
        memmove(buf, start, len);
        if (len == sizeof(buf) - 1) {
            log_line(buf, len);
            len = 0;
        }
    }
}

static void log_redirect(const char *path)
{
    int p[2];
    pthread_t t;
    log_file = open(path, O_WRONLY | O_CREAT | O_TRUNC | O_CLOEXEC, 0660);
    if (pipe(p) == 0) {
        dup2(p[1], 1);
        dup2(p[1], 2);
        close(p[1]);
        setvbuf(stdout, NULL, _IOLBF, 0);
        setvbuf(stderr, NULL, _IONBF, 0);
        pthread_create(&t, NULL, log_pump, (void *)(intptr_t)p[0]);
        pthread_detach(t);
    }
}

/* ---- the picture: the console's surface is copied on QEMU's main loop into `frame`; the presenter thread converts
   it into the window, so a window that waits for the panel never holds QEMU's lock */
static pthread_mutex_t pic_lock = PTHREAD_MUTEX_INITIALIZER;     /* frame, pic_*, pic_win */
static pthread_cond_t pic_cond = PTHREAD_COND_INITIALIZER;
static pthread_mutex_t win_lock = PTHREAD_MUTEX_INITIALIZER;     /* held while a frame is written into the window */
static uint32_t *frame;
static size_t frame_cap;
static int pic_w, pic_h;
static bool pic_dirty;
static ANativeWindow *pic_win;
static int pic_scale = 1;               /* whole-number pixel size of the window's buffers (sharp pixels) */
static bool window_is_gl;               /* syborg-gl presents into the window (present=window) */
static uint64_t frames_shown;
static bool surface_changed;            /* main loop only: something was drawn since the last refresh */
static DisplaySurface *con_surface;     /* main loop only */

static void present_one(ANativeWindow *w, const uint32_t *src, int sw, int sh, int k)
{
    ANativeWindow_Buffer b;
    /* not RGBX_8888, although nothing is transparent: an Android 12 with software graphics (redroid's) shows that one black */
    ANativeWindow_setBuffersGeometry(w, sw * k, sh * k, WINDOW_FORMAT_RGBA_8888);
    if (ANativeWindow_lock(w, &b, NULL) != 0) {
        return;
    }
    int dw = MIN(b.width, sw * k), dh = MIN(b.height, sh * k);
    uint32_t *out = b.bits;
    for (int y = 0; y < dh; y++) {
        uint32_t *o = out + (size_t)y * b.stride;
        if (k > 1 && y % k) {           /* the same picture line again */
            memcpy(o, o - b.stride, (size_t)dw * 4);
            continue;
        }
        const uint32_t *i = src + (size_t)(y / k) * sw;
        if (k == 1) {
            for (int x = 0; x < dw; x++) {          /* 0x00RRGGBB -> R, G, B, A bytes */
                uint32_t p = i[x];
                o[x] = 0xff000000u | (p & 0xff00) | (p >> 16 & 0xff) | (p & 0xff) << 16;
            }
        } else {
            for (int x = 0; x < dw; x++) {
                uint32_t p = i[x / k];
                o[x] = 0xff000000u | (p & 0xff00) | (p >> 16 & 0xff) | (p & 0xff) << 16;
            }
        }
    }
    ANativeWindow_unlockAndPost(w);
    qatomic_inc(&frames_shown);
}

static void *presenter(void *unused)
{
    uint32_t *mine = NULL;
    size_t cap = 0;
    pthread_setname_np(pthread_self(), "sym-present");
    for (;;) {
        pthread_mutex_lock(&pic_lock);
        while (!pic_dirty || !pic_win || !pic_w) {
            pthread_cond_wait(&pic_cond, &pic_lock);
        }
        int w = pic_w, h = pic_h, k = pic_scale;
        size_t need = (size_t)w * h;
        if (need > cap) {
            g_free(mine);
            mine = g_new(uint32_t, need);
            cap = need;
        }
        memcpy(mine, frame, need * 4);
        pic_dirty = false;
        ANativeWindow *win = pic_win;
        ANativeWindow_acquire(win);
        pthread_mutex_unlock(&pic_lock);
        pthread_mutex_lock(&win_lock);
        /* the surface may have gone while this thread waited: setWindow swapped it under pic_lock */
        pthread_mutex_lock(&pic_lock);
        bool same = win == pic_win;
        pthread_mutex_unlock(&pic_lock);
        if (same) {
            present_one(win, mine, w, h, k);
        }
        pthread_mutex_unlock(&win_lock);
        ANativeWindow_release(win);
    }
    return NULL;
}

static void con_update(DisplayChangeListener *dcl, int x, int y, int w, int h)
{
    surface_changed = true;
}

static void con_switch(DisplayChangeListener *dcl, DisplaySurface *s)
{
    con_surface = s;
    surface_changed = true;
}

static void con_refresh(DisplayChangeListener *dcl)
{
    qemu_console_hw_update(dcl->con);
    if (!surface_changed || !con_surface || surface_is_placeholder(con_surface)) {
        return;
    }
    surface_changed = false;
    int w = surface_width(con_surface), h = surface_height(con_surface), st = surface_stride(con_surface);
    const uint8_t *src = surface_data(con_surface);
    if (w <= 0 || h <= 0 || surface_bits_per_pixel(con_surface) != 32) {
        return;
    }
    size_t need = (size_t)w * h;
    pthread_mutex_lock(&pic_lock);
    if (need > frame_cap) {
        g_free(frame);
        frame = g_new(uint32_t, need);
        frame_cap = need;
    }
    for (int y = 0; y < h; y++) {
        memcpy(frame + (size_t)y * w, src + (size_t)y * st, (size_t)w * 4);
    }
    pic_w = w;
    pic_h = h;
    pic_dirty = true;
    pthread_cond_signal(&pic_cond);
    pthread_mutex_unlock(&pic_lock);
}

static const DisplayChangeListenerOps con_ops = {
    .dpy_name = "symemu",
    .dpy_refresh = con_refresh,
    .dpy_gfx_update = con_update,
    .dpy_gfx_switch = con_switch,
};
static DisplayChangeListener con_dcl;

/* the phone's main display, or the outer one of a phone with two (Nokia 9500, N90: hw/arm/nokia9500_cover.c, id "cover") */
static QemuConsole *screen_console(bool outer)
{
    QemuConsole *cover = qemu_console_lookup_by_device_name("cover", 0, NULL);
    if (outer) {
        return cover;
    }
    for (int i = 0;; i++) {
        QemuConsole *con = qemu_console_lookup_by_index(i);
        if (!con || (con != cover && qemu_console_is_graphic(con))) {
            return con;
        }
    }
}

static void display_start(void)
{
    QemuConsole *con = screen_console(false);
    pthread_t t;
    if (!con) {
        error_report("SymEmu: this board has no screen");
        return;
    }
    pthread_create(&t, NULL, presenter, NULL);
    pthread_detach(t);
    qemu_console_register_listener(con, &con_dcl, &con_ops);
    qemu_console_listener_set_refresh(&con_dcl, 16);
}

/* ---- the emulator thread: what QEMU's main() does (system/main.c, not linked into the library) */
__attribute__((weak)) int (*qemu_main)(void);   /* main.c's in the executable; ours in the library */
static int q_argc;
static char **q_argv;
static int run_state;                   /* 0 not started, 1 running, 2 ended */
static int end_status;

static void ended(void)
{
    /* QEMU called exit() itself (a refused option, a missing file): the app sees the end and closes its screen while
       this handler holds the process; its log has the reason */
    if (qatomic_read(&run_state) == 1) {
        end_status = -2;
        qatomic_set(&run_state, 2);
        sleep(10);
    }
}

static void *qemu_thread_main(void *unused)
{
    /* QEMU's threads (vCPU, GL, main loop) inherit this: above Android's normal app threads, so the
       scheduler keeps the vCPU on a big core and does not preempt it for background work */
    setpriority(PRIO_PROCESS, 0, -10);
    pthread_setname_np(pthread_self(), "sym-qemu");
    qemu_init(q_argc, q_argv);
    if (!window_is_gl) {
        display_start();
    }
    bql_unlock();
    replay_mutex_unlock();
    replay_mutex_lock();                /* main.c's qemu_default_main */
    bql_lock();
    int status = qemu_main_loop();
    qemu_cleanup(status);               /* drives flushed */
    bql_unlock();
    replay_mutex_unlock();
    end_status = status;
    qatomic_set(&run_state, 2);
    return NULL;
}

/* Qemu.start(args, log): once per process */
JNIEXPORT jboolean JFN(start)(JNIEnv *env, jclass cls, jobjectArray args, jstring log)
{
    static bool started;
    if (started) {
        return JNI_FALSE;
    }
    started = true;
    const char *lp = (*env)->GetStringUTFChars(env, log, NULL);
    log_redirect(lp);
    (*env)->ReleaseStringUTFChars(env, log, lp);
    q_argc = (*env)->GetArrayLength(env, args) + 1;
    q_argv = g_new0(char *, q_argc + 1);
    q_argv[0] = g_strdup("qemu-system-arm");
    for (int i = 1; i < q_argc; i++) {
        jstring s = (jstring)(*env)->GetObjectArrayElement(env, args, i - 1);
        const char *c = (*env)->GetStringUTFChars(env, s, NULL);
        q_argv[i] = g_strdup(c);
        if (g_str_equal(c, "syborg-gl.present=window")) {
            window_is_gl = true;
        }
        (*env)->ReleaseStringUTFChars(env, s, c);
        (*env)->DeleteLocalRef(env, s);
    }
    atexit(ended);
    qatomic_set(&run_state, 1);
    pthread_attr_t a;
    pthread_t t;
    pthread_attr_init(&a);
    pthread_attr_setstacksize(&a, 8 << 20);    /* QEMU's main thread expects a desktop-sized stack */
    if (pthread_create(&t, &a, qemu_thread_main, NULL)) {
        qatomic_set(&run_state, 2);
        end_status = -1;
        return JNI_FALSE;
    }
    pthread_detach(t);
    return JNI_TRUE;
}

/* Qemu.state(): 0 not started, 1 running, 2 ended (status() then) */
JNIEXPORT jint JFN(state)(JNIEnv *env, jclass cls)
{
    return qatomic_read(&run_state);
}

JNIEXPORT jint JFN(status)(JNIEnv *env, jclass cls)
{
    return end_status;
}

/* Qemu.frames(): pictures shown since the start (the performance overlay) */
JNIEXPORT jlong JFN(frames)(JNIEnv *env, jclass cls)
{
    return (jlong)qatomic_read(&frames_shown);
}

/* ---- input: queued as bottom halves on QEMU's main loop */
typedef struct { int kind, id, a, b, c; } InEv;
enum { EV_TOUCH, EV_POINTER, EV_KEY, EV_QUIT, EV_RESET, EV_SCREEN };

void syborg_pointer_touch(int slot, int x, int y, int down, int cancel);   /* hw/arm/syborg_input.c */

static void in_bh(void *opaque)
{
    InEv *e = opaque;
    switch (e->kind) {
    case EV_TOUCH:                      /* id = finger, a = x, b = y (0..0x7fff of the picture), c = 1 down, 0 up,
                                           2 cancelled: straight to the touch device, per finger (QEMU's input
                                           layer has no finger number) */
        syborg_pointer_touch(e->id, e->a, e->b, e->c == 1, e->c == 2);
        break;
    case EV_POINTER:                    /* the UIQ phones' and the 7710's pen: QEMU's absolute pointer */
        qemu_input_queue_abs(NULL, INPUT_AXIS_X, e->a, 0, 0x7fff);
        qemu_input_queue_abs(NULL, INPUT_AXIS_Y, e->b, 0, 0x7fff);
        qemu_input_queue_btn(NULL, INPUT_BUTTON_LEFT, e->c == 1);
        qemu_input_event_sync();
        break;
    case EV_KEY:                        /* a = QKeyCode, b = down: as a Linux key code (QEMU 11) */
        if ((guint)e->a < qemu_input_map_qcode_to_linux_len) {
            qemu_input_event_send_key_linux(NULL, qemu_input_map_qcode_to_linux[e->a], e->b);
        }
        break;
    case EV_SCREEN: {                   /* a = 1: the outer display */
        QemuConsole *con = window_is_gl ? NULL : screen_console(e->a);
        if (con && con != con_dcl.con) {
            qemu_console_unregister_listener(&con_dcl);
            qemu_console_register_listener(con, &con_dcl, &con_ops);
            qemu_console_listener_set_refresh(&con_dcl, 16);
            qemu_console_hw_invalidate(con);
        }
        break;
    }
    case EV_QUIT:
        qemu_system_shutdown_request(SHUTDOWN_CAUSE_HOST_UI);
        break;
    case EV_RESET:
        qemu_system_reset_request(SHUTDOWN_CAUSE_HOST_QMP_SYSTEM_RESET);
        break;
    }
    g_free(e);
}

static void in_post(int kind, int id, int a, int b, int c)
{
    if (qatomic_read(&run_state) != 1) {
        return;
    }
    InEv *e = g_new(InEv, 1);
    *e = (InEv){ kind, id, a, b, c };
    aio_bh_schedule_oneshot(qemu_get_aio_context(), in_bh, e);
}

/* Qemu.touch(finger, x, y, state, fingers): fingers = the board has the multitouch panel, else one pen */
JNIEXPORT void JFN(touch)(JNIEnv *env, jclass cls, jint id, jint x, jint y, jint state, jboolean fingers)
{
    if (fingers) {
        in_post(EV_TOUCH, id, x, y, state);
    } else if (id == 0) {
        in_post(EV_POINTER, 0, x, y, state);
    }
}

/* qcode: a QKeyCode name ("f8", "volumeup"), as the package's key list gives them; false: no such key */
JNIEXPORT jboolean JFN(key)(JNIEnv *env, jclass cls, jstring qcode, jboolean down)
{
    const char *c = (*env)->GetStringUTFChars(env, qcode, NULL);
    int q = qapi_enum_parse(&QKeyCode_lookup, c, -1, NULL);
    (*env)->ReleaseStringUTFChars(env, qcode, c);
    if (q < 0) {
        return JNI_FALSE;
    }
    in_post(EV_KEY, 0, q, down, 0);
    return JNI_TRUE;
}

JNIEXPORT void JFN(quit)(JNIEnv *env, jclass cls)
{
    in_post(EV_QUIT, 0, 0, 0, 0);
}

JNIEXPORT void JFN(reset)(JNIEnv *env, jclass cls)
{
    in_post(EV_RESET, 0, 0, 0, 0);
}

/* Qemu.outerScreen(on): a phone with two displays shows its outer (true) or its main one */
JNIEXPORT void JFN(outerScreen)(JNIEnv *env, jclass cls, jboolean on)
{
    in_post(EV_SCREEN, 0, on, 0, 0);
}

/* Qemu.pictureSize(): width << 16 | height of the last picture, 0 before the first and when syborg-gl shows it */
JNIEXPORT jint JFN(pictureSize)(JNIEnv *env, jclass cls)
{
    pthread_mutex_lock(&pic_lock);
    jint r = pic_w << 16 | pic_h;
    pthread_mutex_unlock(&pic_lock);
    return r;
}

/* ---- the window: the presenter thread's, or syborg-gl's with present=window. Returns when nobody draws into the
   old one any more (SurfaceHolder.Callback.surfaceDestroyed needs that) */
JNIEXPORT void JFN(setWindow)(JNIEnv *env, jclass cls, jobject surface, jint scale)
{
    ANativeWindow *w = surface ? ANativeWindow_fromSurface(env, surface) : NULL;
    if (window_is_gl) {
        syborg_gl_set_window(w);        /* takes the reference (NULL: the window is gone) */
        return;
    }
    pthread_mutex_lock(&win_lock);
    pthread_mutex_lock(&pic_lock);
    ANativeWindow *old = pic_win;
    pic_win = w;
    pic_scale = scale > 1 ? MIN(scale, 8) : 1;
    pic_dirty = pic_w > 0;              /* the last picture again */
    pthread_cond_signal(&pic_cond);
    pthread_mutex_unlock(&pic_lock);
    pthread_mutex_unlock(&win_lock);
    if (old) {
        ANativeWindow_release(old);
    }
}

/* Qemu.screenshot(int[] size): the last picture as 0xAARRGGBB, null when there is none (or syborg-gl shows it) */
JNIEXPORT jintArray JFN(screenshot)(JNIEnv *env, jclass cls, jintArray size)
{
    jintArray r = NULL;
    pthread_mutex_lock(&pic_lock);
    int w = pic_w, h = pic_h;
    uint32_t *px = w ? g_new(uint32_t, (size_t)w * h) : NULL;
    for (size_t i = 0; px && i < (size_t)w * h; i++) {
        px[i] = frame[i] | 0xff000000u;
    }
    pthread_mutex_unlock(&pic_lock);
    if (px && (r = (*env)->NewIntArray(env, w * h))) {
        jint wh[2] = { w, h };
        (*env)->SetIntArrayRegion(env, r, 0, w * h, (jint *)px);
        (*env)->SetIntArrayRegion(env, size, 0, 2, wh);
    }
    g_free(px);
    return r;
}
