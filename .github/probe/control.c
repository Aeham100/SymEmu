#include <jni.h>
#include <stdint.h>
#include <android/native_window_jni.h>
/* the same calls as present_one() in android/native/symemu_android.c */
JNIEXPORT void JNICALL Java_t_control_C_draw(JNIEnv *e, jclass c, jobject s, jint tick)
{
    ANativeWindow *w = ANativeWindow_fromSurface(e, s);
    ANativeWindow_Buffer b;
    if (!w) return;
    ANativeWindow_setBuffersGeometry(w, 720, 960, WINDOW_FORMAT_RGBX_8888);
    if (ANativeWindow_lock(w, &b, NULL) == 0) {
        for (int y = 0; y < b.height; y++) for (int x = 0; x < b.width; x++)
            ((uint32_t *)b.bits)[y * b.stride + x] = (tick & 1) && y < 30 && x < 30 ? 0xffffffffu : 0xffff0000u;     /* blue, a blinking corner */
        ANativeWindow_unlockAndPost(w);
    }
    ANativeWindow_release(w);
}
