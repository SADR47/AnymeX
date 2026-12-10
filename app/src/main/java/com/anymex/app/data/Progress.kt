package com.anymex.app.data

import com.anymex.app.data.local.EntryEntity
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** Small helpers for the You tab. */
object Progress {
    fun parseTime(s: String?): Instant? = s?.let {
        runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() ?: runCatching { Instant.parse(it) }.getOrNull()
    }

    fun finishedThisYear(entries: List<EntryEntity>): Int {
        val zone = ZoneId.systemDefault()
        val year = LocalDate.now(zone).year
        return entries.count { e -> e.status == "completed" && parseTime(e.updatedAt)?.atZone(zone)?.year == year }
    }
}
