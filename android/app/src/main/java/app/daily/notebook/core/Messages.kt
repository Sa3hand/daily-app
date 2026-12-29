package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private const val QUIET = 7L        // days without any entry or tick, after which the reminder stops by itself
private val MONTH_AT: LocalTime = LocalTime.of(10, 0)
const val EMPTY = "Your planner is still empty today"
fun YearMonth.title(today: LocalDate) = month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + if (year == today.year || today < atEndOfMonth().plusMonths(2)) "" else " $year"

/** Title and text of the evening message, or null when nothing is open. */
fun reminder(b: Book, today: LocalDate): Pair<String, String>? {
    val last = (b.entries.map { it.day } + b.ticks.map { it.day } + b.steps.map { it.day } + b.sheets.keys + b.off.map { it.day } + b.active().map { it.from } + b.goals.map { it.from } + b.planners).filter { it <= today }.maxOrNull()
    if (last == null || last < today.minusDays(QUIET)) return null
    val habits = b.groups(today).flatMap { it.habits }.filter { !b.full(it, today) && !b.isOff(it, today) }.map { h -> b.count(h, today).let { if (it > 0) "${h.name} $it of ${h.parts}" else h.name } }
    val open = habits + b.goalsNow(today).filter { g -> b.steps.none { it.goal == g.id && it.day == today } }.map { it.name }
    val empty = b.plannerNow(today) && b.sheet(today).sum == 0; val spent = b.spent(today)          // only that it is empty: what is written in it is never in a message
    val writes = b.entries.any { it.day >= today.minusDays(QUIET) }          // who only keeps habits is not asked about spending
    val money = if (spent > 0) "Spent today: ${money(spent)}" else if (writes) "No spending written today" else null
    return if (open.isNotEmpty()) "Still open today: ${open.joinToString(", ")}" to if (empty) "$EMPTY. ${money ?: "Tap to open it."}" else money ?: "Tap to tick it."
    else if (empty) EMPTY to (money ?: "Tap to fill it in.") else if (spent == 0L && writes) money!! to "Did you buy something? Tap to write it." else null
}

fun nextReminder(now: LocalDateTime, at: LocalTime): LocalDateTime = now.toLocalDate().atTime(at).let { if (it > now) it else it.plusDays(1) }

/** What is said when a month is over, or null when nothing was written in it. */
fun monthNews(b: Book, month: YearMonth, today: LocalDate): Pair<String, String>? {
    val spent = b.spent(month); val best = b.habits.mapNotNull { h -> b.monthOf(h, month, today)?.let { h to it } }.filter { it.second.done > 0 }.maxByOrNull { it.second.done.toDouble() / it.second.of }
    if (spent == 0L && best == null) return null
    val parts = listOfNotNull(b.byCategory(month).firstOrNull()?.let { "Most went to ${it.first.name}." }, best?.let { (h, s) -> "Best habit: ${h.name}, ${s.done} of ${s.of}." })
    return (month.title(today) + " is ready" + if (spent > 0) ": ${money(spent)} dinar" else "") to parts.joinToString(" ")
}

/** At ten on the first day of a month. If the phone was off then, as soon as it can be. */
fun nextMonthNews(b: Book, now: LocalDateTime): LocalDateTime {
    val today = now.toLocalDate(); val before = YearMonth.from(today).minusMonths(1); val told = b.settings.told
    if ((told == null || told < before) && monthNews(b, before, today) != null) return today.atTime(MONTH_AT).let { if (it >= now) it else now.plusMinutes(1) }
    return YearMonth.from(today).plusMonths(1).atDay(1).atTime(MONTH_AT)
}
