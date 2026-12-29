package app.daily.notebook.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

/** A day that does not count, for one habit or for all of them (EVERY). What was done anyway still counts. */
data class Off(val day: LocalDate, val habit: String)
const val EVERY = "*"

fun Book.isOff(h: Habit, day: LocalDate) = off.isNotEmpty() && (Off(day, EVERY) in off || Off(day, h.id) in off)
/** How much a day counts for: all parts of the habit. On a day that does not count, or before the habit was there (`free`), only what was done anyway. */
fun Book.due(h: Habit, day: LocalDate, free: Boolean = false) = if (free || isOff(h, day)) count(h, day) else h.parts
/** The last day of the days off that go on today, or null. */
fun Book.offUntil(today: LocalDate): LocalDate? = generateSequence(today) { it.plusDays(1) }.takeWhile { Off(it, EVERY) in off }.lastOrNull()

/** off FROM UNTIL 1/0 [HABIT] */
internal fun Book.off(a: List<String>, today: LocalDate): Book {
    val from = LocalDate.parse(a[0]); val to = LocalDate.parse(a[1]); val h = a.getOrNull(3) ?: EVERY
    if (to < from) throw Refused("The last day is before the first day.")
    if (DAYS.between(from, to) > 365 || to > today.plusDays(366)) throw Refused("Choose days within one year.")
    if (h != EVERY && habits.none { it.id == h }) return this
    return copy(off = days(from, to).fold(off) { o, d -> val all = Off(d, EVERY); val one = Off(d, h)
        if (a[2] == "1") { if (all in o) o else o + one }
        else if (h != EVERY && all in o) o - all + active().filter { it.id != h }.map { Off(d, it.id) }          // the others still have their day off
        else o - one })
}

/** Is there nothing left to do for this goal today? */
fun Book.worked(g: Goal, day: LocalDate) = if (g.total == null) steps.any { it.goal == g.id && it.day == day } else need(g, day) == 0
/** Everything of the day is done: all habits that count today and all goals, and there was something to do. The planner is not asked. On a day off for all it is only said when really everything is done. */
fun Book.gold(day: LocalDate): Boolean {
    val h = groups(day).flatMap { it.habits }; val g = goalsNow(day); val free = Off(day, EVERY) in off
    return h.all { full(it, day) || !free && isOff(it, day) } && g.all { worked(it, day) } && (h.any { full(it, day) } || g.isNotEmpty() || goals.any { it.finished == day })
}
