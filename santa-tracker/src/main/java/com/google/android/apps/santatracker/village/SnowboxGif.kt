/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import java.io.OutputStream
import java.nio.ByteBuffer
import java.util.Arrays

/** Offline 16-frame turntable. Quantize on readback, compress on a worker, never retain RGBA frames. */
internal class SnowboxGif(private val w: Int = WIDTH, private val h: Int = HEIGHT) {
    companion object {
        const val WIDTH = 480
        const val HEIGHT = 270
        const val COUNT = 16
    }

    private val frames = mutableListOf<ByteArray>()

    fun append(rgba: ByteBuffer): Boolean {
        require(rgba.capacity() >= 4 * w * h && frames.size < COUNT)
        val frame = ByteArray(w * h)
        for (row in 0 until h) {
            rgba.position((h - 1 - row) * w * 4)
            for (col in 0 until w) {
                val r = rgba.get().toInt() and 255
                val g = rgba.get().toInt() and 255
                val b = rgba.get().toInt() and 255
                rgba.get()
                frame[row * w + col] = (((r*7+127)/255 shl 5) or
                    ((g*7+127)/255 shl 2) or ((b*3+127)/255)).toByte()
            }
        }
        frames.add(frame)
        return frames.size == COUNT
    }

    fun write(out: OutputStream) {
        require(frames.size == COUNT)
        fun bytes(vararg values: Int) = values.forEach { out.write(it) }
        fun word(value: Int) = bytes(value,value shr 8)
        out.write("GIF89a".toByteArray())
        word(w)
        word(h)
        bytes(247,0,0)
        repeat(256) { i -> bytes((i shr 5)*255/7,(i shr 2 and 7)*255/7,(i and 3)*255/3) }
        bytes(33,255,11)
        out.write("NETSCAPE2.0".toByteArray())
        bytes(3,1,0,0,0)
        for (frame in frames) {
            bytes(33,249,4,4,20,0,0,0,44)
            word(0)
            word(0)
            word(w)
            word(h)
            bytes(0,8)
            compress(frame,out)
        }
        out.write(59)
    }

    // GIF LZW codes grow from 9 to 12 bits. Each frame has its own dictionary.
    private fun compress(frame: ByteArray, out: OutputStream) {
        val keys = IntArray(8192) { -1 }
        val values = IntArray(keys.size)
        val block = ByteArray(255)
        var used = 0
        var bits = 0
        var count = 0
        var width = 9
        var next = 258
        fun flush() {
            if (used == 0) return
            out.write(used)
            out.write(block,0,used)
            used = 0
        }
        fun emit(code: Int) {
            bits = bits or (code shl count)
            count += width
            while (count >= 8) {
                block[used++] = bits.toByte()
                if (used == block.size) flush()
                bits = bits ushr 8
                count -= 8
            }
            if (width < 12 && next == 1 shl width) width++
        }
        emit(256)
        var prefix = frame.first().toInt() and 255
        for (i in 1 until frame.size) {
            val suffix = frame[i].toInt() and 255
            val key = (prefix shl 8) or suffix
            var index = (key * -1640531527) ushr 19
            while (keys[index] != -1 && keys[index] != key) index = (index + 1) and 8191
            if (keys[index] == key) prefix = values[index] else {
                emit(prefix)
                if (next < 4096) {
                    keys[index] = key
                    values[index] = next++
                } else {
                    emit(256)
                    width = 9
                    next = 258
                    Arrays.fill(keys,-1)
                }
                prefix = suffix
            }
        }
        emit(prefix)
        emit(257)
        if (count > 0) block[used++] = bits.toByte()
        flush()
        out.write(0)
    }
}
