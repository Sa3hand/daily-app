package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** `at` only puts the entries of one day in order (milliseconds). */
data class Entry(val id: String, val day: LocalDate, val amount: Long, val word: String, val category: String, val at: Long)
/** The part of the planner that is the same thing as a habit. */
enum class Link { MOSQUE, FAJR, LEARN, READ, STUDY }
/** `to` is the day it was removed; what was ticked before stays in the finished months. `prayers`: five times a day. `always`: there every day, not only in trackers. */
data class Habit(val id: String, val name: String, val from: LocalDate, val to: LocalDate?, val prayers: Boolean = false, val link: Link? = null, val always: Boolean = true) { val parts get() = if (prayers) 5 else 1 }
/** `part`: which prayer, 0 to 4. */
data class Tick(val habit: String, val day: LocalDate, val part: Int = 0)
data class Settings(val remind: Boolean = true, val remindAt: LocalTime = LocalTime.of(21, 0), val tellMonth: Boolean = true, val told: YearMonth? = null, val copy: Boolean = true,
    /** The page of the planner: null when nobody was asked yet. */ val planner: Boolean? = null, val sister: Boolean = false, /** A tick is felt. */ val feel: Boolean = true)

/** Everything the person wrote. It never changes: every change makes a new book (Doing.kt). */
data class Book(
    val entries: List<Entry> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val ticks: Set<Tick> = emptySet(),
    val categories: List<Category> = CATEGORIES,
    val words: Map<String, String> = emptyMap(),        // word -> category, learned from corrections
    val settings: Settings = Settings(),
    val trackers: List<Tracker> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val steps: List<Step> = emptyList(),
    val planners: List<LocalDate> = emptyList(),        // the first days
    val sheets: Map<LocalDate, Sheet> = emptyMap(),
    val off: Set<Off> = emptySet(),
    val other: List<String> = emptyList(),              // lines this version does not know, kept as they are
) {
    // looked up many thousand times for one page, so each book remembers it
    private val links by lazy { habits.filter { it.link != null }.associate { it.id to it.link!! } }
    internal val covered by lazy { planners.reversed().flatMap { p -> (0 until LENGTH).map { p.plusDays(it) to p } }.toMap() }       // every day of a planner -> its first day
    internal val starts by lazy { habits.associate { h -> h.id to minOf(h.from, marked(h).minOrNull() ?: h.from) } }
    fun active() = habits.filter { it.to == null }
    /** The one place that knows where a mark is: in the planner for a habit that is linked to it, otherwise in the ticks. */
    fun done(habit: String, day: LocalDate, part: Int = 0): Boolean { val link = links[habit]; return if (link != null && plannerOf(day) != null) sheets[day]?.has(link, part) == true else Tick(habit, day, part) in ticks }
    fun count(h: Habit, day: LocalDate) = (0 until h.parts).count { done(h.id, day, it) }
    fun full(h: Habit, day: LocalDate) = count(h, day) == h.parts
    fun category(id: String) = categories.firstOrNull { it.id == id } ?: categories.first { it.id == OTHER }
    val unused get() = entries.isEmpty() && habits.isEmpty() && trackers.isEmpty() && goals.isEmpty() && planners.isEmpty() && sheets.isEmpty() && off.isEmpty() && categories == CATEGORIES
}
