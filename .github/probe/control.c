#include <jni.h>
#include <stdint.h>
#include <android/log.h>
#include <android/native_window_jni.h>
/* the same calls as present_one() in android/native/symemu_android.c */
JNIEXPORT void JNICALL Java_t_control_C_draw(JNIEnv *e, jclass c, jobject s, jint tick, jint gw, jint gh)
{
    ANativeWindow *w = ANativeWindow_fromSurface(e, s);
    ANativeWindow_Buffer b;
    if (!w) return;
    if (gw) ANativeWindow_setBuffersGeometry(w, gw, gh < 0 ? -gh : gh, gh < 0 ? WINDOW_FORMAT_RGBA_8888 : WINDOW_FORMAT_RGBX_8888);
    if (ANativeWindow_lock(w, &b, NULL) == 0) {
        if (tick < 2) __android_log_print(4, "CONTROL", "buffer %dx%d stride %d format %d", b.width, b.height, b.stride, b.format);
        for (int y = 0; y < b.height; y++) for (int x = 0; x < b.width; x++)
            ((uint32_t *)b.bits)[y * b.stride + x] = (tick & 1) && y < 30 && x < 30 ? 0xffffffffu : 0xffff0000u;     /* blue, a blinking corner */
        ANativeWindow_unlockAndPost(w);
    }
    ANativeWindow_release(w);
}
