// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.PicturePolicy.Export
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PicturePolicyTest {
    private fun result(count: Int = 0, bytes: Long = 0, added: Long = 1, free: Long = Long.MAX_VALUE) =
        PicturePolicy.check(count, bytes, added, free)

    @Test fun warnForTheFortiethAndAllowTheFiftieth() {
        assertEquals(PictureResult.SAVED, result(38))
        assertEquals(PictureResult.WARNING, result(39))
        assertEquals(PictureResult.WARNING, result(49))
        assertEquals(PictureResult.LIMIT, result(50))
        assertEquals(PictureResult.LIMIT, result(120))
    }

    @Test fun decimalByteLimitsIncludeTheNewPictureAndKeepLegacyOveragesBlocked() {
        assertEquals(PictureResult.SAVED, result(bytes = 7_999_998))
        assertEquals(PictureResult.WARNING, result(bytes = 7_999_999))
        assertEquals(PictureResult.WARNING, result(bytes = 9_999_999))
        assertEquals(PictureResult.WARNING, result(added = 10_000_000))
        assertEquals(PictureResult.LIMIT, result(bytes = 9_999_999, added = 2))
        assertEquals(PictureResult.LIMIT, result(bytes = 10_000_100))
        assertEquals(PictureResult.LIMIT, result(bytes = Long.MAX_VALUE))
        assertEquals(PictureResult.ERROR, result(added = 0))
    }

    @Test fun reserveMustRemainAfterWriting() {
        assertEquals(PictureResult.LOW_SPACE, result(added = 21, free = 500_000_020))
        assertEquals(PictureResult.SAVED, result(added = 21, free = 500_000_021))
        assertEquals(PictureResult.LOW_SPACE, result(39, free = 500_000_000))
    }

    private fun owns(
        name: String = "Postkarte-1797600000000.png", mime: String? = "image/png",
        owner: String? = "app", path: String? = "Pictures/Weihnachtsdorf/", pending: Int = 0
    ) = PicturePolicy.owns("app", owner, path, pending, name, mime)

    @Test fun allEditorsPublishInternationalNamesWithTheirOriginalEncodings() {
        assertEquals("Pictures/Christmas Village TV/", PicturePolicy.PATH)
        assertEquals("Pictures/Weihnachtsdorf/", PicturePolicy.LEGACY_PATH)
        fun checkExport(export: Export, name: String, mime: String) {
            assertEquals(name, export.filename(1797600000000L))
            assertEquals(mime, export.format.mime)
            assertTrue(owns(name, mime, path = PicturePolicy.PATH))
            assertTrue(owns(name.replace(".", " (1)."), mime, path = PicturePolicy.PATH))
            assertFalse(owns(name, mime, owner = "app.debug", path = PicturePolicy.PATH))
            assertFalse(owns(name, mime, path = "${PicturePolicy.PATH}other/"))
            assertFalse(owns(name, mime, path = PicturePolicy.PATH.trimEnd('/')))
        }
        checkExport(Export.ELF_MAKER, "ElfMaker-1797600000000.png", "image/png")
        checkExport(Export.SANTA_SELFIE, "SantaSelfie-1797600000000.png", "image/png")
        checkExport(Export.SANTA_POSTCARD, "SantaPostcard-1797600000000.png", "image/png")
        checkExport(Export.SANTA_CANVAS, "SantaCanvas-1797600000000.jpg", "image/jpeg")
        checkExport(Export.ORNAMENT, "Ornament-1797600000000.png", "image/png")
        checkExport(Export.SNOWBOX, "Snowbox-1797600000000.gif", "image/gif")
    }

    @Test fun allSixOriginalFilenameFormatsIncludeAndroidCollisionSuffixes() {
        for (prefix in listOf("Postkarte", "Wichtel", "Weihnachtsmann", "Ornament")) {
            assertTrue(owns("$prefix-1797600000000.png"))
            assertTrue(owns("$prefix-1797600000000 (1).png"))
        }
        assertTrue(owns("Santa-1797600000000.jpg", "image/jpeg"))
        assertTrue(owns("Snowbox-1797600000000 (10).gif", "image/gif"))
    }

    @Test fun renamedExportsRequireTheMatchingFolderAndEncoding() {
        for (export in Export.entries) {
            if (export.prefix == export.legacyPrefix) continue
            val name = export.filename(1797600000000L)
            val legacyName = name.replaceBefore("-", export.legacyPrefix)
            assertTrue(owns(legacyName, export.format.mime, path = PicturePolicy.LEGACY_PATH))
            assertFalse(owns(name, export.format.mime, path = PicturePolicy.LEGACY_PATH))
            assertFalse(owns(legacyName, export.format.mime, path = PicturePolicy.PATH))
            assertFalse(owns(name, "image/gif", path = PicturePolicy.PATH))
            assertFalse(owns(name.replaceAfterLast(".", "gif"), "image/gif", path = PicturePolicy.PATH))
        }
    }

    @Test fun onlyPublishedPicturesOfThisInstallationAndFolderQualify() {
        assertFalse(owns(owner = null))
        assertFalse(owns(owner = "app.debug"))
        assertFalse(owns(path = null))
        assertFalse(owns(path = "Pictures/Weihnachtsdorf/other/"))
        assertFalse(owns(path = "Pictures/Weihnachtsdorf-old/"))
        assertFalse(owns(pending = 1))
        assertFalse(owns("Snowbox-1797600000000.png"))
        assertFalse(owns("Santa-1797600000000.jpg"))
        assertFalse(owns("Wichtel-copy.png"))
        assertFalse(owns("Wichtel2-1797600000000.png"))
        assertFalse(owns("Unknown-1797600000000.png"))
        assertFalse(owns(mime = null))
    }

    @Test fun interruptedExportsKeepTheSameStrictOwnerFolderAndFormatChecks() {
        fun managed(name: String, pending: Int = 1, owner: String = "app",
                    path: String = PicturePolicy.PATH, mime: String = "image/png") =
            PicturePolicy.owns("app", owner, path, pending, name, mime, includePending = true)

        val name = "SantaPostcard-1797600000000 (1).png"
        val temporary = ".pending-1798204800-$name"
        val legacy = ".pending-1798204800-Postkarte-1797600000000 (1).png"
        assertTrue(managed(name))
        assertTrue(managed(temporary))
        assertTrue(managed(legacy, path = PicturePolicy.LEGACY_PATH))
        assertFalse(managed(legacy))
        assertFalse(managed(temporary, path = PicturePolicy.LEGACY_PATH))
        assertFalse(owns(name, path = PicturePolicy.PATH, pending = 1))
        assertFalse(managed(temporary, pending = 0))
        assertFalse(managed(name, pending = 2))
        assertFalse(managed(temporary, owner = "app.debug"))
        assertFalse(managed(temporary, path = "Pictures/Other/"))
        assertFalse(managed(temporary, mime = "image/jpeg"))
        assertFalse(managed(".pending-1798204800-copy.png"))
        assertFalse(managed(".trashed-1798204800-$name"))
    }

    @Test fun unavailableRowsBlockWritesButLeaveAllOtherPicturesViewable() {
        val before = PictureSize(12L, false)
        val after = PictureSize(34L, false)
        for (invalid in listOf(PictureSize(null, false), PictureSize(-1, false), PictureSize(0, false),
            PictureSize(null, true), PictureSize(55, true))) {
            val rows = listOf(before, invalid, after)
            assertNull(PicturePolicy.usedBytes(rows))
            assertEquals(listOf(before, after), rows.filter { it.bytes != null })
            assertEquals(46L, PicturePolicy.usedBytes(rows - invalid))
        }
    }

    @Test fun totalSizeNeverWrapsEvenWithBrokenProviderMetadata() {
        assertEquals(0L, PicturePolicy.usedBytes(emptyList()))
        assertNull(PicturePolicy.usedBytes(listOf(PictureSize(Long.MAX_VALUE, false), PictureSize(1, false))))
    }

    @Test fun exactDuplicateProtectsDraftWithoutClaimingANewSave() {
        val writes = setOf(PictureResult.SAVED, PictureResult.WARNING)
        assertEquals(writes, PictureResult.values().filter { it.stored }.toSet())
        assertEquals(writes + PictureResult.DUPLICATE, PictureResult.values().filter { it.inGallery }.toSet())
    }

    @Test fun duplicateRequiresExactBytesAndEndOfStream() {
        val bytes = ByteArray(20_000) { it.toByte() }
        val encoded = EncodedPicture().apply { write(bytes) }
        assertTrue(encoded.matches(bytes.inputStream()))
        assertFalse(encoded.matches(bytes.copyOf(bytes.size - 1).inputStream()))
        assertFalse(encoded.matches((bytes + 0.toByte()).inputStream()))
        bytes[bytes.lastIndex]++
        assertFalse(encoded.matches(bytes.inputStream()))
    }

    @Test fun anOversizedEncodingCannotGrowTheBufferOrPublishATruncatedPicture() {
        val encoded = EncodedPicture()
        val chunk = ByteArray(100_000)
        repeat(100) { encoded.write(chunk) }
        assertEquals(10_000_000, encoded.size())
        assertFalse(encoded.tooLarge)
        encoded.write(0)
        assertTrue(encoded.tooLarge)
        encoded.write(chunk)
        assertEquals(10_000_000, encoded.size())
    }
}
