package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalDateTime

/** Everything the planner page shows of one day and its 30 days. Points stay in halves; the page writes them out in Kurdish. */
fun plannerState(b: Book, day: LocalDate, now: LocalDateTime): String {
    val today = now.toLocalDate(); val first = b.plannerOf(day); val s = b.sheet(day); val end = first?.plusDays(LENGTH)
    val all = first?.let { f -> days(f, f.plusDays(LENGTH - 1)) }.orEmpty()
    return json(mapOf(
        "day" to day, "today" to today, "first" to first, "number" to first?.let { days(it, day).size }, "future" to (day > today), "sister" to b.settings.sister,
        "stars" to s.stars, "points" to Part.entries.associateWith { s.points[it] ?: 0 }, "most" to Part.entries.associateWith { it.most }, "lines" to Part.entries.associateWith { p -> s.lines[p].orEmpty().map { mapOf("text" to it.text, "done" to it.done) } },
        "wrong" to b.sheets.filter { it.key < day && first != null && it.key >= first }.toSortedMap(reverseOrder()).values.firstNotNullOfOrNull { x -> x.lines[Part.WRONG]?.firstOrNull { it.text.isNotEmpty() }?.text },       // one bad habit is chosen for the whole month
        "talk" to s.talk, "paper" to s.paper, "sum" to s.sum, "canPaper" to b.onlyHabits(day),
        "days" to all.map { d -> mapOf("day" to d, "sum" to b.sheet(d).sum, "future" to (d > today), "written" to !b.sheet(d).blank) },
        "total" to first?.let { b.total(it) }, "mark" to first?.let { b.mark(it) }, "empty" to all.count { it < today && b.sheet(it).sum == 0 }, "over" to (end != null && today >= end),
        "earlier" to b.planners.lastOrNull { first != null && it < first }, "later" to b.planners.firstOrNull { first != null && it > first }, "next" to end?.let { maxOf(it, today) },
    ))
}
