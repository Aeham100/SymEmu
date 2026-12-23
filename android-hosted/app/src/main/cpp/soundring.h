/* soundring.h: the reader's side of the hosted phone's sound (src/hosted/variant/hsnd.cpp writes it, HOST_SOUND):
 * stereo s16 frames in a ring in a file that both processes map. The writer never waits; a reader that falls behind
 * skips to what is new. Original work for SymEmu. */
#ifndef SOUNDRING_H
#define SOUNDRING_H
#include <stdint.h>
#include <string.h>

#define SR_MAGIC 0x444e5348u        /* "HSND", word 0, written last by the phone when it attaches */
#define SR_RATE 48000               /* word 2 */
#define SR_FRAMES 16384u            /* word 3 */
#define SR_DATA 0x1000
#define SR_BYTES (SR_DATA + SR_FRAMES * 4)
enum { SR_W_MAGIC, SR_W_VERSION, SR_W_RATE, SR_W_FRAMES, SR_W_WRITTEN, SR_W_SLEEPING };

#define SR_START (SR_RATE / 25)     /* 40 ms are there before playing starts, so that it does not stutter */
#define SR_LATE (SR_RATE / 5)       /* more than 200 ms behind: skip */

static inline uint32_t sr_written(const uint32_t *ring)
{
	return __atomic_load_n(&ring[SR_W_WRITTEN], __ATOMIC_ACQUIRE);
}

/* copies up to max frames from *pos on and moves *pos; returns their number */
static inline int sr_take(const uint32_t *ring, uint32_t *pos, int16_t *out, int max)
{
	uint32_t have = sr_written(ring) - *pos;
	if (have > SR_LATE) {
		*pos += have - SR_START;
		have = SR_START;
	}
	uint32_t n = have < (uint32_t)max ? have : (uint32_t)max, at = *pos % SR_FRAMES;
	uint32_t first = n < SR_FRAMES - at ? n : SR_FRAMES - at;
	const int16_t *data = (const int16_t *)((const char *)ring + SR_DATA);
	memcpy(out, data + 2 * at, first * 4);
	memcpy(out + 2 * first, data, (n - first) * 4);
	*pos += n;
	return (int)n;
}
#endif
