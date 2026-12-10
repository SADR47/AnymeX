package com.anymex.app.data

import com.anymex.app.data.local.EntryEntity
import com.anymex.app.data.local.WatchLog
import com.anymex.app.data.remote.AnimeStats
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Quiet gamification: weekly streaks, weekly recap and badges. All computed locally. */
object Progress {
    private val zone: ZoneId get() = ZoneId.systemDefault()

    fun parseTime(s: String?): Instant? = s?.let {
        runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() ?: runCatching { Instant.parse(it) }.getOrNull()
    }

    private fun weekOf(date: LocalDate): LocalDate = date.with(DayOfWeek.MONDAY)
    private fun weekOf(i: Instant): LocalDate = weekOf(i.atZone(zone).toLocalDate())

    /** Mondays of every week with any activity (app log + last-updated times from MAL). */
    fun activeWeeks(log: List<WatchLog>, entries: List<EntryEntity>): Set<LocalDate> =
        (log.map { weekOf(Instant.ofEpochMilli(it.at)) } + entries.mapNotNull { parseTime(it.updatedAt)?.let(::weekOf) }).toSet()

    /** Consecutive active weeks, ending this week (or last week, so Monday doesn't reset it). */
    fun streak(weeks: Set<LocalDate>, today: LocalDate = LocalDate.now(zone)): Int {
        var w = weekOf(today)
        if (w !in weeks) w = w.minusWeeks(1)
        var n = 0
        while (w in weeks) {
            n++
            w = w.minusWeeks(1)
        }
        return n
    }

    data class Recap(val episodes: Int, val finished: List<String>, val titles: Int)

    /** Last Monday–Sunday, or null when nothing happened. */
    fun lastWeek(log: List<WatchLog>, entries: List<EntryEntity>, today: LocalDate = LocalDate.now(zone)): Recap? {
        val start = weekOf(today).minusWeeks(1)
        val end = start.plusWeeks(1)
        fun inWeek(i: Instant): Boolean = i.atZone(zone).toLocalDate().let { !it.isBefore(start) && it.isBefore(end) }
        val rows = log.filter { inWeek(Instant.ofEpochMilli(it.at)) }
        val touched = entries.filter { e -> parseTime(e.updatedAt)?.let(::inWeek) == true }
        if (rows.isEmpty() && touched.isEmpty()) return null
        val finished = (rows.filter { it.finished }.map { it.title } +
            touched.filter { it.status == "completed" }.map { it.title }).distinct()
        val titles = (rows.map { it.type + it.malId } + touched.map { it.type + it.malId }).distinct().size
        return Recap(rows.filter { it.type == MediaType.Anime.name }.sumOf { it.delta }, finished, titles)
    }

    fun mondayKey(today: LocalDate = LocalDate.now(zone)): String = weekOf(today).toString()

    data class Badge(val id: String, val name: String, val description: String, val earned: Boolean)

    fun badges(entries: List<EntryEntity>, stats: AnimeStats?, streak: Int): List<Badge> {
        val anime = entries.filter { it.type == MediaType.Anime.name }
        val manga = entries.filter { it.type == MediaType.Manga.name }
        val episodes = stats?.episodes ?: anime.sumOf { it.progress }
        val finishedThisYear = finishedThisYear(entries)
        return listOf(
            Badge("first", "First finish", "Complete any title", entries.any { it.status == "completed" }),
            Badge("century", "Centurion", "Watch 100 episodes", episodes >= 100),
            Badge("thousand", "Thousand club", "Watch 1,000 episodes", episodes >= 1000),
            Badge("marathon", "Marathoner", "Finish a 100+ episode series", anime.any { it.status == "completed" && it.total >= 100 }),
            Badge("reader", "Bookworm", "Finish a manga", manga.any { it.status == "completed" }),
            Badge("critic", "Critic", "Score 25 titles", entries.count { it.score > 0 } >= 25),
            Badge("roll", "On a roll", "Finish 3 titles this year", finishedThisYear >= 3),
            Badge("streak", "Steady", "Keep a 4-week streak", streak >= 4),
        )
    }

    fun finishedThisYear(entries: List<EntryEntity>): Int {
        val year = LocalDate.now(zone).year
        return entries.count { e -> e.status == "completed" && parseTime(e.updatedAt)?.atZone(zone)?.year == year }
    }
}
