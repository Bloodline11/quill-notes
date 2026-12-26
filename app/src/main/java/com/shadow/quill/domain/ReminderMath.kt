package com.shadow.quill.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class ReminderPreset(val label: String, val atMs: Long)

object ReminderMath {
    const val SNOOZE_MS = 10 * 60 * 1000L

    private fun ms(dt: LocalDateTime, zone: ZoneId) = dt.atZone(zone).toInstant().toEpochMilli()

    fun presets(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): List<ReminderPreset> {
        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone)
        val today = now.toLocalDate()
        val out = ArrayList<ReminderPreset>()
        val evening = LocalDateTime.of(today, LocalTime.of(18, 0))
        if (now.isBefore(evening.minusMinutes(30))) out += ReminderPreset("Today 18:00", ms(evening, zone))
        else out += ReminderPreset("In 1 hour", ms(now.plusHours(1).withSecond(0).withNano(0), zone))
        out += ReminderPreset("Tomorrow 09:00", ms(LocalDateTime.of(today.plusDays(1), LocalTime.of(9, 0)), zone))
        val sat = today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY))
        out += ReminderPreset("Saturday 09:00", ms(LocalDateTime.of(sat, LocalTime.of(9, 0)), zone))
        val mon = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        out += ReminderPreset("Monday 09:00", ms(LocalDateTime.of(mon, LocalTime.of(9, 0)), zone))
        return out
    }

    fun snoozeTime(nowMs: Long) = nowMs + SNOOZE_MS

    /** Short chip text: "Today 09:00", "Tomorrow 09:00", "Sat 10:00", "12 Jan 09:00". */
    fun chipText(atMs: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(atMs), zone)
        val today = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone).toLocalDate()
        val time = t.format(DateTimeFormatter.ofPattern("HH:mm"))
        val days = java.time.temporal.ChronoUnit.DAYS.between(today, t.toLocalDate())
        return when {
            days == 0L -> "Today $time"
            days == 1L -> "Tomorrow $time"
            days in 2..6 -> t.format(DateTimeFormatter.ofPattern("EEE", Locale.UK)) + " $time"
            else -> t.format(DateTimeFormatter.ofPattern("d MMM", Locale.UK)) + " $time"
        }
    }

    fun relativeEdited(updatedAt: Long, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val diff = nowMs - updatedAt
        val min = diff / 60_000
        return when {
            diff < 60_000 -> "Edited just now"
            min < 60 -> "Edited $min min ago"
            min < 60 * 24 -> "Edited ${min / 60} h ago"
            else -> "Edited " + Instant.ofEpochMilli(updatedAt).atZone(zone).toLocalDate()
                .format(DateTimeFormatter.ofPattern("d MMM", Locale.UK))
        }
    }

    data class Plan(val toSchedule: List<Pair<Long, Long>>, val fireNow: List<Long>)

    /** After reboot: future reminders are re-armed, missed (unfired) ones are shown straight away. */
    fun planAfterBoot(reminders: List<Triple<Long, Long, Boolean>>, nowMs: Long): Plan {
        val sched = ArrayList<Pair<Long, Long>>(); val fire = ArrayList<Long>()
        for ((id, at, fired) in reminders) {
            if (fired) continue
            if (at > nowMs) sched += id to at else fire += id
        }
        return Plan(sched, fire)
    }
}

object TrashRules {
    const val DAY_MS = 24L * 60 * 60 * 1000
    fun isExpired(trashedAt: Long, nowMs: Long, retentionDays: Int) = nowMs - trashedAt >= retentionDays * DAY_MS
    fun daysLeft(trashedAt: Long, nowMs: Long, retentionDays: Int): Int =
        (retentionDays - ((nowMs - trashedAt) / DAY_MS).toInt()).coerceAtLeast(0)
}
