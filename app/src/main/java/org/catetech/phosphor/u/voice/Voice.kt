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
    private var vadPause = 0f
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

    /** The VAD that ends what's said after this much quiet; made again when that changes. */
    private fun vad(pause: Float = HELD_PAUSE_S): Vad {
        vad?.let { if (vadPause == pause) return it else { it.release(); vad = null } }
        check(!released)
        vadPause = pause
        return Vad(ctx.assets, VadModelConfig(
        sileroVadModelConfig = SileroVadModelConfig(model = "voice/vad/silero_vad.onnx",
            threshold = 0.5f,
            minSilenceDuration = pause,
            minSpeechDuration = 0.25f,           // shorter is a click or a cough
            windowSize = WINDOW, maxSpeechDuration = LONGEST_S),
        sampleRate = RATE, numThreads = 1)).also { vad = it }
    }

    /** Loads both models, so the first thing said in Talk isn't slow. */
    fun warm(pause: Float) = synchronized(lock) { recognizer(); vad(pause); Unit }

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

    /** Hold to talk starts here, on the finger's own thread: a stop() from a quick tap that
     *  comes before the microphone is open is then kept, and never leaves it open. */
    fun beginRecording() { recording = true }

    /** Hold to talk: records until stop(), then returns what was said. Blocks. */
    @SuppressLint("MissingPermission")  // asked for before the mic button works
    fun record(): String {
        val rec = open(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        val samples = ArrayList<FloatArray>()
        val buf = ShortArray(WINDOW * 2)
        var total = 0
        try {
            rec.startRecording()
            while (recording && total < RATE * 60) {  // a minute at most
                val n = rec.read(buf, 0, buf.size)
                if (n > 0) { samples += FloatArray(n) { buf[it] / 32768f }; total += n }
                else if (n < 0) throw IllegalStateException("the microphone stopped ($n)")
            }
        } finally {
            recording = false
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
    fun converse(pauseS: () -> Float, paused: () -> Boolean, onSpeech: (Boolean) -> Unit, onHeard: (String) -> Unit) {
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
        val said = StringBuilder()  // this turn so far
        var quiet = 0               // windows since speech was last heard
        try {
            rec.startRecording()
            while (conversing) {
                val n = rec.read(buf, 0, WINDOW)  // blocks for one window (32 ms)
                if (n < 0) throw IllegalStateException("the microphone stopped ($n)")
                if (n < WINDOW) continue
                if (paused()) {
                    if (talking) { talking = false; onSpeech(false) }
                    wasPaused = true
                    said.clear()
                    continue
                }
                var over = false
                synchronized(lock) {
                    val v = vad(pauseS())
                    if (wasPaused) { v.reset(); wasPaused = false }
                    for (i in 0 until WINDOW) window[i] = buf[i] / 32768f
                    v.acceptWaveform(window)
                    val now = v.isSpeechDetected()
                    if (now != talking) { talking = now; onSpeech(now) }
                    quiet = if (now) 0 else quiet + 1
                    while (!v.empty()) {
                        val piece = v.front().samples
                        val t = decode(piece)
                        v.pop()
                        if (t.isNotBlank()) said.append(if (said.isEmpty()) "" else " ").append(t)
                        // The VAD ends a piece when you pause, which is the end of your turn; but
                        // it also cuts one off at 20 seconds, which isn't: then it waits for more.
                        over = piece.size < (LONGEST_S - 1) * RATE
                    }
                }
                // after a cut, no more may come: the same pause ends it (and the quarter second
                // the VAD takes to be sure that speech has started again)
                if (!talking && quiet * WINDOW >= (pauseS() + 0.3f) * RATE) over = true
                if (over && said.isNotEmpty()) {
                    val heard = clean(said.toString())
                    said.clear()
                    if (heard.isNotEmpty()) {
                        wasPaused = true  // what comes next is the answer: start fresh after it
                        onHeard(heard)
                    }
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

    /** A brain dump: listens until endDictation(), however long you pause, and hands over each
     *  piece as it's written down. Writing down happens beside the listening, so nothing said
     *  meanwhile is lost. Blocks until the last of it is written. */
    @SuppressLint("MissingPermission")
    fun dictate(onSpeech: (Boolean) -> Unit, onPiece: (String) -> Unit) {
        val rec = open(MediaRecorder.AudioSource.VOICE_RECOGNITION)
        val pieces = LinkedBlockingQueue<FloatArray>()
        var trouble: Throwable? = null
        val writer = thread(name = "dictation") {
            while (true) {
                val p = pieces.take()
                if (p.isEmpty()) break
                try {
                    val t = clean(synchronized(lock) { decode(p) })
                    if (t.isNotEmpty()) onPiece(t)
                } catch (e: Throwable) { trouble = e; dictating = false; break }
            }
        }
        val buf = ShortArray(WINDOW)
        val window = FloatArray(WINDOW)
        var talking = false
        val v = Vad(ctx.assets, VadModelConfig(sileroVadModelConfig = SileroVadModelConfig(model = "voice/vad/silero_vad.onnx",
            threshold = 0.5f, minSilenceDuration = HELD_PAUSE_S, minSpeechDuration = 0.25f, windowSize = WINDOW,
            maxSpeechDuration = LONGEST_S), sampleRate = RATE, numThreads = 1))
        fun hand() { while (!v.empty()) { pieces.put(v.front().samples); v.pop() } }
        try {
            rec.startRecording()
            while (dictating) {
                val n = rec.read(buf, 0, WINDOW)
                if (n < 0) throw IllegalStateException("the microphone stopped ($n)")
                if (n < WINDOW) continue
                for (i in 0 until WINDOW) window[i] = buf[i] / 32768f
                v.acceptWaveform(window)
                val now = v.isSpeechDetected()
                if (now != talking) { talking = now; onSpeech(now) }
                hand()
            }
        } finally {
            dictating = false
            runCatching { rec.stop() }
            rec.release()  // the microphone closes first; then the last words are written down
            if (talking) onSpeech(false)
            v.flush(); hand(); v.release()
            pieces.put(FloatArray(0))
            writer.join()
        }
        trouble?.let { throw IllegalStateException("writing it down failed: ${it.message}") }
    }
    /** On the finger's own thread, before the models load: a stop that comes meanwhile is kept. */
    fun beginDictation() { dictating = true }
    fun endDictation() { dictating = false }
    @Volatile private var dictating = false

    @SuppressLint("MissingPermission")
    private fun open(source: Int): AudioRecord {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(source, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                              maxOf(min * 4, RATE * 2 * 5))  // five seconds: nothing said is lost
                                                             // while a piece is written down
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            throw IllegalStateException("the microphone isn't available (is another app using it?)")
        }
        return rec
    }

    fun release() {
        recording = false
        conversing = false
        dictating = false
        released = true
        synchronized(lock) {
            recognizer?.release(); recognizer = null
            vad?.release(); vad = null
        }
    }

    companion object {
        const val RATE = 16000
        const val WINDOW = 512          // Silero VAD reads 512 samples (32 ms) at a time
        const val HELD_PAUSE_S = 0.7f   // hold to talk: letting go ends it, not a pause
        const val LONGEST_S = 20f       // the longest piece Moonshine is given at once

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
    private class Line(val text: String, val voice: Int, val gen: Int)
    private val queue = LinkedBlockingQueue<Line>()
    @Volatile private var generation = 0
    @Volatile private var working = false       // a sentence is being made or played
    @Volatile private var quietAt = 0L          // when the last audio written has played out
    @Volatile private var workingOn = -1        // the generation of what's being made or played
    @Volatile private var closed = false
    private var track: AudioTrack? = null
    private val trackLock = Any()               // hush() from the screen against the voice's own thread
    @Volatile var speed = 1.0f
    /** Told once when the voice can't be made (memory, a damaged install). */
    @Volatile var onTrouble: (String) -> Unit = {}
    private var toldTrouble = false
    private val pending = SpeechText()          // fed from the engine thread, hushed from the screen's
    private val worker = thread(name = "kokoro", isDaemon = true) { loop() }

    private fun tts(): OfflineTts {
        tts?.let { return it }
        check(!closed)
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
    fun feed(text: String, voice: Int) = synchronized(pending) { pending.feed(text).forEach { queue.put(Line(it, voice, generation)) } }

    fun finish(voice: Int) = synchronized(pending) { pending.finish().forEach { queue.put(Line(it, voice, generation)) } }

    /** Something to say now, whole. */
    fun say(text: String, voice: Int) { hush(); feed(text, voice); finish(voice) }

    /** Whether anything is still to be said or still coming out of the speaker. */
    fun busy(): Boolean = (working && workingOn == generation) || queue.isNotEmpty() ||
        System.currentTimeMillis() < quietAt

    /** Silence now: what's queued and what's playing. */
    fun hush() {
        synchronized(pending) { generation++; queue.clear(); pending.clear() }
        synchronized(trackLock) {
            quietAt = 0L
            track?.let { runCatching { it.pause(); it.flush() } }
        }
    }

    private fun loop() {
        while (!closed) {
            val line = try { queue.take() } catch (_: InterruptedException) { continue }
            val gen = line.gen
            if (gen != generation) continue
            workingOn = gen
            working = true
            try {
                val audio = try { synchronized(ttsLock) { tts().generate(line.text, line.voice, speed) } } catch (t: Throwable) {
                    if (!closed && !toldTrouble) { toldTrouble = true; onTrouble(t.message ?: t.toString()) }
                    continue
                }
                if (audio.samples.isEmpty()) continue
                val t = synchronized(trackLock) {
                    if (gen != generation || closed) null  // hushed while it was being made
                    else (track ?: newTrack(audio.sampleRate).also { track = it }).also { it.play() }
                } ?: continue
                t.write(audio.samples, 0, audio.samples.size, AudioTrack.WRITE_BLOCKING)
                // write returns once the last of it is in the track's buffer, not out of the
                // speaker: count the buffer's length, and a breath, before calling it quiet
                val bufMs = t.bufferSizeInFrames * 1000L / audio.sampleRate
                synchronized(trackLock) { if (gen == generation) quietAt = System.currentTimeMillis() + bufMs + 350 }
            } catch (_: IllegalStateException) {  // the track went away under it (the app is closing)
            } finally {
                working = false
            }
        }
        synchronized(trackLock) { runCatching { track?.release() }; track = null }
        synchronized(ttsLock) { runCatching { tts?.release() }; tts = null }
    }

    private fun newTrack(rate: Int) = AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STREAM).build()

    /** The voice's own thread frees it, once it's done with what it's on: the screen's
     *  thread never waits for a sentence, and nothing is freed while in use. */
    fun release() {
        closed = true
        hush()
        worker.interrupt()
    }
}
