// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dennis Godowsky
package org.catetech.phosphor.u.data

import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** A backup locked with a passphrase. The key is made from the passphrase with Argon2id
 *  (slow and memory-hungry on purpose, so guessing is expensive), and the backup is sealed
 *  with AES-256-GCM, which also notices any change to the file. The format, so that anyone
 *  can write a reader for it (docs/DECISIONS.md):
 *
 *    "PHOSPHOR-U-LOCKED\n"  version (1 byte: 1)  memory in KiB (4)  passes (4)  salt (16)
 *    nonce (12)  then AES-256-GCM of the zip, with everything before it as associated data
 */
object Vault {
    class WrongPassphrase : IOException("That passphrase doesn't open it (or the file is damaged).")

    private val MAGIC = "PHOSPHOR-U-LOCKED\n".toByteArray()
    const val MEMORY_KIB = 64 * 1024
    const val PASSES = 3
    private const val HEAD = 18 + 1 + 4 + 4 + 16 + 12

    fun isLocked(data: ByteArray) = data.size >= MAGIC.size && data.copyOf(MAGIC.size).contentEquals(MAGIC)

    private fun key(pass: CharArray, salt: ByteArray, memoryKiB: Int, passes: Int): ByteArray {
        val p = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id).withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withMemoryAsKB(memoryKiB).withIterations(passes).withParallelism(1).withSalt(salt).build()
        return ByteArray(32).also { Argon2BytesGenerator().apply { init(p) }.generateBytes(pass, it) }
    }

    fun lock(plain: ByteArray, pass: CharArray, random: SecureRandom = SecureRandom(), memoryKiB: Int = MEMORY_KIB, passes: Int = PASSES): ByteArray {
        require(pass.isNotEmpty())
        val salt = ByteArray(16).also(random::nextBytes); val nonce = ByteArray(12).also(random::nextBytes)
        val head = ByteArrayOutputStream().also { DataOutputStream(it).apply { write(MAGIC); writeByte(1); writeInt(memoryKiB); writeInt(passes); write(salt); write(nonce) } }.toByteArray()
        val k = key(pass, salt, memoryKiB, passes)
        try {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(128, nonce)); updateAAD(head) }
            return head + c.doFinal(plain)
        } finally { k.fill(0) }
    }

    fun unlock(data: ByteArray, pass: CharArray): ByteArray {
        if (!isLocked(data) || data.size < HEAD + 16) throw IOException("it isn't a locked Phosphor U backup")
        val i = DataInputStream(data.inputStream()).apply { skipBytes(MAGIC.size) }
        if (i.readUnsignedByte() != 1) throw IOException("it was made by a newer Phosphor U; update the app to open it")
        val memory = i.readInt(); val passes = i.readInt()
        // a file can't make the phone spend a gigabyte or an hour on it
        if (memory !in 8..(256 * 1024) || passes !in 1..10) throw IOException("it's damaged")
        val salt = ByteArray(16).also(i::readFully); val nonce = ByteArray(12).also(i::readFully)
        val k = key(pass, salt, memory, passes)
        try {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(128, nonce)); updateAAD(data, 0, HEAD) }
            return c.doFinal(data, HEAD, data.size - HEAD)
        } catch (_: AEADBadTagException) { throw WrongPassphrase() } finally { k.fill(0) }
    }
}

/** One time the app used the network: what for, which servers, how much. */
@kotlinx.serialization.Serializable
data class Connection(val time: Long, val hosts: String, val what: String, val bytes: Long, val ok: Boolean)

/** A flagged answer (Play Edition): kept on the phone until you send or delete it. */
@kotlinx.serialization.Serializable
data class Report(val id: String, val time: Long, val why: String, val model: String, val answer: String, val asked: String = "")
