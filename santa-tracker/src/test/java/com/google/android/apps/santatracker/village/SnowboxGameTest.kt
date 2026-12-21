/* Google Santa Tracker Snowbox, Copyright 2020 Google LLC.
 * Native TV adaptation under Apache-2.0. See assets/legal for attribution. */
package com.google.android.apps.santatracker.village

import com.google.android.apps.santatracker.village.SnowboxKey.*
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.hypot
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class SnowboxGameTest {
    private val g = SnowboxGame(false)
    private fun keys(vararg keys: SnowboxKey) = keys.forEach(g::key)
    private fun settle() {
        repeat(180) { g.step() }
        assertFalse(g.moving)
    }

    @Test fun paletteAndPinnedGeometryCoverAllEightTools() {
        assertEquals(8,SnowboxShape.entries.size)
        val dir = File("src/main/assets/snowbox")
        for (shape in SnowboxShape.entries) {
            val name = shape.name.lowercase()
            assertTrue(File(dir,"$name.png").length() > 0)
            val mesh = File(dir,"$name.bin").readBytes()
            assertTrue(mesh.isNotEmpty())
            assertEquals(0,mesh.size % (9 * 4 * 3))
            val data = ByteBuffer.wrap(mesh).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
            while (data.hasRemaining()) assertTrue(data.get().isFinite())
            keys(OK)
            assertEquals(shape,g.draft?.shape)
            keys(BACK)
            assertNull(g.draft)
            keys(RIGHT)
        }
        assertEquals(0,g.shape)
        assertTrue(g.pieces.isEmpty())
    }

    @Test fun droppingStacksWithGravityAndDeletingSupportReleasesTop() {
        keys(OK,OK)
        val cube = g.pieces.first()
        val startingY = cube.y
        g.step()
        assertTrue(cube.y < startingY)
        settle()
        assertEquals(cube.halfHeight,cube.y,.001f)
        keys(RIGHT,OK,OK)
        settle()
        val tree = g.pieces.last()
        assertEquals(cube.y+cube.halfHeight,tree.y-tree.halfHeight,.001f)
        keys(UP,LEFT,OK,RIGHT,RIGHT,OK,RIGHT,OK) // Recolor the lower cube in place.
        settle()
        assertEquals(g.palette[2],cubeColor())
        assertEquals(cube.halfHeight,g.pieces.first().y,.001f)
        keys(RIGHT,RIGHT,OK)
        settle()
        assertSame(tree,g.pieces.single())
        assertEquals(tree.halfHeight,tree.y,.001f)
        keys(OK,LEFT,OK)
        assertEquals(SnowboxMode.PALETTE,g.mode)
        assertTrue(g.pieces.isEmpty())
    }

    private fun cubeColor() = g.pieces.first().tint

    @Test fun arrowsFollowCameraAndEditingCanBeCancelled() {
        keys(DOWN,OK,RIGHT,RIGHT,UP,OK,RIGHT,OK,RIGHT,OK)
        assertEquals(90f,g.camera.yaw,.001f)
        assertEquals(110,g.camera.zoom)
        keys(UP,OK,RIGHT,OK)
        settle()
        val original = g.pieces.single()
        assertEquals(-.6f,original.z,.001f)
        assertEquals(0f,original.x,.001f)
        keys(UP,OK,OK,DOWN,RIGHT,BACK)
        assertNull(g.draft)
        assertSame(original,g.pieces.single())
        keys(RIGHT,OK,UP,RIGHT,OK)
        assertEquals(45f,g.pieces.single().yaw,.001f)
        assertEquals(315f,g.pieces.single().pitch,.001f)
        keys(RIGHT,RIGHT,OK)
        repeat(30) { keys(UP) }
        keys(OK)
        assertEquals(4f,g.pieces.single().scale,.001f)
        keys(BACK,BACK,DOWN,LEFT,OK,LEFT,BACK)
        assertEquals(90f,g.camera.yaw,.001f)
        keys(LEFT,OK)
        assertEquals(SnowboxMode.GIF,g.mode)
    }

    @Test fun rotatedArchAndCircularFootprintsChangeContact() {
        val arch = SnowboxPiece(SnowboxShape.ARCH)
        val sphere = SnowboxPiece(SnowboxShape.SPHERE,x = 3f)
        assertTrue(arch.touches(sphere))
        assertTrue(sphere.touches(arch))
        arch.yaw = 90f
        assertFalse(arch.touches(sphere))
        sphere.x = 2.4f
        assertFalse(sphere.touches(SnowboxPiece(SnowboxShape.SPHERE)))
    }

    @Test fun boundsPauseResetAndExitAreRemoteOnly() {
        keys(OK)
        repeat(50) { keys(RIGHT,UP) }
        val p = checkNotNull(g.draft)
        assertTrue(hypot(p.x,p.z) + p.radius < 18.226f)
        keys(OK,BACK)
        val y = g.pieces.single().y
        repeat(90) { g.step() }
        assertEquals(y,g.pieces.single().y,.001f)
        keys(DOWN,DOWN,OK)
        assertTrue(g.muted)
        keys(UP,OK,OK)
        assertEquals(1,g.pieces.size)
        keys(OK,RIGHT,OK)
        assertTrue(g.pieces.isEmpty())
        keys(BACK,UP,OK)
        assertTrue(g.exit)
    }

    @Test fun unsavedExitDefaultsToCancelUntilTheGifIsInTheGallery() {
        keys(OK,OK,BACK,UP,OK)
        assertEquals(SnowboxMode.LEAVE,g.mode)
        assertFalse(g.confirm)
        keys(OK)
        assertEquals(SnowboxMode.PAUSE,g.mode)
        assertFalse(g.exit)
        for (error in listOf(PictureResult.LIMIT, PictureResult.ERROR, PictureResult.LOW_SPACE,
            PictureResult.UNAVAILABLE)) {
            g.exportFinished(error)
            keys(OK,RIGHT,BACK)
            assertFalse(g.exit)
            assertTrue(g.unsaved)
        }
        keys(OK,RIGHT,OK)
        assertTrue(g.exit)
        for (saved in listOf(PictureResult.SAVED, PictureResult.DUPLICATE, PictureResult.WARNING)) {
            val other = SnowboxGame(false)
            listOf(OK,OK).forEach(other::key)
            other.exportFinished(saved)
            assertFalse(other.unsaved)
            listOf(BACK,UP,OK).forEach(other::key)
            assertTrue(other.exit)
        }
    }

    @Test fun resumeRestoresAnEditableSceneAndPreviewWithoutRearmingAnExit() {
        keys(OK,OK,RIGHT,OK,RIGHT,RIGHT,OK)
        settle()
        keys(DOWN,OK,LEFT,UP,OK,RIGHT,OK,RIGHT,OK,UP,UP,OK,OK,RIGHT,MENU,UP,OK,RIGHT)
        assertEquals(SnowboxMode.LEAVE,g.mode)
        val restored = checkNotNull(SnowboxGame.restore(g.snapshot()))
        assertEquals(SnowboxMode.PAUSE,restored.mode)
        assertFalse(restored.confirm)
        assertEquals(0,restored.pauseItem)
        assertEquals(g.pieces,restored.pieces)
        assertEquals(g.camera,restored.camera)
        assertEquals(g.draft,checkNotNull(restored.draft))
        restored.key(OK)
        assertEquals(SnowboxMode.MOVE,restored.mode)
        restored.key(BACK)
        assertEquals(g.pieces,restored.pieces)
        assertNull(restored.draft)
    }

    @Test fun checkpointIsBoundedAndAnInterruptedCaptureReopensInTools() {
        repeat(48) { keys(OK,OK,RIGHT) }
        keys(DOWN,LEFT,OK)
        assertEquals(SnowboxMode.GIF,g.mode)
        val data = g.snapshot()
        assertTrue(data.size < 4096)
        assertNull(SnowboxGame.restore(data.copyOf(data.size-1)))
        assertNull(SnowboxGame.restore(data + 1.toByte()))
        assertNull(SnowboxGame.restore(ByteArray(4097)))
        val restored = checkNotNull(SnowboxGame.restore(data))
        assertEquals(g.pieces,restored.pieces)
        restored.key(OK)
        assertEquals(SnowboxMode.TOOLS,restored.mode)
        assertTrue(restored.unsaved)
        assertTrue(restored.moving)
    }

    @Test fun turntableDecodesWithIndependentGifReaderIncludingDictionaryResets() {
        val w = 151
        val h = 113
        val gif = SnowboxGif(w,h)
        val bytes = ByteArray(w*h*4)
        val random = Random(23)
        repeat(SnowboxGif.COUNT) { i ->
            if (i == 0) bytes.fill(0) else random.nextBytes(bytes)
            repeat(4) { bytes[(h-1)*w*4+it] = if (i%2 == 0) -1 else 0 }
            repeat(4) { bytes[bytes.size-4+it] = if (i%2 == 0) 0 else -1 }
            assertEquals(i == SnowboxGif.COUNT-1,gif.append(ByteBuffer.wrap(bytes)))
        }
        val out = ByteArrayOutputStream()
        gif.write(out)
        val input = ByteArrayInputStream(out.toByteArray())
        val signature = ByteArray(6)
        input.read(signature)
        assertEquals("GIF89a",String(signature))
        fun word() = input.read() + 256 * input.read()
        assertEquals(w,word())
        assertEquals(h,word())
        assertEquals(247,input.read())
        input.skip(2 + 256L * 3)
        assertEquals(33,input.read())
        assertEquals(255,input.read())
        subBlocks(input) // Loop extension.
        repeat(SnowboxGif.COUNT) { i ->
            assertEquals(33,input.read())
            assertEquals(249,input.read())
            val control = subBlocks(input)
            assertEquals(20,control[1].toInt())
            assertEquals(44,input.read())
            input.skip(4)
            assertEquals(w,word())
            assertEquals(h,word())
            assertEquals(0,input.read())
            assertEquals(8,input.read())
            val decoded = decode(subBlocks(input))
            assertEquals(w*h,decoded.size)
            assertEquals(if (i%2 == 0) 255 else 0,decoded[0].toInt() and 255)
            assertEquals(if (i%2 == 0) 0 else 255,decoded[w-1].toInt() and 255)
        }
        assertEquals(59,input.read())
        assertEquals(-1,input.read())
    }

    private fun subBlocks(input: ByteArrayInputStream): ByteArray {
        val data = ByteArrayOutputStream()
        while (true) {
            val size = input.read()
            if (size == 0) return data.toByteArray()
            val block = ByteArray(size)
            assertEquals(size,input.read(block))
            data.write(block)
        }
    }

    // Independent LZW decoder for the JVM tests. Uses no desktop imaging APIs.
    private fun decode(data: ByteArray): ByteArray {
        val output = ByteArrayOutputStream()
        val dict = Array(4096) { byteArrayOf(it.toByte()) }
        var index = 0
        var size = 258
        var previous = byteArrayOf()
        while (true) {
            val width = maxOf(9,32-Integer.numberOfLeadingZeros(size.coerceAtMost(4095)))
            var code = 0
            repeat(width) { bit ->
                code = code or (((data[index/8].toInt() shr (index%8)) and 1) shl bit)
                index++
            }
            if (code == 257) return output.toByteArray()
            if (code == 256) {
                previous = byteArrayOf()
                size = 258
                continue
            }
            assertTrue(code <= size)
            val entry = if (code == size) previous + previous.first() else dict[code]
            output.write(entry)
            if (previous.isNotEmpty() && size < dict.size) dict[size++] = previous + entry.first()
            previous = entry
        }
    }
}
