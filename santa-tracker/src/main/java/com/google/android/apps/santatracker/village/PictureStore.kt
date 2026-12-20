// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import java.io.OutputStream

internal data class Picture(val id: Long, val uri: Uri, val name: String, val bytes: Long)

/** Call from workers only. A second editor must see the first editor's published image. */
internal object PictureStore {
    private val collection = Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val scope = "${Media.OWNER_PACKAGE_NAME} = ? AND ${Media.RELATIVE_PATH} = ? " +
        "AND ${Media.IS_PENDING} = 0 AND ${Media.IS_TRASHED} = 0"
    private val projection = arrayOf(
        Media._ID, Media.DISPLAY_NAME, Media.SIZE, Media.MIME_TYPE,
        Media.OWNER_PACKAGE_NAME, Media.RELATIVE_PATH, Media.IS_PENDING
    )

    @Synchronized
    fun list(context: Context): List<Picture> {
        val owner = context.packageName
        val cursor = context.contentResolver.query(
            collection, projection, scope, arrayOf(owner, PicturePolicy.PATH),
            "${Media.DATE_ADDED} DESC, ${Media._ID} DESC"
        )
        return checkNotNull(cursor).use {
            val items = mutableListOf<Picture>()
            while (it.moveToNext()) {
                val name = it.getString(1) ?: continue
                val owned = PicturePolicy.owns(
                    owner, it.getString(4), it.getString(5), it.getInt(6), name, it.getString(3)
                )
                if (!owned) continue
                val bytes = it.getLong(2)
                check(!it.isNull(2) && bytes >= 0)
                val id = it.getLong(0)
                items.add(Picture(id, ContentUris.withAppendedId(collection, id), name, bytes))
            }
            items
        }
    }

    @Synchronized
    fun delete(context: Context, items: List<Picture>): Int {
        val selected = items.toHashSet()
        val current = try { list(context) } catch (_: Exception) { return 0 }
        return current.count { item ->
            item in selected && try {
                // Guard against a rename, move or replacement even after the refresh.
                context.contentResolver.delete(
                    item.uri, "$scope AND ${Media.DISPLAY_NAME} = ? AND ${Media.SIZE} = ?",
                    arrayOf(context.packageName, PicturePolicy.PATH, item.name, item.bytes.toString())
                ) == 1
            } catch (_: Exception) { false }
        }
    }

    @Synchronized
    fun save(context: Context, prefix: String, encode: (OutputStream) -> Unit): PictureResult {
        val format = PicturePolicy.format(prefix) ?: return PictureResult.ERROR
        return try {
            val data = EncodedPicture().apply(encode)
            if (data.tooLarge) return PictureResult.LIMIT
            val size = data.size().toLong()
            if (size == 0L) return PictureResult.ERROR
            val current = list(context)
            val resolver = context.contentResolver
            for (item in current) {
                if (item.bytes != size) continue
                val input = checkNotNull(resolver.openInputStream(item.uri))
                if (input.use(data::matches)) return PictureResult.DUPLICATE
            }

            val storage = checkNotNull(context.getSystemService(StorageManager::class.java))
            // Reserve real free space. Reclaimable caches must not count towards the TV's reserve.
            val volume = checkNotNull(storage.primaryStorageVolume.directory)
            val usable = StatFs(volume.absolutePath).availableBytes
            val result = PicturePolicy.check(current.size, current.sumOf { it.bytes }, size, usable)
            if (result == PictureResult.SAVED || result == PictureResult.WARNING) {
                publish(context, prefix, format, data)
            }
            result
        } catch (_: Exception) { PictureResult.ERROR }
    }

    private fun publish(context: Context, prefix: String, format: PicturePolicy.Format, data: EncodedPicture) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(Media.DISPLAY_NAME, "$prefix-${System.currentTimeMillis()}.${format.extension}")
            put(Media.MIME_TYPE, format.mime)
            put(Media.RELATIVE_PATH, PicturePolicy.PATH)
            put(Media.IS_PENDING, 1)
        }
        val uri = checkNotNull(resolver.insert(collection, values))
        try {
            checkNotNull(resolver.openOutputStream(uri)).use(data::writeTo)
            values.clear()
            values.put(Media.IS_PENDING, 0)
            check(resolver.update(uri, values, null, null) == 1)
        } catch (error: Exception) {
            resolver.delete(
                uri, "${Media.IS_PENDING} = 1 AND ${Media.OWNER_PACKAGE_NAME} = ?", arrayOf(context.packageName)
            )
            throw error
        }
    }
}
