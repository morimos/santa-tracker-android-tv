// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer

/** Keep transparent ink in its original premultiplied format, without guides or previews. */
internal fun drawingLayers(
    layers: List<Bitmap?>, controls: (DataOutputStream) -> Unit
): (DataOutputStream) -> Unit {
    val header = ByteArrayOutputStream().apply { DataOutputStream(this).use(controls) }
    val images = layers.map { layer ->
        layer?.let { ByteBuffer.allocate(it.byteCount).also(it::copyPixelsToBuffer).array() }
    }
    return { out ->
        header.writeTo(out)
        for (image in images) {
            out.writeBoolean(image != null)
            if (image != null) out.write(image)
        }
    }
}

/** Dimensions always come from the editor, never a cache file. */
internal fun Bitmap.readInk(input: DataInputStream) {
    val data = ByteArray(byteCount)
    input.readFully(data)
    copyPixelsFromBuffer(ByteBuffer.wrap(data))
}
