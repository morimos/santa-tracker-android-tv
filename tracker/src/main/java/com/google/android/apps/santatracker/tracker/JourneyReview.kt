// Copyright 2026 Christmas Village TV contributors. SPDX-License-Identifier: Apache-2.0
package com.google.android.apps.santatracker.tracker

/** Post-flight navigation. A letter overlays its source without moving the journal or map. */
class JourneyReview(
    private val route: SantaRoute,
    private val journal: JourneyJournal,
    private val mail: JourneyMailbox,
    private val explorer: JourneyExplorer,
    private val facts: JourneyFacts
) {
    private var landing: JourneyFrame? = null
    var focus = JOURNAL
        private set
    var zoom = DEFAULT_ZOOM
        private set
    val summary get() = landing != null && !mail.open && !journal.open && !explorer.open && !facts.open

    /** Discard live selections on landing, including a card left open during the return. */
    fun start(frame: JourneyFrame) {
        if (!frame.finished && landing == null) return
        landing = frame.takeIf { it.finished }
        focus = JOURNAL
        zoom = DEFAULT_ZOOM
        journal.close()
        explorer.close()
        mail.close()
        mail.update(frame)
        facts.close()
        facts.update(frame, 0L, allowPreview = false)
    }

    fun restore(
        frame: JourneyFrame, focus: Int, zoom: Int, journalStop: Int,
        center: GeoPoint?, letter: Int, flipped: Boolean, fact: String? = null,
        journalKey: String? = null, readingNews: Boolean = false
    ) {
        start(frame)
        if (!frame.finished || focus !in JOURNAL..FACTS) return
        this.focus = focus
        when (focus) {
            JOURNAL -> if (journalKey != null || mail.delivered(journalStop)) {
                journal.show(frame, journalStop, review = true, key = journalKey, readingNews = readingNews)
                if (journal.entry?.kind == JournalKind.FACT && fact != null) facts.show(fact)
            }
            FACTS -> if (fact != null) facts.show(fact)
            EXPLORE -> if (center != null) {
                explorer.show(center)
                if (explorer.open) this.zoom = zoom.coerceIn(0, 4)
            }
        }
        // A step in the carousel may have changed the letter independently of its source.
        if ((focus == MAILBOX || journal.entry?.kind == JournalKind.CITY || explorer.open) && mail.delivered(letter)) {
            mail.show(letter, flipped)
        }
    }

    /** Mirror live list and carousel repeats, while panning at the remote's full rate. */
    fun move(dx: Int, dy: Int, repeat: Int = 0) {
        if (landing == null) return
        when {
            mail.open -> if (dx != 0 && repeat % 4 == 0) mail.step(dx)
            explorer.open -> explorer.move(dx, dy, repeat, zoom)
            repeat % 4 != 0 -> return
            facts.open -> if (dx != 0) facts.step(dx)
            journal.open -> journal.move(if (dx != 0) dx * 10 else dy)
            else -> focus = (focus + dx).coerceIn(JOURNAL, FACTS)
        }
    }

    /** Return false only for the map, where the host chooses a city or zoom level. */
    fun confirm(): Boolean {
        val frame = landing ?: return true
        when {
            facts.open -> return true
            mail.open -> mail.flip()
            journal.open -> journal.confirm(mail, facts)
            explorer.open -> return false
            focus == JOURNAL -> journal.show(frame, review = true)
            focus == MAILBOX -> mail.show()
            focus == FACTS -> facts.show()
            else -> explorer.start(route, route.stops.lastIndex - 1, frame)
        }
        return true
    }

    fun zoomBy(delta: Int) {
        if (landing != null && explorer.open && !mail.open) {
            zoom = (zoom.toLong() + delta).coerceIn(0L, 4L).toInt()
        }
    }

    /** Back at the summary lets the host return to the village. */
    fun back(): Boolean {
        if (landing == null) return false
        when {
            facts.open -> facts.close()
            mail.open -> mail.close()
            journal.newsOpen -> journal.closeNews()
            journal.open -> journal.close()
            explorer.open -> {
                explorer.close()
                zoom = DEFAULT_ZOOM
            }
            else -> return false
        }
        return true
    }

    companion object {
        const val JOURNAL = 0
        const val MAILBOX = 1
        const val EXPLORE = 2
        const val FACTS = 3
        private const val DEFAULT_ZOOM = 2
    }
}
