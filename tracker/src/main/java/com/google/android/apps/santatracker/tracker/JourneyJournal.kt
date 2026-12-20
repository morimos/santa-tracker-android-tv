/*
 * Copyright 2019. Google LLC
 * Copyright 2026 Christmas Village TV contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Adapted from Google Santa Tracker Android's TrackerViewModel and
 * DestinationViewHolder. Use the offline itinerary for the TV destination list.
 */
package com.google.android.apps.santatracker.tracker

/** Only a flight target can appear ahead of schedule. Its key survives touchdown. */
class JourneyJournal(private val route: SantaRoute, private val factIds: Set<String> = emptySet()) {
    private var home: Int? = null
    private var timeline: JourneyTimeline? = null
    private var recentCount = 0
    private var recentEntries = emptyList<JournalEntry>()
    private var released = 0
    private var preview: JournalEntry? = null
    private var visitedThrough = 0
    var position = 0
        private set
    var newsOpen = false
        private set
    val size get() = released + if (preview == null) 0 else 1
    val open get() = size > 0
    val entry get() = if (open) entryAt(position) else null
    val selected get() = entry?.stop ?: 0
    val newest get() = preview?.stop ?: visitedThrough
    val pending get() = preview != null && position == 0

    /** A location change is made from the map, never from within the journal. */
    fun selectHome(index: Int?) {
        if (home == index) return
        close()
        home = index
        timeline = null
        recentCount = 0
        recentEntries = emptyList()
    }

    private fun schedule() = timeline ?: JourneyTimeline(route, factIds, home).also { timeline = it }

    /** Passive sidebar. The dashboard already names the flight target, so only show released events. */
    fun recent(frame: JourneyFrame): List<JournalEntry> {
        if (frame.stopIndex == 0 || frame.finished) return emptyList()
        val source = schedule()
        val count = source.count(frame)
        if (count != recentCount) {
            recentEntries = source.entries.subList(maxOf(0, count - 3), count).asReversed()
            recentCount = count
        }
        return recentEntries
    }

    /** The on-screen order is the reverse of the timeline's released prefix. */
    fun entryAt(position: Int): JournalEntry {
        require(position in 0 until size)
        if (position == 0) preview?.let { return it }
        return checkNotNull(timeline).entries[size - 1 - position]
    }

    fun show(frame: JourneyFrame, preferred: Int? = null, review: Boolean = false,
             key: String? = null, readingNews: Boolean = false) {
        close()
        updateRows(frame, review)
        if (!open) return
        // Map pins always lead to the city itself, not another event at that location.
        val index = when {
            key != null -> (0 until size).firstOrNull { entryAt(it).key == key }
            preferred != null -> (0 until size).firstOrNull {
                val row = entryAt(it)
                row.kind == JournalKind.CITY && row.stop == preferred
            }
            else -> null
        }
        position = index ?: 0
        newsOpen = readingNews && key != null && index != null && entry?.isNews == true
    }

    fun update(frame: JourneyFrame, review: Boolean = false) {
        if (open) updateRows(frame, review)
    }

    private fun updateRows(frame: JourneyFrame, review: Boolean) {
        if (frame.stopIndex == 0 || frame.finished != review) return close()
        val source = schedule()
        val count = source.count(frame)
        val target = frame.stopIndex.takeIf { !frame.visiting && it < route.stops.lastIndex }
        if (count == released && target == preview?.stop) return
        val old = entry
        released = count
        visitedThrough = minOf(frame.visitedThrough, route.stops.lastIndex - 1)
        preview = target?.let { JournalEntry(JournalKind.CITY, it, route.stops[it].arrival) }
        // Keep the same event while reading, even if several events share a stop or a timestamp.
        val restored = old?.let { row -> (0 until size).firstOrNull { entryAt(it).key == row.key } }
        if (restored == null) newsOpen = false
        position = restored ?: 0
    }

    fun move(rows: Int) {
        if (open && !newsOpen) position = (position.toLong() + rows).coerceIn(0L, size - 1L).toInt()
    }

    fun readable(mail: JourneyMailbox): Boolean {
        val row = entry ?: return false
        return row.kind != JournalKind.CITY || (!pending && mail.delivered(row.stop))
    }

    fun confirm(mail: JourneyMailbox, facts: JourneyFacts) {
        val row = entry ?: return
        if (!readable(mail)) return
        when (row.kind) {
            JournalKind.CITY -> mail.show(row.stop)
            JournalKind.FACT -> facts.show(checkNotNull(row.factId))
            else -> newsOpen = !newsOpen
        }
    }

    fun closeNews() { newsOpen = false }

    fun close() {
        released = 0
        preview = null
        visitedThrough = 0
        position = 0
        newsOpen = false
    }

    private val JournalEntry.isNews get() = kind != JournalKind.CITY && kind != JournalKind.FACT
}
