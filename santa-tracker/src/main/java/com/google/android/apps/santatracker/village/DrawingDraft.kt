// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.os.StatFs
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/**
 * One disposable slot per drawing editor in the private cache. Only the suspended
 * task holds its token. A fresh launch never opens a previous user's drawing.
 * The queue serializes save, restore and removal, even across activity recreation.
 */
internal class DrawingDraft(
    private val file: File,
    private val storageLock: Any,
    // As with explicit exports, keep the reserve without asking Android to evict caches.
    private val available: () -> Long = { StatFs(file.parentFile!!.absolutePath).availableBytes }
) {
    companion object {
        const val LIMIT = 2_000_000
        private val worker = Executors.newSingleThreadExecutor { job ->
            Thread(job, "DrawingDraft").apply { isDaemon = true }
        }
    }

    private var pending: Future<*>? = null
    var token: String? = null
        private set

    // Only immutable copies of the controls and ink reach the worker.
    fun save(write: (DataOutputStream) -> Unit) {
        pending?.cancel(false)
        val id = UUID.randomUUID().toString()
        token = id
        pending = worker.submit {
            try {
                // Share the gallery's reserve check with simultaneous explicit exports.
                synchronized(storageLock) {
                    file.delete()
                    if (available() < PicturePolicy.RESERVE_BYTES + LIMIT + 4096L) return@synchronized
                    val compressor = Deflater(Deflater.BEST_SPEED)
                    try {
                        file.outputStream().buffered().use { output ->
                            val compressed = DeflaterOutputStream(LimitedOutput(output), compressor, 32768)
                            DataOutputStream(compressed).use {
                                it.writeUTF(id)
                                write(it)
                            }
                        }
                    } finally {
                        compressor.end()
                    }
                }
            } catch (_: Exception) {
                file.delete()
            }
        }
    }

    // Only cold restoration waits for decoding. A retained ViewModel already
    // owns the original bitmap. Reject a partial stream even after its last pixel.
    fun <T> restore(id: String?, read: (DataInputStream) -> T): T? {
        if (id == null) return null
        return try {
            worker.submit<T?> {
                if (file.length() !in 1L..LIMIT.toLong()) return@submit null
                DataInputStream(InflaterInputStream(file.inputStream().buffered())).use {
                    if (it.readUTF() != id) return@use null
                    read(it).also { _ -> require(it.read() == -1) }
                }
            }.get()
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } catch (_: java.util.concurrent.ExecutionException) {
            null
        }
    }

    fun clear() {
        pending?.cancel(false)
        pending = null
        token = null
        worker.execute { file.delete() }
    }

    private class LimitedOutput(private val out: OutputStream) : OutputStream() {
        private var remaining = LIMIT
        override fun write(b: Int) {
            if (remaining == 0) throw IOException("Drawing too large")
            remaining--
            out.write(b)
        }
        override fun write(b: ByteArray, off: Int, len: Int) {
            if (len > remaining) throw IOException("Drawing too large")
            remaining -= len
            out.write(b, off, len)
        }
    }
}
