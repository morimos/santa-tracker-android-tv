// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import com.google.android.apps.santatracker.tracker.JourneyMap
import com.google.android.apps.santatracker.tracker.SantaRoute
import java.time.Instant
import kotlin.math.roundToInt

/** The directory and map share one confirmation path. Only an explicit choice changes the preference. */
internal class HomePicker(
    private val activity: VillageScreen,
    private val route: SantaRoute,
    private val places: JourneyPlaces,
    private val map: JourneyMap,
    private val departure: Instant,
    private val onSelected: (Int?) -> Unit
) {
    private val ui = activity.ui
    private val stops = route.stops
    private val cities = 1 until stops.lastIndex
    private val countries by lazy { homeCountries(route, places, ui.locale) }
    private var dialog: ComponentDialog? = null
    val showing get() = dialog?.isShowing == true

    companion object {
        private const val CITY = "city"
        private fun preferences(context: Context) =
            context.getSharedPreferences("journey_home", Context.MODE_PRIVATE)

        // JourneyForecast.find resolves and validates the ID against this season's route.
        fun savedId(context: Context): String? = preferences(context).getString(CITY, null)
    }

    fun savedId(): String? = savedId(activity)

    fun show(suggested: Int, selected: Int?) {
        if (showing || activity.isFinishing || activity.isDestroyed || suggested !in cities) return
        directory(suggested, selected?.takeIf { it in cities }, 0)
    }

    private fun directory(suggested: Int, selected: Int?, focus: Int) {
        val sheet = Sheet(suggested, selected)
        dialog = sheet.window
        sheet.open(focus)
    }

    private fun chooseOnMap(suggested: Int, selected: Int?) {
        dismiss()
        val window = ComponentDialog(activity, android.R.style.Theme_Material_NoActionBar_Fullscreen)
        dialog = window
        val view = HomeMapView(activity, map, route, places, departure, selected ?: suggested)
        fun back() {
            if (dialog !== window || view.closeActions()) return
            dismiss()
            directory(suggested, selected, 2)
        }
        window.setContentView(view)
        window.onBackPressedDispatcher.addCallback(object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = back()
        })
        window.setOnKeyListener { _, code, event ->
            if (event.action == KeyEvent.ACTION_DOWN) activity.onUserInteraction()
            when (code) {
                KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> {
                    if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) back()
                    true
                }
                else -> view.handleKey(code, event, ::confirm)
            }
        }
        window.setOnDismissListener { if (dialog === window) dialog = null }
        window.show()
        view.requestFocus()
    }

    fun dismiss() {
        dialog?.dismiss()
        dialog = null
    }

    private fun confirm(index: Int?) {
        if (!showing || activity.isFinishing || activity.isDestroyed) return
        // SharedPreferences removes the key when passed null. Never persist an inferred location.
        preferences(activity).edit().putString(CITY, index?.let { stops[it].id }).apply()
        dismiss()
        onSelected(index)
    }

    private inner class Sheet(private val suggested: Int, private val selected: Int?) {
        val window = ComponentDialog(activity, android.R.style.Theme_Material_Dialog_Alert)
        private val heading = TextView(window.context)
        private val list = ListView(window.context)
        private var back: () -> Unit = ::dismiss
        private fun dp(value: Int) = (value * activity.resources.displayMetrics.density).roundToInt()

        fun open(focus: Int) {
            window.requestWindowFeature(Window.FEATURE_NO_TITLE)
            window.setCanceledOnTouchOutside(false)
            window.setContentView(LinearLayout(window.context).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(0xff103959.toInt())
                setPadding(dp(12), dp(10), dp(12), dp(12))
                addView(heading.apply {
                    setTextColor(Color.WHITE)
                    setTypeface(typeface, Typeface.BOLD)
                    textSize = 21f
                    setPadding(dp(16), dp(8), dp(16), dp(14))
                })
                addView(list.apply {
                    divider = null
                    isVerticalScrollBarEnabled = true
                    isScrollbarFadingEnabled = false
                    selector = GradientDrawable().apply {
                        cornerRadius = dp(8).toFloat()
                        setColor(0xff00785a.toInt())
                        setStroke(dp(3), 0xffffda70.toInt())
                    }
                })
            })
            window.onBackPressedDispatcher.addCallback(object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = back()
            })
            window.setOnKeyListener { _, code, event ->
                if (event.action == KeyEvent.ACTION_DOWN) activity.onUserInteraction()
                when (code) {
                    KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE ->
                        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) back()
                    KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT ->
                        if (event.action == KeyEvent.ACTION_DOWN && list.count > 0 && inDirectory) {
                            val jump = if (code == KeyEvent.KEYCODE_DPAD_LEFT) -10 else 10
                            list.setSelection((list.selectedItemPosition + jump).coerceIn(0, list.count - 1))
                        }
                    else -> return@setOnKeyListener false
                }
                true
            }
            window.setOnDismissListener { if (dialog === window) dialog = null }
            window.show()
            val width = minOf(dp(520), activity.resources.displayMetrics.widthPixels * 4 / 5)
            window.window?.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
            overview(focus)
        }

        private var inDirectory = false
        private fun label(index: Int) = places.name(stops[index]) + "  ·  " + places.country(stops[index])

        private fun overview(focus: Int) {
            inDirectory = false
            val title = ui["home_location"] + (selected?.let { "\n" + label(it) } ?: "")
            val choices = mutableListOf(ui["home_suggest"] + "\n" + label(suggested),
                ui["home_choose"], ui["home_map"])
            if (selected != null) choices.add(ui["home_clear"])
            choices.add(ui["back"])
            page(title, choices, focus, ::dismiss) { position ->
                when (position) {
                    0 -> confirm(suggested)
                    1 -> regions(countries.indexOfFirst { (selected ?: suggested) in it.cities })
                    2 -> chooseOnMap(suggested, selected)
                    choices.lastIndex -> dismiss()
                    else -> confirm(null)
                }
            }
        }

        private fun regions(focus: Int) {
            inDirectory = true
            page(ui["home_country"], countries.map { it.name }, focus, { overview(1) }) { position ->
                val country = countries[position]
                val indices = country.cities
                val initial = indices.indexOf(selected ?: suggested).coerceAtLeast(0)
                page(country.name, indices.map { places.name(stops[it]) }, initial, { regions(position) }) {
                    confirm(indices[it])
                }
            }
        }

        private fun page(title: String, labels: List<String>, focus: Int, previous: () -> Unit, choose: (Int) -> Unit) {
            back = previous
            heading.text = if (labels.size > 10) "$title    ↔ 10" else title
            list.adapter = object : ArrayAdapter<String>(window.context, 0, labels) {
                override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                    val row = convertView as? TextView ?: TextView(context).apply {
                        gravity = Gravity.CENTER_VERTICAL or Gravity.START
                        setTextColor(Color.WHITE)
                        textSize = 18f
                        minHeight = dp(50)
                        setPadding(dp(18), dp(10), dp(18), dp(10))
                    }
                    row.text = labels[position]
                    return row
                }
            }
            list.setOnItemClickListener { _, _, index, _ -> choose(index) }
            list.requestFocus()
            list.setSelection(focus)
        }
    }
}
