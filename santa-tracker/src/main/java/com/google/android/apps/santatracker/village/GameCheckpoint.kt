// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.CRC32

/** A single retained Android task owns these bytes. Never write them to a file or preferences.
 * The tag includes the game and format version. Drop oversized or damaged task data as a unit. */
internal object GameCheckpoint {
    private const val LIMIT = 96 * 1024

    fun save(tag: String, encode: (DataOutputStream) -> Unit): ByteArray? {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeUTF(tag)
            encode(out)
            if (buffer.size() > LIMIT - 4) return null
            out.writeInt(CRC32().apply { update(buffer.toByteArray()) }.value.toInt())
        }
        return buffer.toByteArray()
    }

    fun <T> read(bytes: ByteArray?, tag: String, decode: (DataInputStream) -> T): T? {
        if (bytes == null || bytes.size !in 6..LIMIT) return null
        return try {
            val size = bytes.size - 4
            val checksum = CRC32().apply { update(bytes, 0, size) }.value.toInt()
            if (DataInputStream(bytes.inputStream(size, 4)).readInt() != checksum) return null
            DataInputStream(bytes.inputStream(0, size)).use { input ->
                require(input.readUTF() == tag)
                decode(input).also { require(input.read() == -1) }
            }
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        } catch (_: IndexOutOfBoundsException) {
            null
        }
    }
}
