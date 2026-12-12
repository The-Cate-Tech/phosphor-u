// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

/** Kokoro's voices (v0.19), in the order of voices.bin. */
val VOICES = listOf("Heart (US)", "Bella (US)", "Nicole (US)", "Sarah (US)", "Sky (US)",
                    "Adam (US)", "Michael (US)", "Emma (UK)", "Isabella (UK)", "George (UK)",
                    "Lewis (UK)")

/** Listening, all on the phone: Moonshine Base writes down what was said, and Silero VAD
 *  hears where speech starts and stops. Two ways in: hold the mic (record), or Talk
 *  (converse), which listens until it's told to stop and hands over each thing said as
 *  soon as the speaker pauses. */
class Ears(private val ctx: Context) {
    private var recognizer: OfflineRecognizer? = null
    private var vad: Vad? = null
    private val lock = Any()  // the recognizer and the VAD are used by one caller at a time
    @Volatile private var recording = false
    @Volatile private var conversing = false
    @Volatile private var released = false   // after release(), nothing is loaded again

    private fun recognizer(): OfflineRecognizer = recognizer ?: check(!released).let { OfflineRecognizer(ctx.assets,
        OfflineRecognizerConfig(modelConfig = OfflineModelConfig(
            moonshine = OfflineMoonshineModelConfig(
                preprocessor = "voice/moonshine/preprocess.onnx",
                encoder = "voice/moonshine/encode.int8.onnx",
                uncachedDecoder = "voice/moonshine/uncached_decode.int8.onnx",
                cachedDecoder = "voice/moonshine/cached_decode.int8.onnx"),
            tokens = "voice/moonshine/tokens.txt", numThreads = 2))) }
        .also { recognizer = it }

    private fun vad(): Vad = vad ?: check(!released).let { Vad(ctx.assets, VadModelConfig(
        sileroVadModelConfig = SileroVadModelConfig(model = "voice/vad/silero_vad.onnx",
            threshold = 0.5f,
            minSilenceDuration = END_OF_TURN_S,  // this much quiet ends what was said
            minSpeechDuration = 0.25f,           // shorter is a click or a cough
            windowSize = WINDOW, maxSpeechDuration = 20f),
        sampleRate = RATE, numThreads = 1)) }.also { vad = it }

    /** Loads both models, so the first thing said in Talk isn't slow. */
    fun warm() = synchronized(lock) { recognizer(); vad(); Unit }

    private fun decode(samples: FloatArray): String {
        val r = recognizer()
        val s = r.createStream()
        try {
            s.acceptWaveform(samples, RATE)
            r.decode(s)
            return r.getResult(s).text.trim()
        } finally { s.release() }
    }

    /** The speech in a recording, written down; "" when there's none. Only the parts the
     *  VAD hears as speech are read, so silence never becomes words. */
    fun transcribe(all: FloatArray): String = synchronized(lock) {
        val v = vad()
        v.reset()
        var at = 0
        while (at + WINDOW <= all.size) { v.acceptWaveform(all.copyOfRange(at, at + WINDOW)); at += WINDOW }
        v.flush()
        val heard = StringBuilder()
        while (!v.empty()) {
            val t = decode(v.front().samples)
            v.pop()
            if (t.isNotBlank()) heard.append(if (heard.isEmpty()) "" else " ").append(t)
        }
        v.reset()
        clean(heard.toString())
    }

    /** Hold to talk: records until stop(), then returns what was said. Blocks. */
    @SuppressLint("MissingPermission")  // asked for before the mic button works
    fun record(): String {
        val rec = open(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        val samples = ArrayList<FloatArray>()
        val buf = ShortArray(WINDOW * 2)
        recording = true
        var total = 0
        try {
            rec.startRecording()
            while (recording && total < RATE * 60) {  // a minute at most
                val n = rec.read(buf, 0, buf.size)
                if (n > 0) { samples += FloatArray(n) { buf[it] / 32768f }; total += n }
                else if (n < 0) throw IllegalStateException("the microphone stopped ($n)")
            }
        } finally {
            runCatching { rec.stop() }
            rec.release()
        }
        if (total < RATE / 4) return ""  // under a quarter second: a tap, not speech
        val all = FloatArray(total)
        var at = 0
        for (s in samples) { s.copyInto(all, at); at += s.size }
        return transcribe(all)
    }

    fun stop() { recording = false }

    /** Talk starts here, before the models load: an endConversation() that comes while they
     *  load (End tapped in the first second) is then kept, and converse() returns at once. */
    fun beginConversation() { conversing = true }

    /** Talk: listens until endConversation(). Each time the speaker pauses, what they said
     *  goes to onHeard. While paused() is true (the model is answering or the phone is
     *  speaking) the microphone is read and thrown away, so the phone never hears itself.
     *  onSpeech tells whether someone is talking right now, for the screen. Blocks. */
    @SuppressLint("MissingPermission")
    fun converse(paused: () -> Boolean, onSpeech: (Boolean) -> Unit, onHeard: (String) -> Unit) {
        // the call-style source: echo cancelling and noise suppression where the phone has them
        val rec = open(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
        val effects = listOfNotNull(
            if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(rec.audioSessionId) else null,
            if (NoiseSuppressor.isAvailable()) NoiseSuppressor.create(rec.audioSessionId) else null)
        effects.forEach { runCatching { it.enabled = true } }
        val buf = ShortArray(WINDOW)
        val window = FloatArray(WINDOW)
        var talking = false
        var wasPaused = true
        try {
            rec.startRecording()
            while (conversing) {
                val n = rec.read(buf, 0, WINDOW)  // blocks for one window (32 ms)
                if (n < 0) throw IllegalStateException("the microphone stopped ($n)")
                if (n < WINDOW) continue
                if (paused()) {
                    if (talking) { talking = false; onSpeech(false) }
                    wasPaused = true
                    continue
                }
                val heard = synchronized(lock) {
                    val v = vad()
                    if (wasPaused) { v.reset(); wasPaused = false }
                    for (i in 0 until WINDOW) window[i] = buf[i] / 32768f
                    v.acceptWaveform(window)
                    val now = v.isSpeechDetected()
                    if (now != talking) { talking = now; onSpeech(now) }
                    val said = StringBuilder()
                    while (!v.empty()) {
                        val t = decode(v.front().samples)
                        v.pop()
                        if (t.isNotBlank()) said.append(if (said.isEmpty()) "" else " ").append(t)
                    }
                    clean(said.toString())
                }
                if (heard.isNotEmpty()) {
                    wasPaused = true  // what comes next is the answer: start fresh after it
                    onHeard(heard)
                }
            }
        } finally {
            conversing = false
            if (talking) onSpeech(false)
            effects.forEach { runCatching { it.release() } }
            runCatching { rec.stop() }
            rec.release()
            synchronized(lock) { vad?.reset() }
        }
    }

    fun endConversation() { conversing = false }

    @SuppressLint("MissingPermission")
    private fun open(source: Int): AudioRecord {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                              maxOf(min * 4, WINDOW * 8))
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            throw IllegalStateException("the microphone isn't available (is another app using it?)")
        }
        return rec
    }

    fun release() {
        recording = false
        conversing = false
        released = true
        synchronized(lock) {
            recognizer?.release(); recognizer = null
            vad?.release(); vad = null
        }
    }

    companion object {
        const val RATE = 16000
        const val WINDOW = 512          // Silero VAD reads 512 samples (32 ms) at a time
        const val END_OF_TURN_S = 0.7f  // a pause this long means "your turn"

        /** A model's habit on near-silence: a lone "you", "." or "[BLANK_AUDIO]". */
        fun clean(text: String): String {
            val t = text.replace(Regex("""\[[^\]]*]|\([^)]*\)"""), "").trim()
            return if (t.count { it.isLetterOrDigit() } < 2) "" else t
        }
    }
}

/** Kokoro: reads the answer out loud as it streams in, a sentence at a time. */
class Speaker(private val ctx: Context) {
    private var tts: OfflineTts? = null
    private val ttsLock = Any()
    private val queue = LinkedBlockingQueue<Pair<String, Int>>()
    @Volatile private var generation = 0
    @Volatile private var working = false       // a sentence is being made or played
    @Volatile private var quietAt = 0L          // when the last audio written has played out
    private var track: AudioTrack? = null
    @Volatile var speed = 1.0f
    private val pending = StringBuilder()       // fed from the engine thread, hushed from the screen's
    private val worker = thread(name = "kokoro", isDaemon = true) { loop() }

    private fun tts(): OfflineTts {
        tts?.let { return it }
        // espeak-ng's data must be real files; the model itself is read from the APK
        val data = File(ctx.filesDir, "espeak-ng-data")
        if (!File(data, ".complete").exists()) {
            copyAssets("voice/kokoro/espeak-ng-data", data)
            File(data, ".complete").writeText("1")
        }
        return OfflineTts(ctx.assets, OfflineTtsConfig(model = OfflineTtsModelConfig(
            kokoro = OfflineTtsKokoroModelConfig(model = "voice/kokoro/model.int8.onnx",
                voices = "voice/kokoro/voices.bin", tokens = "voice/kokoro/tokens.txt",
                dataDir = data.absolutePath),
            numThreads = 2))).also { tts = it }
    }

    private fun copyAssets(from: String, to: File) {
        val list = ctx.assets.list(from).orEmpty()
        if (list.isEmpty()) {
            to.parentFile?.mkdirs()
            ctx.assets.open(from).use { i -> to.outputStream().use { i.copyTo(it) } }
            return
        }
        to.mkdirs()
        for (name in list) copyAssets("$from/$name", File(to, name))
    }

    /** Loads Kokoro now, so the first answer in Talk doesn't wait for it. */
    fun warm() { synchronized(ttsLock) { tts() } }

    /** Streamed answer text: whole sentences are spoken as soon as they're complete. */
    fun feed(text: String, voice: Int) {
        val ready = ArrayList<String>()
        synchronized(pending) {
            pending.append(text)
            while (true) {
                val m = SENTENCE_END.find(pending) ?: break
                if (m.range.last + 1 >= pending.length && !pending.endsWith("\n\n") &&
                    !pending.last().isWhitespace()) break  // the end might not be the end yet
                ready += pending.substring(0, m.range.last + 1).trim()
                pending.delete(0, m.range.last + 1)
            }
        }
        ready.forEach { say(it, voice) }
    }

    fun finish(voice: Int) {
        val rest = synchronized(pending) { pending.toString().trim().also { pending.clear() } }
        say(rest, voice)
    }

    fun say(text: String, voice: Int) {
        val clean = text.replace(Regex("""[*_`#>|~]"""), "").trim()
        if (clean.any { it.isLetterOrDigit() }) queue.put(clean to voice)
    }

    /** Whether anything is still to be said or still coming out of the speaker. */
    fun busy(): Boolean = working || queue.isNotEmpty() || System.currentTimeMillis() < quietAt

    /** Silence now: what's queued and what's playing. */
    fun hush() {
        generation++
        queue.clear()
        synchronized(pending) { pending.clear() }
        quietAt = 0L
        track?.let { runCatching { it.pause(); it.flush() } }
    }

    private fun loop() {
        while (true) {
            val (text, voice) = queue.take()
            working = true
            try {
                val gen = generation
                val audio = runCatching { synchronized(ttsLock) { tts().generate(text, voice, speed) } }
                    .getOrNull() ?: continue
                if (gen != generation) continue
                val t = track ?: AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                        .setSampleRate(audio.sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STREAM).build().also { track = it }
                t.play()
                t.write(audio.samples, 0, audio.samples.size, AudioTrack.WRITE_BLOCKING)
                // write returns once the last of it is in the track's buffer, not out of the
                // speaker: count the buffer's length, and a breath, before calling it quiet
                val bufMs = t.bufferSizeInFrames * 1000L / audio.sampleRate
                if (gen == generation) quietAt = System.currentTimeMillis() + bufMs + 350
            } finally {
                working = false
            }
        }
    }

    fun release() {
        hush()
        runCatching { track?.release() }
        track = null
        synchronized(ttsLock) {
            tts?.release()
            tts = null
        }
    }

    companion object {
        private val SENTENCE_END = Regex("""[.!?…]["')\]]?(\s|$)|\n\n""")
    }
}
