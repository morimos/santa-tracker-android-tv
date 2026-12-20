// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.InputFilter
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentDialog
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.android.apps.santatracker.R
import kotlin.math.roundToInt

internal fun Context.recordElf(id: Int): Drawable? {
    if (id !in 0..5) return null
    return assets.open("elfexpress/elf-${id + 1}-front.webp").use { Drawable.createFromStream(it, null) }
}

internal fun VillageScreen.chooseRecordPlayer(
    title: String, current: RecordPlayer, recent: List<RecordPlayer>, picked: (RecordPlayer) -> Unit
) {
    if (!isFinishing && !isDestroyed) PlayerPicker(this, current, picked).show(title, recent)
}

// InputFilter.LengthFilter counts UTF-16 units. Keep the same code-point limit as the record book.
private val nicknameLimit = InputFilter { src, start, end, dest, from, to ->
    val room = RecordPlayer.LIMIT - Character.codePointCount(dest, 0, from) -
        Character.codePointCount(dest, to, dest.length)
    when {
        room <= 0 -> ""
        Character.codePointCount(src, start, end) <= room -> null
        else -> src.subSequence(start, Character.offsetByCodePoints(src, start, room))
    }
}

/** Everything is a draft until Confirm or Guest. Only the nickname button opens the IME. */
private class PlayerPicker(
    private val screen: VillageScreen, current: RecordPlayer, private val picked: (RecordPlayer) -> Unit
) : DefaultLifecycleObserver {
    private val ui = screen.ui
    private val dialog = ComponentDialog(screen, android.R.style.Theme_Material_Dialog_Alert)
    private var editor: AlertDialog? = null
    private val scale = screen.windowManager.currentWindowMetrics.bounds.let {
        minOf(it.width() / 1600f, it.height() / 900f)
    }
    private fun px(value: Int) = (value * scale).roundToInt()
    private val bold = Typeface.create(screen.resources.getFont(R.font.sans), 650, false)
    private var elf = current.elf.takeIf { it in 0..5 } ?: 0
    private var name = current.name
    private val elves = Array(6) { screen.recordElf(it) }
    private val confirm = button(ui["confirm"]) { finish(RecordPlayer(name, elf)) }
    private val nickname = button("") { editName() }
    private val panel = LinearLayout(screen).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(32), px(22), px(32), px(30))
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(0xff5115b9.toInt(), 0xff30097e.toInt())).apply {
            cornerRadius = px(42).toFloat()
            setStroke(px(3), 0x55ffffff)
        }
    }

    private fun label(value: String, size: Int) = TextView(screen).apply {
        id = View.generateViewId()
        text = value
        typeface = bold
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        maxLines = 1
        setAutoSizeTextTypeUniformWithConfiguration(px(14), px(size), 1, TypedValue.COMPLEX_UNIT_PX)
    }

    private fun tile(color: Int, stroke: Int) = GradientDrawable().apply {
        cornerRadius = px(24).toFloat()
        setColor(color)
        setStroke(px(5), stroke)
    }

    private fun button(value: String, size: Int = 31, click: () -> Unit) = label(value, size).apply {
        isFocusableInTouchMode = true
        setDefaultFocusHighlightEnabled(false)
        setPadding(px(12), px(6), px(12), px(6))
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), tile(0xff7741e4.toInt(), Color.WHITE))
            addState(intArrayOf(android.R.attr.state_selected), tile(0xff215887.toInt(), 0xffffda62.toInt()))
            addState(intArrayOf(), tile(0x26130a46, 0x40ffffff))
        }
        setOnClickListener { click() }
    }

    private fun row(height: Int, cells: List<View>) {
        val line = LinearLayout(screen)
        for (cell in cells) {
            line.addView(cell, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply {
                setMargins(px(7), px(8), px(7), px(8))
            })
        }
        panel.addView(line, MATCH_PARENT, px(height))
    }

    private fun portrait(id: Int, height: Int): Drawable? {
        val image = elves.getOrNull(id)?.constantState?.newDrawable(screen.resources) ?: return null
        image.setBounds(0, 0, image.intrinsicWidth * px(height) / image.intrinsicHeight, px(height))
        return image
    }

    fun show(title: String, recent: List<RecordPlayer>) {
        panel.addView(label(title, 54).apply { typeface = resources.getFont(R.font.lobster) },
            MATCH_PARENT, px(84))
        val initialElf = elf
        val guest = button(ui["record_guest"]) { finish(RecordPlayer()) }
        val cancel = button(ui["cancel"]) { dialog.dismiss() }
        val cards = elves.indices.map { index ->
            button("${ui["record_elf"]} ${index + 1}", 24) { nickname.requestFocus() }.apply {
                setCompoundDrawables(null, portrait(index, 162), null, null)
                compoundDrawablePadding = px(4)
                nextFocusDownId = nickname.id
            }
        }
        fun update() {
            cards.forEachIndexed { index, card -> card.isSelected = elf == index }
            nickname.nextFocusUpId = cards[elf].id
            showName()
        }
        cards.forEachIndexed { index, card ->
            card.setOnFocusChangeListener { _, focused ->
                if (focused) {
                    elf = index
                    update()
                }
            }
        }
        val shortcuts = recent.filter { it.elf in elves.indices }.distinct().take(4).map { player ->
            val text = player.name.ifBlank { "${ui["record_elf"]} ${player.elf + 1}" }
            button(text, 28) {
                elf = player.elf
                name = player.name
                update()
                confirm.requestFocus()
            }.apply {
                setCompoundDrawables(portrait(player.elf, 56), null, null, null)
                compoundDrawablePadding = px(8)
            }
        }
        if (shortcuts.isNotEmpty()) row(94, shortcuts)
        row(248, cards)
        row(104, listOf(nickname))
        nickname.nextFocusDownId = confirm.id
        row(100, listOf(confirm, guest, cancel))
        update()
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setDimAmount(.6f)
        dialog.setContentView(panel)
        var pressed = KeyEvent.KEYCODE_UNKNOWN
        dialog.setOnKeyListener { _, code, event ->
            val down = event.action == KeyEvent.ACTION_DOWN
            if (down) screen.onUserInteraction()
            when (code) {
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_MENU,
                KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_BACK -> {
                    if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) dialog.dismiss()
                    true
                }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
                KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (down && event.repeatCount == 0) pressed = code
                    if (event.action == KeyEvent.ACTION_UP && pressed == code) {
                        pressed = KeyEvent.KEYCODE_UNKNOWN
                        if (!event.isCanceled) dialog.currentFocus?.performClick()
                    }
                    true
                }
                else -> false
            }
        }
        screen.lifecycle.addObserver(this)
        dialog.setOnDismissListener { screen.lifecycle.removeObserver(this) }
        dialog.show()
        dialog.window?.setLayout(px(1160), WRAP_CONTENT)
        cards[initialElf].requestFocus()
    }

    private fun showName() {
        nickname.text = listOf(ui["record_name"], name.ifEmpty { "＋" }).joinToString("    ")
    }

    private fun editName() {
        val builder = AlertDialog.Builder(screen)
        val input = EditText(builder.context).apply {
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or
                EditorInfo.IME_FLAG_NO_EXTRACT_UI
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO
            isSaveEnabled = false
            filters = arrayOf(nicknameLimit)
            setText(name)
            setSelection(length())
            hint = ui["record_name"]
        }
        val field = LinearLayout(builder.context).apply {
            setPadding(px(38), px(10), px(38), px(8))
            addView(input, MATCH_PARENT, WRAP_CONTENT)
        }
        val prompt = builder.setTitle("${ui["record_name"]}  (${RecordPlayer.LIMIT})")
            .setView(field)
            .setNegativeButton(ui["cancel"], null)
            .setPositiveButton(ui["confirm"]) { _, _ ->
                name = RecordPlayer.nickname(input.text.toString())
                showName()
                confirm.requestFocus()
            }.create()
        input.setOnEditorActionListener { _, action, _ ->
            if (action != EditorInfo.IME_ACTION_DONE) false
            else prompt.getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        }
        editor = prompt
        prompt.setOnDismissListener { editor = null }
        prompt.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        input.requestFocus()
        prompt.show()
    }

    private fun finish(player: RecordPlayer) {
        dialog.dismiss()
        picked(player)
    }

    override fun onDestroy(owner: LifecycleOwner) {
        editor?.dismiss()
        dialog.dismiss()
    }
}
