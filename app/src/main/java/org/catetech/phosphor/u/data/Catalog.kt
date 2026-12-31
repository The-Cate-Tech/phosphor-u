// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** A model worth having on a phone. `gated`: Hugging Face wants an account and a licence
 *  click first, and Phosphor never signs in for you, so the app opens the page instead. */
data class CatalogEntry(val name: String, val about: String, val repo: String, val file: String,
                        val approxGb: Double, val gated: Boolean = false,
                        val sha256: String? = null,  // checked after the download when known
                        val revision: String = "main",       // the exact upload the checksum is of
                        val starter: Boolean = false) {
    val url get() = "https://huggingface.co/$repo/resolve/$revision/$file"
    val page get() = "https://huggingface.co/$repo"
}

object Catalog {
    /** Offered on the first start, before any model is on the phone. */
    val starter get() = entries.first { it.starter }

    /** This edition's list: its own starter, then the ones both editions offer (Edition.kt). */
    val entries get() = org.catetech.phosphor.u.Edition.models

    val shared = listOf(
        CatalogEntry("Qwen3 1.7B", "llama.cpp · thinks, with an off switch · quick on any phone",
                     "Qwen/Qwen3-1.7B-GGUF", "Qwen3-1.7B-Q8_0.gguf", 1.8,
                     sha256 = "061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a",
                     revision = "90862c4b9d2787eaed51d12237eafdfe7c5f6077"),
        CatalogEntry("Qwen3 4B", "llama.cpp · thinks, with an off switch · smarter, needs 8 GB RAM",
                     "Qwen/Qwen3-4B-GGUF", "Qwen3-4B-Q4_K_M.gguf", 2.5,
                     sha256 = "7485fe6f11af29433bc51cab58009521f205840f5b4ae3a32fa7f92e8534fdf5",
                     revision = "bc640142c66e1fdd12af0bd68f40445458f3869b"),
        CatalogEntry("Gemma 3 4B", "llama.cpp · Google's chat model · no thinking",
                     "unsloth/gemma-3-4b-it-GGUF", "gemma-3-4b-it-Q4_K_M.gguf", 2.5,
                     sha256 = "04a43a22e8d2003deda5acc262f68ec1005fa76c735a9962a8c77042a74a7d19",
                     revision = "5a3566e716d80f709ed7b79817eaf7733d2a1fce"),
        CatalogEntry("Qwen2.5 1.5B (LiteRT)", "LiteRT-LM · runs on the GPU",
                     "litert-community/Qwen2.5-1.5B-Instruct",
                     "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm", 1.6,
                     sha256 = "c4a9b7289365ab80fe599b844b77ad253eb3c53fb0e5d963d699146a6f01255e",
                     revision = "60257f9f1d00ca1f24cc5ce3b829b4139be1ca2b"),
        CatalogEntry("Gemma 3 1B (LiteRT)", "LiteRT-LM · GPU · Google asks you to accept its licence on the page",
                     "litert-community/Gemma3-1B-IT", "gemma3-1b-it-int4.litertlm", 0.6, gated = true),
    )
}

/** Phosphor Pixel's sprite model, fetched when you first ask for sprites. Not in the APK: its
 *  licence is MIT, but the pictures it learned from were made with Krea 2, which has terms of
 *  its own (docs/LICENSING.md). */
object PixelCatalog {
    private const val REPO = "AnticPan/mini-pixel-art"
    private const val AT = "bd954d7888f863e37a6af8846bb523bf6aec214f"
    const val PAGE = "https://huggingface.co/$REPO"
    const val MODEL = "model.onnx"; const val WORDS = "vocab.json"; const val COLOURS = "palette.bin"
    class Part(val name: String, path: String, val bytes: Long, val sha256: String) { val url = "https://huggingface.co/$REPO/resolve/$AT/$path" }
    val parts = listOf(
        Part(WORDS, "vocab.json", 192_974, "a4568a00cc140e9b321f26a31bbed91dd15e9a664fa3f65b90e269d228456178"),
        Part(COLOURS, "palette.bin", 12_291, "c847f2c7a43df1354a77813c5dc68a2cefbcac211b0ac4159d7d91480a990650"),
        Part(MODEL, "m-p1/model.onnx", 17_670_779, "9463bbafc304d173488a736bfc1dac7c407883d8b792a5968fdb40637428e747"))
    fun ready(dir: File) = parts.all { File(dir, it.name).length() == it.bytes }
}

/** Downloads a file into the models folder, resuming a cut-off download. The only
 *  network call Phosphor U makes, and only when you tap Download. */
object Downloader {
    /** Offline lock (Settings, Privacy): while it's on, nothing is contacted at all. */
    @Volatile var offline: () -> Boolean = { false }
    /** Every time the network is used, it's written down for you to see (Settings, Privacy). */
    @Volatile var onConnection: (Connection) -> Unit = {}

    /** The server gave an answer that trying again won't change. */
    class Refused(msg: String) : IOException(msg)

    /** fetch, going on by itself when the connection drops: Android freezes an app that's
     *  not on the screen, and Wi-Fi comes and goes. Any progress starts the count again. */
    fun fetchPatiently(url: String, dest: File, progress: (done: Long, total: Long) -> Unit,
                       cancelled: () -> Boolean, sha256: String? = null, waitMs: Long = 2_000) {
        val part = File(dest.parentFile, dest.name + ".part")
        var fails = 0
        while (true) {
            val before = part.length()
            try {
                return fetch(url, dest, progress, cancelled, sha256)
            } catch (e: IOException) {
                if (cancelled() || e is Refused) throw e
                fails = if (part.length() > before) 1 else fails + 1
                if (fails > 5) throw e
                var left = waitMs * fails
                while (left > 0) {
                    if (cancelled()) throw e
                    Thread.sleep(minOf(left, 200)); left -= 200
                }
            }
        }
    }

    fun fetch(url: String, dest: File, progress: (done: Long, total: Long) -> Unit,
              cancelled: () -> Boolean, sha256: String? = null) {
        if (offline()) throw Refused("Offline lock is on (Settings, Privacy), so nothing was contacted. Turn it off to download.")
        val part = File(dest.parentFile, dest.name + ".part")
        var done = if (part.exists()) part.length() else 0L
        val had = done
        val hosts = LinkedHashSet<String>()
        var ok = false
        try { done = fetchInto(url, dest, part, done, hosts, progress, cancelled, sha256); ok = true }
        finally {
            val got = maxOf(0L, (if (ok) dest.length() else part.length()) - had)
            if (hosts.isNotEmpty()) runCatching { onConnection(Connection(System.currentTimeMillis(), hosts.joinToString(", "), dest.name, got, ok)) }
        }
    }

    private fun fetchInto(url: String, dest: File, part: File, start: Long, hosts: MutableSet<String>, progress: (done: Long, total: Long) -> Unit,
                          cancelled: () -> Boolean, sha256: String?): Long {
        var done = start
        var hops = 0
        var u = URL(url)
        while (true) {
            hosts += u.host
            val c = u.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false  // followed below, so https → https only
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "PhosphorU/${org.catetech.phosphor.u.BuildConfig.VERSION_NAME} (https://github.com/The-Cate-Tech/phosphor-u)")
            if (done > 0) c.setRequestProperty("Range", "bytes=$done-")
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: throw IOException("a redirect without a place")
                c.disconnect()
                u = URL(u, loc)
                if (u.protocol != "https") throw IOException("refused a non-HTTPS redirect")
                if (++hops > 8) throw IOException("too many redirects")
                continue
            }
            if (code == 401 || code == 403) throw Refused("Hugging Face wants you signed in for this one; open its page instead")
            if (code == 416) {  // nothing after what's here: complete, unless the file changed
                val whole = c.getHeaderField("Content-Range")?.substringAfter("*/", "")?.toLongOrNull()
                c.disconnect()
                if (whole != null && whole != done) {
                    part.delete()
                    throw IOException("the file changed on the server; starting it again")
                }
                break
            }
            if (code in 400..499 && code != 408 && code != 429) throw Refused("the server said $code")
            if (code != 200 && code != 206) throw IOException("the server said $code")
            if (code == 200) done = 0  // no resume: start over
            val length = c.getHeaderFieldLong("Content-Length", -1L)
            val total = if (length < 0) 0 else done + length
            val free = part.parentFile!!.usableSpace
            if (length > 0 && free in 1 until length + (200L shl 20)) {
                c.disconnect()
                throw Refused("it needs %.1f GB free, and the phone has %.1f GB".format((length + (200L shl 20)) / 1e9, free / 1e9))
            }
            progress(done, total)
            c.inputStream.use { input ->
                java.io.FileOutputStream(part, code == 206).use { out ->
                    val buf = ByteArray(1 shl 16)
                    var last = 0L
                    while (true) {
                        if (cancelled()) throw IOException("cancelled")
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done - last > (1 shl 20)) { progress(done, total); last = done }
                    }
                }
            }
            // a connection that ends early without an error mustn't become a model: keep the
            // part, so the next tap resumes it
            if (total > 0 && part.length() != total)
                throw IOException("the connection ended early (${part.length()} of $total bytes); tap Download to resume")
            break
        }
        if (sha256 != null) {  // a broken or swapped download never becomes a model
            val got = sha256Of(part, cancelled)
            if (!got.equals(sha256, ignoreCase = true)) {
                part.delete()
                throw Refused("the download doesn't match its checksum (it's been deleted); try again")
            }
        }
        if (!part.renameTo(dest)) throw IOException("couldn't finish writing ${dest.name}")
        return done
    }

    fun sha256Of(f: File, cancelled: () -> Boolean = { false }): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { input ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                if (cancelled()) throw IOException("cancelled")
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
