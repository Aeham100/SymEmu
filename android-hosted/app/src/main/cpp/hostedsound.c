/* hostedsound.c: plays the hosted phone's sound (soundring.h) on this Android device through AAudio. One thread: it
 * sleeps while the phone is silent and has the output open only while there is something to play. A device that goes
 * away (headphones, Bluetooth) ends the stream with an error and the next one opens on the new device.
 * Original work for SymEmu. */
#define _GNU_SOURCE
#include <jni.h>
#include <aaudio/AAudio.h>
#include <android/log.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/futex.h>
#include <pthread.h>
#include <sys/mman.h>
#include <sys/syscall.h>
#include <time.h>
#include <unistd.h>
#include "soundring.h"

#define LOG(...) __android_log_print(ANDROID_LOG_INFO, "SymEmu", __VA_ARGS__)

static pthread_t thread;
static uint32_t *ring;              /* also "the thread runs" */
static volatile int stop;

static AAudioStream *open_stream(void)
{
	AAudioStreamBuilder *b;
	AAudioStream *st = NULL;
	if (AAudio_createStreamBuilder(&b) != AAUDIO_OK)
		return NULL;
	AAudioStreamBuilder_setSharingMode(b, AAUDIO_SHARING_MODE_SHARED);
	AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
	AAudioStreamBuilder_setSampleRate(b, SR_RATE);
	AAudioStreamBuilder_setChannelCount(b, 2);
	AAudioStreamBuilder_setBufferCapacityInFrames(b, SR_RATE / 8);
	aaudio_result_t r = AAudioStreamBuilder_openStream(b, &st);
	AAudioStreamBuilder_delete(b);
	if (r != AAUDIO_OK) {
		LOG("sound: no output stream (%s)", AAudio_convertResultToText(r));
		return NULL;
	}
	AAudioStream_setBufferSizeInFrames(st, SR_RATE / 12);
	return st;
}

/* until the phone writes past `seen` or ms went by */
static void wait_frames(uint32_t seen, int ms)
{
	struct timespec t = { ms / 1000, (ms % 1000) * 1000000L };
	__atomic_store_n(&ring[SR_W_SLEEPING], 1, __ATOMIC_SEQ_CST);
	syscall(SYS_futex, &ring[SR_W_WRITTEN], FUTEX_WAIT, seen, &t, NULL, 0);
	__atomic_store_n(&ring[SR_W_SLEEPING], 0, __ATOMIC_SEQ_CST);
}

static int64_t now_ms(void)
{
	struct timespec t;
	clock_gettime(CLOCK_MONOTONIC, &t);
	return t.tv_sec * 1000LL + t.tv_nsec / 1000000;
}

static void *player(void *arg)
{
	(void)arg;
	static int16_t buf[2 * SR_RATE / 100];
	AAudioStream *st = NULL;
	uint32_t pos = sr_written(ring);
	int64_t last = now_ms(), since = 0;     /* when something was played last; when filling began */
	int filling = 1;                        /* SR_START frames first: after silence and after a stutter */
	int32_t xruns = 0;
	pthread_setname_np(pthread_self(), "phone-sound");
	while (!stop) {
		uint32_t w = sr_written(ring);
		if (w == pos) {                 /* normal for some ms while the stream plays what it has */
			int64_t quiet = now_ms() - last;
			if (quiet > 100) {
				filling = 1;
				since = 0;
			}
			if (quiet > 1000 && st) {
				AAudioStream_close(st);
				st = NULL;
			}
			wait_frames(w, st ? 20 : 500);
			continue;
		}
		if (filling) {
			if (!since)
				since = now_ms();
			if (w - pos < SR_START && now_ms() - since < 60) {      /* a click shorter than that still plays */
				wait_frames(w, 10);
				continue;
			}
		}
		if (!st) {
			st = open_stream();
			if (!st || AAudioStream_requestStart(st) != AAUDIO_OK) {
				if (st)
					AAudioStream_close(st);
				st = NULL;
				usleep(500000);
				pos = sr_written(ring);
				continue;
			}
		}
		if (filling)
			xruns = AAudioStream_getXRunCount(st);          /* those of the silence do not count */
		filling = 0;
		int n = sr_take(ring, &pos, buf, SR_RATE / 100);
		aaudio_result_t r = AAudioStream_write(st, buf, n, 200000000);
		last = now_ms();
		if (r < 0) {
			LOG("sound: the output went away (%s)", AAudio_convertResultToText(r));
			AAudioStream_close(st);
			st = NULL;
			filling = 1;
			since = 0;
		} else if (AAudioStream_getXRunCount(st) > xruns) {
			filling = 1;
			since = 0;
		}
	}
	if (st)
		AAudioStream_close(st);
	return NULL;
}

/* Native.soundStart(path): makes the file the phone's HOST_SOUND names and plays what comes; 0 or -errno */
JNIEXPORT jint JNICALL Java_com_symemu_android_Native_soundStart(JNIEnv *env, jclass cls, jstring jpath)
{
	(void)cls;
	if (ring)
		return -EBUSY;
	const char *path = (*env)->GetStringUTFChars(env, jpath, 0);
	int fd = open(path, O_RDWR | O_CREAT | O_CLOEXEC, 0600), e = errno;
	(*env)->ReleaseStringUTFChars(env, jpath, path);
	if (fd < 0)
		return -e;
	void *m = MAP_FAILED;
	if (ftruncate(fd, 0) == 0 && ftruncate(fd, SR_BYTES) == 0)
		m = mmap(NULL, SR_BYTES, PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0);
	e = errno;
	close(fd);
	if (m == MAP_FAILED)
		return -e;
	ring = m;
	stop = 0;
	e = pthread_create(&thread, NULL, player, NULL);
	if (e) {
		munmap(m, SR_BYTES);
		ring = NULL;
	}
	return -e;
}

/* Native.soundStop(): the phone ended; the output closes */
JNIEXPORT void JNICALL Java_com_symemu_android_Native_soundStop(JNIEnv *env, jclass cls)
{
	(void)env; (void)cls;
	if (!ring)
		return;
	stop = 1;
	pthread_join(thread, NULL);
	munmap(ring, SR_BYTES);
	ring = NULL;
}
