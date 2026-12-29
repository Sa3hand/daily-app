package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Which parts are done on a day: 1, 2, 4, 8, 16 for the five prayers. 32: the day does not count. */
fun Book.bits(h: Habit, d: LocalDate) = (0 until h.parts).sumOf { if (done(h.id, d, it)) 1 shl it else 0 } + if (isOff(h, d)) 32 else 0
/** The same for a picture of days: -1 where nothing can be, before the habit was there and on days to come. */
fun Book.mark(h: Habit, d: LocalDate, today: LocalDate, there: Boolean = true): Int = bits(h, d).let { if (it == 0 && (!there || d > today) || it == 32 && !there && d <= today) -1 else it }

/** One habit in one year: twelve months of marks. */
fun yearState(b: Book, id: String, year: Int, now: LocalDateTime): String {
    val h = b.habits.firstOrNull { it.id == id } ?: return "null"; val today = now.toLocalDate(); val there = b.there(h)
    val all = days(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31)); val counted = all.filter { it <= today }.map { b.count(h, it) to b.due(h, it, !there(it)) }
    return json(mapOf("year" to year, "older" to (year - 1).takeIf { b.start(h).year < year }, "newer" to (year + 1).takeIf { year < today.year }, "done" to counted.sumOf { it.first }, "of" to counted.sumOf { it.second },
        "months" to all.groupBy { YearMonth.from(it) }.values.map { m -> m.map { b.mark(h, it, today, there(it)) } }))
}
