package com.postpole.zonepip.engine

import java.time.DayOfWeek
import java.time.LocalDate

/** The daily level for [date]. [attempt] is how many seeds were rejected before this one. */
class DailyLevel(val date: LocalDate, val attempt: Int, val seedKey: String, val level: Level) {
    val id: String get() = DailyPuzzle.idFor(date)
}

/**
 * Daily puzzle: the level is generated on the device from the local date, so every player gets the
 * same level on the same date. No server involved.
 */
object DailyPuzzle {
    const val ID_PREFIX = "daily-"
    private const val MAX_ATTEMPTS = 200

    /** Grid size by weekday: 5 Mon-Tue, 6 Wed-Thu, 7 Fri-Sat, 8 Sun. */
    val SIZE_BY_DAY: Map<DayOfWeek, Int> = mapOf(
        DayOfWeek.MONDAY to 5,
        DayOfWeek.TUESDAY to 5,
        DayOfWeek.WEDNESDAY to 6,
        DayOfWeek.THURSDAY to 6,
        DayOfWeek.FRIDAY to 7,
        DayOfWeek.SATURDAY to 7,
        DayOfWeek.SUNDAY to 8,
    )

    fun sizeFor(day: DayOfWeek): Int = SIZE_BY_DAY.getValue(day)

    fun idFor(date: LocalDate): String = ID_PREFIX + date

    /** The date of a daily level id, or null if [id] isn't one. */
    fun dateOf(id: String): LocalDate? =
        if (id.startsWith(ID_PREFIX)) runCatching { LocalDate.parse(id.removePrefix(ID_PREFIX)) }.getOrNull() else null

    /** Seed text: `yyyy-MM-dd` for the first try, then `yyyy-MM-dd#1`, `#2`, ... */
    fun seedKey(date: LocalDate, attempt: Int): String = if (attempt == 0) date.toString() else "$date#$attempt"

    /** Stable 64-bit seed from text (FNV-1a over UTF-8), independent of platform hashing. */
    fun seedOf(key: String): Long {
        var h = -0x340d631b7bdddcdbL // FNV offset basis
        for (b in key.toByteArray(Charsets.UTF_8)) {
            h = (h xor (b.toLong() and 0xff)) * 0x100000001b3L
        }
        return h
    }

    /**
     * The level for [date]. Each candidate is checked for exactly one solution; if the check fails
     * (or [build] throws) the seed key advances to `date#n` until one passes.
     */
    fun generate(
        date: LocalDate,
        build: (size: Int, seed: Long) -> Level = Generator::generateUnique,
    ): DailyLevel {
        val size = sizeFor(date.dayOfWeek)
        for (attempt in 0 until MAX_ATTEMPTS) {
            val key = seedKey(date, attempt)
            val level = try {
                build(size, seedOf(key))
            } catch (e: IllegalStateException) {
                null
            }
            if (level != null && LevelValidator.isPlayable(level)) return DailyLevel(date, attempt, key, level)
        }
        throw IllegalStateException("No daily level found for $date")
    }
}
