// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import android.provider.MediaStore.Images.Media
import java.io.OutputStream

internal data class Picture(val id: Long, val uri: Uri, val name: String, val size: PictureSize)

/** Call from workers only. A second editor must see the first editor's published image. */
internal object PictureStore {
    private val collection = Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    private val scope = "${Media.OWNER_PACKAGE_NAME} = ? AND ${Media.RELATIVE_PATH} = ? " +
        "AND ${Media.IS_TRASHED} = 0"
    private val projection = arrayOf(
        Media._ID, Media.DISPLAY_NAME, Media.SIZE, Media.MIME_TYPE,
        Media.OWNER_PACKAGE_NAME, Media.RELATIVE_PATH, Media.IS_PENDING
    )

    @Synchronized
    fun list(context: Context): List<Picture> {
        val owner = context.packageName
        // All six exporters hold this same monitor until publication. A pending row
        // seen here is not a live export. Leave it for explicit removal in My pictures.
        val query = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, scope)
            putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, arrayOf(owner, PicturePolicy.PATH))
            putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER, "${Media.DATE_ADDED} DESC, ${Media._ID} DESC")
        }
        val cursor = context.contentResolver.query(collection, projection, query, null)
        return checkNotNull(cursor).use {
            val items = mutableListOf<Picture>()
            while (it.moveToNext()) {
                val name = it.getString(1) ?: continue
                if (it.isNull(6)) continue
                val pending = it.getInt(6)
                val owned = PicturePolicy.owns(
                    owner, it.getString(4), it.getString(5), pending, name, it.getString(3), includePending = true
                )
                if (!owned) continue
                val size = PictureSize(if (it.isNull(2)) null else it.getLong(2), pending == 1)
                val id = it.getLong(0)
                items.add(Picture(id, ContentUris.withAppendedId(collection, id), name, size))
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
                // A formerly pending file may have been published since confirmation.
                val bytes = item.size.reported
                val sizeClause = if (bytes == null) "${Media.SIZE} IS NULL" else "${Media.SIZE} = ?"
                context.contentResolver.delete(
                    item.uri, "$scope AND ${Media.DISPLAY_NAME} = ? AND ${Media.IS_PENDING} = ? AND $sizeClause",
                    listOfNotNull(context.packageName, PicturePolicy.PATH, item.name,
                        if (item.size.pending) "1" else "0", bytes?.toString()).toTypedArray()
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
            val used = PicturePolicy.usedBytes(current.map { it.size }) ?: return PictureResult.UNAVAILABLE
            val resolver = context.contentResolver
            for (item in current) {
                if (item.size.bytes != size) continue
                val input = checkNotNull(resolver.openInputStream(item.uri))
                if (input.use(data::matches)) return PictureResult.DUPLICATE
            }

            val storage = checkNotNull(context.getSystemService(StorageManager::class.java))
            // Reserve real free space. Reclaimable caches must not count towards the TV's reserve.
            val volume = checkNotNull(storage.primaryStorageVolume.directory)
            val usable = StatFs(volume.absolutePath).availableBytes
            val result = PicturePolicy.check(current.size, used, size, usable)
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
