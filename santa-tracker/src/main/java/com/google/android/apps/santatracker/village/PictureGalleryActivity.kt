// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Bundle
import android.view.KeyEvent
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class PictureGalleryActivity : VillageScreen() {
    private lateinit var screen: PictureGalleryView
    private lateinit var image: ImageView
    private lateinit var nav: PictureNavigation
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var generation = 0
    private var page: IntRange? = null
    private var showing: Picture? = null
    private var deletePress: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nav = PictureNavigation(
            savedInstanceState?.takeIf { it.containsKey("focus") }?.getLong("focus"),
            savedInstanceState?.getLongArray("marks")?.asList().orEmpty(),
            savedInstanceState?.getBoolean("selecting") == true,
            savedInstanceState?.getBoolean("fullscreen") == true,
            savedInstanceState?.getBoolean("header") == true
        )
        image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(0xff06142b.toInt())
        }
        screen = PictureGalleryView(this, nav)
        screen.setOnClickListener { activate() }
        screen.setOnKeyListener { _, _, event -> handleKey(event) }
        setContentView(FrameLayout(this).apply {
            addView(image)
            addView(screen)
        })
        screen.requestFocus()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (screen.busy || screen.failed || !nav.back()) finish() else render()
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        nav.focus?.let { outState.putLong("focus", it) }
        outState.putLongArray("marks", nav.selected.toLongArray())
        outState.putBoolean("selecting", nav.selecting)
        outState.putBoolean("fullscreen", nav.fullscreen)
        outState.putBoolean("header", nav.header)
        super.onSaveInstanceState(outState)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onPause() {
        clearImages()
        super.onPause()
    }

    override fun onDestroy() {
        // An explicitly confirmed deletion can finish even if the viewer has been closed.
        worker.shutdown()
        super.onDestroy()
    }

    private fun clearImages() {
        generation++
        (image.drawable as? AnimatedImageDrawable)?.stop()
        image.setImageDrawable(null)
        showing = null
        deletePress = null
        page = null
        screen.thumbnails.clear()
        screen.decoding = false
        screen.unavailable = false
    }

    private fun refresh(remove: List<Picture> = emptyList()) {
        clearImages()
        screen.busy = true
        screen.changed()
        val ticket = generation
        val app = applicationContext
        worker.execute {
            val deleted = if (remove.isEmpty()) 0 else try {
                PictureStore.delete(app, remove)
            } catch (_: Exception) { 0 }
            if (ticket != generation) return@execute
            val result = try { PictureStore.list(app) } catch (_: Exception) { null }
            mainExecutor.execute update@{
                if (ticket != generation) return@update
                screen.busy = false
                screen.failed = result == null
                screen.pictures = result.orEmpty()
                if (result != null) {
                    nav.replace(result.map { it.id })
                    if (remove.isNotEmpty() && nav.selected.isEmpty()) nav.back()
                }
                if (deleted < remove.size) Toast.makeText(this, ui["gallery_delete_error"], Toast.LENGTH_LONG).show()
                render()
            }
        }
    }

    private fun handleKey(event: KeyEvent): Boolean {
        val down = event.action == KeyEvent.ACTION_DOWN
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE ->
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ->
                if (down && event.repeatCount == 0) screen.performClick()
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BUTTON_START -> if (down && event.repeatCount == 0 && ready()) {
                nav.actions()
                render()
            }
            else -> {
                val way = when (event.keyCode) {
                    KeyEvent.KEYCODE_DPAD_LEFT -> Way.LEFT
                    KeyEvent.KEYCODE_DPAD_RIGHT -> Way.RIGHT
                    KeyEvent.KEYCODE_DPAD_UP -> Way.UP
                    KeyEvent.KEYCODE_DPAD_DOWN -> Way.DOWN
                    else -> return false
                }
                if (ready() && nav.fullscreen && way == Way.DOWN) {
                    // Release Down before opening the dialog so key repeats cannot move off Cancel.
                    if (down && event.repeatCount == 0 && !screen.decoding) {
                        screen.changed()
                        deletePress = nav.focus
                    }
                    if (event.action == KeyEvent.ACTION_UP) {
                        val id = deletePress
                        deletePress = null
                        if (!event.isCanceled && id != null && id == nav.focus) confirm(setOf(id))
                    }
                } else if (down && ready() && event.repeatCount % 4 == 0) {
                    nav.move(way)
                    render()
                }
            }
        }
        return true
    }

    private fun ready() = !isFinishing && !screen.busy && !screen.failed && screen.pictures.isNotEmpty()

    private fun activate() {
        if (screen.busy || isFinishing) return
        if (screen.failed) return refresh()
        val requested = nav.activate()
        if (requested.isEmpty()) render() else confirm(requested)
    }

    private fun confirm(ids: Set<Long>) {
        val items = screen.pictures.filter { it.id in ids }
        if (items.isEmpty() || items.size != ids.size) return
        menuChoices(ui("gallery_delete", items.size), listOf(ui["cancel"], ui["delete"])) { option ->
            if (option == 1 && ready() && screen.pictures.filter { it.id in ids } == items) refresh(items)
        }
    }

    private fun render() {
        if (ready()) {
            if (nav.fullscreen) {
                val item = screen.pictures[nav.index]
                if (item != showing) showPicture(item)
            } else if (page != nav.visible) showPage(nav.visible)
        }
        screen.changed()
    }

    private fun showPage(range: IntRange) {
        if (showing != null) clearImages()
        page = range
        val items = range.map { screen.pictures[it] }
        screen.thumbnails.keys.retainAll(items.map { it.id }.toSet())
        val missing = items.filterNot { screen.thumbnails.containsKey(it.id) }
        val ticket = ++generation
        worker.execute {
            for (item in missing) {
                if (ticket != generation) return@execute
                // A GIF contributes just its first frame to the bounded eight-cell window.
                val thumbnail = decode(item, 384, 252) { source, listener ->
                    ImageDecoder.decodeBitmap(source, listener)
                }
                mainExecutor.execute {
                    if (ticket == generation) {
                        screen.thumbnails[item.id] = thumbnail
                        screen.invalidate()
                    }
                }
            }
        }
    }

    private fun showPicture(item: Picture) {
        clearImages()
        showing = item
        screen.decoding = true
        val ticket = generation
        worker.execute {
            if (ticket != generation) return@execute
            val full = decode(item, 1920, 1080) { source, listener ->
                ImageDecoder.decodeDrawable(source, listener)
            }
            mainExecutor.execute {
                if (ticket == generation) {
                    screen.decoding = false
                    screen.unavailable = full == null
                    image.setImageDrawable(full)
                    (full as? AnimatedImageDrawable)?.start()
                    screen.changed()
                }
            }
        }
    }

    private fun <T> decode(item: Picture, width: Int, height: Int,
                           read: (ImageDecoder.Source, ImageDecoder.OnHeaderDecodedListener) -> T): T? {
        if (item.size.bytes == null) return null
        return try {
            read(ImageDecoder.createSource(contentResolver, item.uri)) { decoder, info, _ ->
                val size = info.size
                val scale = minOf(width.toFloat() / size.width, height.toFloat() / size.height)
                if (scale < 1f) decoder.setTargetSize(
                    (size.width * scale).roundToInt().coerceAtLeast(1),
                    (size.height * scale).roundToInt().coerceAtLeast(1)
                )
            }
        } catch (_: Exception) { null }
    }
}
