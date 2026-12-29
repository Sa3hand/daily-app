package app.daily.notebook.core

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit.DAYS
import java.util.Locale

/** Some habits for some days: "January", 31 days. A habit can be in several; its tick counts in all of them. `closed`: the person has seen that it is over. `since`: the first day of a habit that was put in later. */
data class Tracker(val id: String, val name: String, val from: LocalDate, val days: Int, val habits: List<String>, val closed: Boolean = false, val since: Map<String, LocalDate> = emptyMap()) {
    val to: LocalDate get() = from.plusDays(days - 1L)
    operator fun contains(day: LocalDate) = day in from..to
    fun number(day: LocalDate) = DAYS.between(from, day).toInt() + 1
    fun start(habit: String) = maxOf(from, since[habit] ?: from)
}

/** Something to finish. Without `total` it is only "worked on it today". */
data class Goal(val id: String, val name: String, val from: LocalDate, val days: Int, val total: Int?, val unit: String, val finished: LocalDate?) {
    val to: LocalDate get() = from.plusDays(days - 1L)
    fun number(day: LocalDate) = DAYS.between(from, day).toInt() + 1
}
/** What was done for a goal on one day. */
data class Step(val goal: String, val day: LocalDate, val amount: Int)

/** What stands together today. Without a tracker: the habits of every day. */
data class Group(val tracker: Tracker?, val habits: List<Habit>)
data class Next(val name: String, val from: LocalDate, val days: Int)

fun Book.running(day: LocalDate) = trackers.filter { day in it }.sortedBy { it.from }
fun Book.habitsOf(t: Tracker) = t.habits.mapNotNull { id -> habits.firstOrNull { it.id == id } }

/** Only one habit, and called like it: the pages show it as the habit. */
fun Book.solo(t: Tracker) = habitsOf(t).singleOrNull()?.let { key(it.name) == key(t.name) } == true

/** A habit that runs alone and its tracker are one thing for the person: a habit removed before the end takes its tracker along. What was ticked stays. */
fun Book.whole(): Book {
    val gone = trackers.filter { t -> solo(t) && habitsOf(t).single().to?.let { it <= t.to } == true }
    return if (gone.isEmpty()) this else copy(trackers = trackers - gone.toSet())
}

/** Every habit of the day once: under the tracker that started first. */
fun Book.groups(day: LocalDate): List<Group> {
    val seen = HashSet<String>()
    return (running(day).map { t -> Group(t, habitsOf(t).filter { it.to == null && seen.add(it.id) }) } + Group(null, active().filter { it.always && seen.add(it.id) })).filter { it.habits.isNotEmpty() }
}
/** The other running trackers of a habit, beside the one it stands under. */
fun Book.alsoIn(h: Habit, day: LocalDate) = running(day).filter { h.id in it.habits }.drop(1)

/** Only the days of the tracker, and not those to come. */
fun Book.score(t: Tracker, h: Habit, today: LocalDate): Score { val d = days(t.from, minOf(t.to, today)); val start = t.start(h.id); return Score(d.sumOf { count(h, it) }, d.sumOf { due(h, it, it < start) }) }

/** What fits after a tracker: the next month after a whole month, otherwise as many days again. */
fun Book.next(t: Tracker, today: LocalDate): Next {
    val after = maxOf(t.to.plusDays(1), today); val m = YearMonth.from(t.from)
    if (t.from.dayOfMonth != 1 || t.days != m.lengthOfMonth()) return Next(t.name, after, t.days)
    fun YearMonth.en() = month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
    val n = YearMonth.from(after)
    return Next(when (key(t.name)) { key(m.en()) -> n.en(); key("${m.en()} ${m.year}") -> "${n.en()} ${n.year}"; else -> t.name }, n.atDay(1), n.lengthOfMonth())
}

fun Book.read(g: Goal) = steps.filter { it.goal == g.id }.sumOf { it.amount }
/** Days over the time, 0 while there is time. */
fun Book.over(g: Goal, today: LocalDate) = maxOf(0, DAYS.between(g.to, today).toInt())
/** How much is still to do today to finish in time: what was left this morning, divided by the days left. */
fun Book.need(g: Goal, today: LocalDate): Int {
    val done = steps.filter { it.goal == g.id && it.day == today }.sumOf { it.amount }; val left = (g.total ?: return 0) - read(g) + done; val days = maxOf(1, DAYS.between(maxOf(today, g.from), g.to).toInt() + 1)
    return maxOf(0, (left + days - 1) / days - done)
}
