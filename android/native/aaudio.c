/*
 * SymEmu: QEMU audio backend for Android (AAudio, API 26+), output only: -audiodev aaudio,id=snd0.
 * Copied into audio/ of the QEMU tree by android/native/build.sh (patch 0002 adds it to QAPI and the build).
 * Playback is non-blocking writes from QEMU's audio timer into a shared-mode stream; a stream that Android
 * disconnects (headphones plugged in or out, Bluetooth) is opened again on the new device. Recording gives silence.
 * SPDX-License-Identifier: GPL-2.0-or-later
 */
#include "qemu/osdep.h"
#include "qemu/module.h"
#include "qemu/timer.h"
#include "qemu/audio.h"
#include "qemu/error-report.h"
#include "qom/object.h"
#include <aaudio/AAudio.h>

#include "audio_int.h"

#define TYPE_AUDIO_AAUDIO "audio-aaudio"
OBJECT_DECLARE_SIMPLE_TYPE(AudioAAudio, AUDIO_AAUDIO)

struct AudioAAudio {
    AudioMixengBackend parent_obj;
};

typedef struct AAVoiceOut {
    HWVoiceOut hw;
    AAudioStream *st;
    bool on;
    int64_t retry_at;           /* after a failed open: not before (ns) */
    RateCtl rate;               /* without a stream the guest's clock still runs */
} AAVoiceOut;

typedef struct AAVoiceIn {
    HWVoiceIn hw;
    RateCtl rate;
} AAVoiceIn;

static void aa_close(AAVoiceOut *aa)
{
    if (aa->st) {
        AAudioStream_close(aa->st);
        aa->st = NULL;
    }
}

static bool aa_open(AAVoiceOut *aa, int freq, int nchannels)
{
    AAudioStreamBuilder *b;
    aaudio_result_t r = AAudio_createStreamBuilder(&b);
    if (r != AAUDIO_OK) {
        return false;
    }
    AAudioStreamBuilder_setDirection(b, AAUDIO_DIRECTION_OUTPUT);
    AAudioStreamBuilder_setSharingMode(b, AAUDIO_SHARING_MODE_SHARED);
    AAudioStreamBuilder_setFormat(b, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setSampleRate(b, freq);
    AAudioStreamBuilder_setChannelCount(b, nchannels);
    AAudioStreamBuilder_setBufferCapacityInFrames(b, freq / 8);        /* 125 ms: the audio timer runs every 10 */
    r = AAudioStreamBuilder_openStream(b, &aa->st);
    AAudioStreamBuilder_delete(b);
    if (r != AAUDIO_OK) {
        warn_report_once("aaudio: no output stream (%s)", AAudio_convertResultToText(r));
        aa->st = NULL;
        return false;
    }
    if (AAudioStream_getSampleRate(aa->st) != freq || AAudioStream_getChannelCount(aa->st) != nchannels ||
        AAudioStream_getFormat(aa->st) != AAUDIO_FORMAT_PCM_I16) {
        warn_report_once("aaudio: the stream has another format than asked for");
        aa_close(aa);
        return false;
    }
    AAudioStream_setBufferSizeInFrames(aa->st, freq / 16);
    if (aa->on) {
        AAudioStream_requestStart(aa->st);
    }
    return true;
}

static int aa_init_out(HWVoiceOut *hw, struct audsettings *as)
{
    AAVoiceOut *aa = (AAVoiceOut *)hw;
    struct audsettings obt = *as;

    obt.fmt = AUDIO_FORMAT_S16;
    obt.big_endian = false;
    obt.nchannels = MIN(MAX(as->nchannels, 1), 2);
    audio_pcm_init_info(&hw->info, &obt);
    hw->samples = 1024;
    audio_rate_start(&aa->rate);
    aa_open(aa, obt.freq, obt.nchannels);       /* no stream now: tried again while playing */
    return 0;
}

static void aa_fini_out(HWVoiceOut *hw)
{
    aa_close((AAVoiceOut *)hw);
}

static size_t aa_write(HWVoiceOut *hw, void *buf, size_t len)
{
    AAVoiceOut *aa = (AAVoiceOut *)hw;
    size_t paced = audio_rate_get_bytes(&aa->rate, &hw->info, len);

    if (!aa->st) {
        int64_t now = qemu_clock_get_ns(QEMU_CLOCK_REALTIME);
        if (now >= aa->retry_at) {
            aa->retry_at = now + NANOSECONDS_PER_SECOND;
            aa_open(aa, hw->info.freq, hw->info.nchannels);
        }
        if (!aa->st) {
            return paced;
        }
    }
    aaudio_result_t n = AAudioStream_write(aa->st, buf, len / hw->info.bytes_per_frame, 0);
    if (n < 0) {                /* AAUDIO_ERROR_DISCONNECTED: the output device changed */
        aa_close(aa);
        aa->retry_at = 0;
        return paced;
    }
    return (size_t)n * hw->info.bytes_per_frame;
}

static void aa_enable_out(HWVoiceOut *hw, bool enable)
{
    AAVoiceOut *aa = (AAVoiceOut *)hw;

    aa->on = enable;
    if (enable) {
        audio_rate_start(&aa->rate);
    }
    if (aa->st) {
        aaudio_result_t r = enable ? AAudioStream_requestStart(aa->st) : AAudioStream_requestPause(aa->st);
        if (r != AAUDIO_OK) {
            aa_close(aa);
        }
    }
}

static int aa_init_in(HWVoiceIn *hw, struct audsettings *as)
{
    AAVoiceIn *aa = (AAVoiceIn *)hw;

    audio_pcm_init_info(&hw->info, as);
    hw->samples = 1024;
    audio_rate_start(&aa->rate);
    return 0;
}

static void aa_fini_in(HWVoiceIn *hw)
{
}

static size_t aa_read(HWVoiceIn *hw, void *buf, size_t size)
{
    AAVoiceIn *aa = (AAVoiceIn *)hw;
    size_t bytes = audio_rate_get_bytes(&aa->rate, &hw->info, size);

    audio_pcm_info_clear_buf(&hw->info, buf, bytes / hw->info.bytes_per_frame);
    return bytes;
}

static void aa_enable_in(HWVoiceIn *hw, bool enable)
{
    if (enable) {
        audio_rate_start(&((AAVoiceIn *)hw)->rate);
    }
}

static void audio_aaudio_class_init(ObjectClass *klass, const void *data)
{
    AudioMixengBackendClass *k = AUDIO_MIXENG_BACKEND_CLASS(klass);

    k->max_voices_out = 8;
    k->max_voices_in = INT_MAX;
    k->voice_size_out = sizeof(AAVoiceOut);
    k->voice_size_in = sizeof(AAVoiceIn);

    k->init_out = aa_init_out;
    k->fini_out = aa_fini_out;
    k->write = aa_write;
    k->buffer_get_free = audio_generic_buffer_get_free;
    k->run_buffer_out = audio_generic_run_buffer_out;
    k->enable_out = aa_enable_out;

    k->init_in = aa_init_in;
    k->fini_in = aa_fini_in;
    k->read = aa_read;
    k->run_buffer_in = audio_generic_run_buffer_in;
    k->enable_in = aa_enable_in;
}

static const TypeInfo audio_types[] = {
    {
        .name = TYPE_AUDIO_AAUDIO,
        .parent = TYPE_AUDIO_MIXENG_BACKEND,
        .instance_size = sizeof(AudioAAudio),
        .class_init = audio_aaudio_class_init,
    },
};

DEFINE_TYPES(audio_types)
module_obj(TYPE_AUDIO_AAUDIO);
