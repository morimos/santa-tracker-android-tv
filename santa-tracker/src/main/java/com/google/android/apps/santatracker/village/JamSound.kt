/* Google Santa Tracker Jam Band, Copyright 2015 Google Inc. All rights reserved.
 * Copyright 2020 Google LLC.
 * Native TV adaptation, Copyright 2026 Christmas Village TV contributors.
 * SPDX-License-Identifier: Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Process
import android.util.Log
import com.google.android.apps.santatracker.R
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReferenceArray

/** Short previews use SoundPool. The longer pieces exceed its sample limit
 * and must share one playback clock, so decode and mix them as stereo PCM. */
internal class JamSound(context: VillageScreen) : AutoCloseable {
    private val app = context.applicationContext
    private val manager = app.getSystemService(AudioManager::class.java)
    private val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
    private val pool = SoundPool.Builder().setAudioAttributes(attr).setMaxStreams(2).build()
    private val previews = intArrayOf(R.raw.jam_bass_preview,R.raw.jam_drums_preview,R.raw.jam_bell_preview,
        R.raw.jam_boombox_preview,R.raw.jam_guitar_preview,R.raw.jam_rap_preview,R.raw.jam_sax_preview,
        R.raw.jam_synth_preview,R.raw.jam_tamb_preview,R.raw.jam_xylo_preview).map { pool.load(app,it,1) }
    private val clips = intArrayOf(R.raw.jam_bass1,R.raw.jam_bass2,R.raw.jam_drums1,R.raw.jam_drums2,
        R.raw.jam_bell1,R.raw.jam_bell2,R.raw.jam_boombox1,R.raw.jam_boombox2,
        R.raw.jam_guitar1,R.raw.jam_guitar2,R.raw.jam_rap1,R.raw.jam_rap2,
        R.raw.jam_sax1,R.raw.jam_sax2,R.raw.jam_synth1,R.raw.jam_synth2,
        R.raw.jam_tamb1,R.raw.jam_tamb2,R.raw.jam_xylo1,R.raw.jam_xylo2)
    private val samples = AtomicReferenceArray<ShortArray?>(clips.size)
    private val decoder = Executors.newSingleThreadExecutor()
    private val audio = Executors.newSingleThreadExecutor()
    private var crowd: MediaPlayer? = null
    private var preview = 0
    private var requested = false
    private var focused = false
    private var band = JamBand()
    private var epoch = 0L
    private class Playback(@Volatile var band: JamBand, val epoch: Long)
    @Volatile private var playback: Playback? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(attr).setOnAudioFocusChangeListener { change ->
            if (requested) {
                focused = change == AudioManager.AUDIOFOCUS_GAIN
                update()
            }
        }.build()

    fun sync(next: JamBand, enabled: Boolean, clockStart: Long, previewId: Int = -1) {
        band = next
        epoch = clockStart
        if (enabled != requested) {
            requested = enabled
            if (enabled) focused = manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            else {
                focused = false
                manager.abandonAudioFocusRequest(request)
            }
        }
        update()
        if (previewId >= 0 && focused) {
            pool.stop(preview)
            preview = pool.play(previews[previewId],.48f,.48f,1,0,1f)
        }
    }

    private fun update() {
        if (!focused) {
            playback = null
            pool.stop(preview)
            crowd?.release()
            crowd = null
            return
        }
        if (crowd == null) {
            crowd = MediaPlayer.create(app,R.raw.jam_crowd,attr,AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply {
                isLooping = true
                setVolume(.15f,.15f)
                start()
            }
        }
        if (band.notes.isEmpty()) {
            playback = null
            return
        }
        val current = playback
        if (current?.band === band) return
        val next = band
        if (current == null) {
            val stream = Playback(next,epoch)
            playback = stream
            audio.execute { play(stream) }
        } else current.band = next
        decoder.execute {
            // Evict old parts before loading a new line-up. The mixer retains
            // just enough references to finish fading out removed parts.
            if (playback?.band !== next) return@execute
            for (i in clips.indices) if (next.notes.none { it.clip == i }) samples.set(i,null)
            for (note in next.notes) {
                if (playback?.band !== next) return@execute
                if (samples.get(note.clip) != null) continue
                try {
                    samples.set(note.clip,decode(note.clip))
                } catch (e: Exception) {
                    Log.w("JamSound","Unable to decode instrument " + note.clip,e)
                }
            }
        }
    }

    private fun play(stream: Playback) {
        if (playback !== stream) return
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val channels = AudioFormat.CHANNEL_OUT_STEREO
        val pcm = AudioFormat.ENCODING_PCM_16BIT
        val mixer = JamMixer()
        val sample = samples::get
        var output: AudioTrack? = null
        try {
            val min = AudioTrack.getMinBufferSize(JAM_RATE,channels,pcm)
            output = AudioTrack.Builder().setAudioAttributes(attr)
                .setAudioFormat(AudioFormat.Builder().setChannelMask(channels)
                    .setEncoding(pcm).setSampleRate(JAM_RATE).build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(maxOf(min,JamMixer.BLOCK*4*6)).build()
            // Quantize the first sample block, never the individual tracks.
            var frame = (System.nanoTime()-stream.epoch)/10_000_000L * JamMixer.BLOCK
            output.play()
            while (playback === stream) {
                mixer.render(stream.band,frame,sample)
                var offset = 0
                while (offset < mixer.pcm.size && playback === stream) {
                    val n = output.write(mixer.pcm,offset,mixer.pcm.size-offset,AudioTrack.WRITE_BLOCKING)
                    if (n <= 0) return
                    offset += n
                }
                frame += JamMixer.BLOCK
            }
        } catch (e: RuntimeException) {
            Log.w("JamSound","Audio output unavailable",e)
        } finally {
            output?.release()
        }
    }

    private fun decode(clip: Int): ShortArray? {
        val extractor = MediaExtractor()
        try {
            app.resources.openRawResourceFd(clips[clip]).use {
                extractor.setDataSource(it.fileDescriptor,it.startOffset,it.length)
            }
            extractor.selectTrack(0)
            val format = extractor.getTrackFormat(0)
            check(format.getInteger(MediaFormat.KEY_SAMPLE_RATE) == JAM_RATE)
            check(format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 2)
            val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_VORBIS)
            try {
                codec.configure(format,null,null,0)
                codec.start()
                val pcm = ShortArray(2*JamMixer.frames(clip))
                var offset = 0
                var ended = false
                val info = MediaCodec.BufferInfo()
                var idle = 0
                while (offset < pcm.size) {
                    if (playback == null || Thread.currentThread().isInterrupted) return null
                    val input = if (ended) -1 else codec.dequeueInputBuffer(1000)
                    if (input >= 0) {
                        val bytes = extractor.readSampleData(checkNotNull(codec.getInputBuffer(input)),0)
                        ended = bytes < 0
                        if (ended) codec.queueInputBuffer(input,0,0,0L,MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        else {
                            codec.queueInputBuffer(input,0,bytes,extractor.sampleTime,0)
                            extractor.advance()
                        }
                    }
                    val out = codec.dequeueOutputBuffer(info,if (input < 0) 5000 else 0)
                    if (out >= 0) {
                        if (info.size > 0) {
                            val buffer = checkNotNull(codec.getOutputBuffer(out)).order(ByteOrder.nativeOrder())
                            buffer.position(info.offset)
                            val count = minOf(info.size/2,pcm.size-offset)
                            buffer.asShortBuffer().get(pcm,offset,count)
                            offset += count
                        }
                        codec.releaseOutputBuffer(out,false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                    idle = if (out >= 0 || input >= 0) 0 else idle+1
                    check(idle < 400)
                }
                // Never cache a partial decode interrupted by pause or exit.
                check(offset > 0 && (offset == pcm.size || info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0))
                return pcm
            } finally { codec.release() }
        } finally { extractor.release() }
    }

    override fun close() {
        sync(band,false,0)
        pool.release()
        decoder.shutdownNow()
        audio.shutdown()
    }
}
