// SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.village

import android.animation.ValueAnimator
import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import android.graphics.Paint
import androidx.activity.ComponentActivity
import org.json.JSONObject
import java.util.Locale

private const val LANGUAGE = "language"
private val Context.settings get() = getSharedPreferences("appearance", Context.MODE_PRIVATE)
private fun Context.supportedTags() = assets.list("i18n").orEmpty().filter { it.endsWith(".json") }
    .map { it.removeSuffix(".json") }.toSet()

/** One immutable pack per activity. No Web code or network lookup on the TV. */
internal class TvText(context: Context, val tag: String) {
    val locale: Locale = Locale.forLanguageTag(tag)
    private val pack = context.assets.open("i18n/$tag.json").bufferedReader().use { JSONObject(it.readText()) }
    private val google = pack.getJSONObject("google")
    private val tv = pack.getJSONObject("tv")
    var origin = GameReturn.SECTION
    private fun raw(id: String): String = if (tv.has(id)) tv.getString(id) else google.getString(id)
    operator fun get(id: String): String = origin.caption(id, ::raw)
    fun destination(section: String): String = raw(origin.title ?: section)
    operator fun invoke(id: String, vararg args: Any): String {
        var result = get(id)
        args.forEachIndexed { index, value -> result = result.replace("{$index}", value.toString()) }
        return result
    }
    fun pages(): List<List<String>> {
        val pages = google.getJSONArray("pages")
        return List(pages.length()) { page ->
            val lines = pages.getJSONArray(page)
            List(lines.length()) { lines.getString(it) }
        }
    }
}

/** Reuse the screen's pack. A standalone view can use its own configuration in layout tools. */
internal fun Context.viewText(): TvText {
    if (this is VillageScreen) return ui
    return TvText(this, languageTag(null, resources.configuration.locales[0], supportedTags()))
}

/** Keep the language local to this app, including system dialogs on Android TV 11. */
abstract class VillageScreen : ComponentActivity() {
    internal lateinit var ui: TvText
        private set

    private var reveal: VillageCurtain? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        ui.origin = GameReturn.restore(intent.getStringExtra(GameReturn.EXTRA))
        super.onCreate(savedInstanceState)
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (savedInstanceState == null && this !is VillageActivity &&
            intent.getBooleanExtra(VillageCurtain.REVEAL, false) && ValueAnimator.areAnimatorsEnabled()) {
            reveal = VillageCurtain(this, opening = true).also { it.show() }
        }
    }

    override fun onPause() {
        reveal?.dismiss()
        reveal = null
        super.onPause()
    }

    override fun attachBaseContext(base: Context) {
        val tag = languageTag(base.settings.getString(LANGUAGE, null),
            base.resources.configuration.locales[0], base.supportedTags())
        ui = TvText(base, tag)
        val config = Configuration(base.resources.configuration)
        config.setLocale(ui.locale)
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    internal fun chooseLanguage() {
        val languages = supportedTags().map { tag ->
            val native = Locale.forLanguageTag(tag)
            tag to native.getDisplayName(native).replaceFirstChar { it.titlecase(native) }
        }.sortedWith(compareBy({ when (it.first) { "en" -> 0; "de" -> 1; else -> 2 } }, { it.second }))
        val systemTag = languageTag(null, applicationContext.resources.configuration.locales[0], supportedTags())
        val automatic = ui["automatic"] + " · " + languages.first { it.first == systemTag }.second
        val items = listOf("" to automatic) + languages
        val previous = settings.getString(LANGUAGE, null)
        val current = items.indexOfFirst { it.first == previous }.coerceAtLeast(0)
        val labels = items.mapIndexed { index, (_, label) -> if (index == current) "✓  $label" else label }
        menuChoices(ui["select-language"], labels, current, pageJump = true) { index ->
            val choice = items[index].first.takeIf { it.isNotEmpty() }
            if (choice != previous) {
                settings.edit().putString(LANGUAGE, choice).apply()
                recreate()
            }
        }
    }
}

internal fun Paint.fitLabel(text: String, maxWidth: Float) {
    val width = measureText(text)
    if (width > maxWidth) textSize *= maxWidth / width
}
