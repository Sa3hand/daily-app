package app.daily.notebook.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit.DAYS

data class Score(val done: Int, val of: Int)
fun days(from: LocalDate, to: LocalDate): List<LocalDate> = (0..DAYS.between(from, to)).map { from.plusDays(it) }

fun Book.spent(day: LocalDate) = entries.filter { it.day == day }.sumOf { it.amount }
fun Book.spent(month: YearMonth) = entries.filter { YearMonth.from(it.day) == month }.sumOf { it.amount }

/** The largest first. */
fun Book.byCategory(month: YearMonth): List<Pair<Category, Long>> = entries.filter { YearMonth.from(it.day) == month }.groupBy { category(it.category) }
    .map { (c, e) -> c to e.sumOf { it.amount } }.sortedByDescending { it.second }

/** The day it was made, or an earlier one that was ticked later. */
fun Book.start(h: Habit): LocalDate = starts[h.id] ?: h.from
/** Every day with a mark. */
fun Book.marked(h: Habit): Set<LocalDate> = ticks.filter { it.habit == h.id }.mapTo(HashSet()) { it.day } + if (h.link == null) emptySet() else sheets.keys.filter { plannerOf(it) != null && count(h, it) > 0 }

/** Thirty days, today last: how often it was done, -1 before the habit was there. */
fun Book.last30(h: Habit, today: LocalDate): List<Int> { val start = start(h); return (29L downTo 0L).map { val d = today.minusDays(it); if (d < start) -1 else count(h, d) } }

/** Days in a row. While today is still open, it counts from yesterday. A day that does not count does not break it. */
fun Book.streak(h: Habit, today: LocalDate): Int { var d = if (full(h, today)) today else today.minusDays(1); var n = 0; while (true) { if (full(h, d)) n++ else if (!isOff(h, d)) return n; d = d.minusDays(1) } }

/** On which days the habit was there: one that is only in trackers, on their days. */
fun Book.there(h: Habit): (LocalDate) -> Boolean { val start = start(h); val mine = trackers.filter { h.id in it.habits }; return { d -> if (h.always) d >= start else mine.any { d in it && d >= it.start(h.id) } || count(h, d) > 0 } }

/** How a habit did in a month: only days on which it was there, and not the days to come. */
fun Book.monthOf(h: Habit, month: YearMonth, today: LocalDate): Score? {
    if (h.to != null && month >= YearMonth.from(h.to)) return null
    val days = days(month.atDay(1), minOf(month.atEndOfMonth(), today)).filter(there(h)); val of = days.sumOf { due(h, it) }
    return if (of == 0) null else Score(days.sumOf { count(h, it) }, of)
}

/** Categories by how often they were used lately, for the first buttons in the entry window. */
fun Book.often(): List<Category> { val n = entries.takeLast(60).groupingBy { category(it.category).id }.eachCount(); return categories.sortedByDescending { n[it.id] ?: 0 } }
