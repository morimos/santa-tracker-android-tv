// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import java.io.ByteArrayOutputStream
import java.io.InputStream

internal enum class PictureResult {
    SAVED, WARNING, DUPLICATE, LIMIT, LOW_SPACE, UNAVAILABLE, ERROR;

    val stored get() = this == SAVED || this == WARNING
    // A byte-for-byte match protects the draft too, without publishing another file.
    val inGallery get() = stored || this == DUPLICATE
}

/** Keep the provider's raw value for a conditional delete. A partial write has no reliable size. */
internal data class PictureSize(val reported: Long?, val pending: Boolean) {
    val bytes = reported?.takeIf { !pending && it > 0 }
}

internal object PicturePolicy {
    const val MAX_COUNT = 50
    const val MAX_BYTES = 10_000_000L
    const val WARN_COUNT = 40
    const val WARN_BYTES = 8_000_000L
    const val RESERVE_BYTES = 500_000_000L
    const val PATH = "Pictures/Christmas Village TV/"
    const val LEGACY_PATH = "Pictures/Weihnachtsdorf/"

    enum class Format(val extension: String, val mime: String) {
        PNG("png", "image/png"), JPEG("jpg", "image/jpeg"), GIF("gif", "image/gif")
    }

    // Only the current prefix is available for publication, regardless of the app language.
    enum class Export(val prefix: String, val format: Format, val legacyPrefix: String = prefix) {
        ELF_MAKER("ElfMaker", Format.PNG, "Wichtel"),
        SANTA_SELFIE("SantaSelfie", Format.PNG, "Weihnachtsmann"),
        SANTA_POSTCARD("SantaPostcard", Format.PNG, "Postkarte"),
        SANTA_CANVAS("SantaCanvas", Format.JPEG, "Santa"),
        ORNAMENT("Ornament", Format.PNG),
        SNOWBOX("Snowbox", Format.GIF);

        fun filename(timestamp: Long) = "$prefix-$timestamp.${format.extension}"
    }

    // The original exporters used epoch milliseconds. MediaStore can append a collision number.
    private val filename = Regex("""([A-Za-z]+)-[0-9]+(?: \([0-9]+\))?\.([a-z]+)""")

    // Some MediaStore versions expose the provider's temporary filename until publication.
    private val pendingPrefix = Regex("""^\.pending-[0-9]+-""")

    fun owns(packageName: String, owner: String?, path: String?, pending: Int, name: String,
             mime: String?, includePending: Boolean = false): Boolean {
        if (owner != packageName) return false
        val original = when {
            pending == 0 -> name
            pending == 1 && includePending -> name.replaceFirst(pendingPrefix, "")
            else -> return false
        }
        val (prefix, extension) = filename.matchEntire(original)?.destructured ?: return false
        val expected = when (path) {
            PATH -> Export.entries.firstOrNull { it.prefix == prefix }
            LEGACY_PATH -> Export.entries.firstOrNull { it.legacyPrefix == prefix }
            else -> null
        }?.format ?: return false
        return extension == expected.extension && mime == expected.mime
    }

    /** Unknown usage blocks new writes, never reading or deleting the other pictures. */
    fun usedBytes(sizes: List<PictureSize>): Long? {
        var total = 0L
        for (size in sizes) {
            val bytes = size.bytes ?: return null
            if (bytes > Long.MAX_VALUE - total) return null
            total += bytes
        }
        return total
    }

    fun check(count: Int, bytes: Long, added: Long, usable: Long): PictureResult = when {
        added <= 0 || count < 0 || bytes < 0 -> PictureResult.ERROR
        count >= MAX_COUNT || added > MAX_BYTES - bytes -> PictureResult.LIMIT
        usable < RESERVE_BYTES + added -> PictureResult.LOW_SPACE
        count + 1 >= WARN_COUNT || bytes + added >= WARN_BYTES -> PictureResult.WARNING
        else -> PictureResult.SAVED
    }
}

/** Reuse the encoder buffer for both comparison and publication, without a second full image copy. */
internal class EncodedPicture : ByteArrayOutputStream() {
    var tooLarge = false
        private set

    // Let Bitmap.compress finish even if the encoder ignores a stream exception.
    override fun write(value: Int) {
        if (count >= PicturePolicy.MAX_BYTES) tooLarge = true
        if (!tooLarge) super.write(value)
    }

    override fun write(bytes: ByteArray, offset: Int, length: Int) {
        if (length > PicturePolicy.MAX_BYTES - count) tooLarge = true
        if (!tooLarge) super.write(bytes, offset, length)
    }

    fun matches(input: InputStream): Boolean {
        val chunk = ByteArray(DEFAULT_BUFFER_SIZE)
        var offset = 0
        while (offset < count) {
            val n = input.read(chunk, 0, minOf(count - offset, chunk.size))
            if (n <= 0) return false
            for (i in 0 until n) if (chunk[i] != buf[offset + i]) return false
            offset += n
        }
        return input.read() == -1
    }
}
