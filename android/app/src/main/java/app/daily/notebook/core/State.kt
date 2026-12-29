package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
private val SHORT = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH)
fun short(d: LocalDate): String = d.format(SHORT)
fun day(d: LocalDate, today: LocalDate) = when (d) { today -> "Today"; today.minusDays(1) -> "Yesterday"; else -> d.format(DAY) }

/** Everything the pages show, already counted and written out. The pages only draw it. */
fun state(b: Book, month: YearMonth, now: LocalDateTime): String {
    val today = now.toLocalDate(); val current = YearMonth.from(today); val total = b.spent(month)
    fun entry(e: Entry) = mapOf("id" to e.id, "word" to e.word, "title" to e.word.ifEmpty { b.category(e.category).name }, "category" to b.category(e.category).id, "categoryName" to b.category(e.category).name,
        "amount" to e.amount, "money" to money(e.amount), "day" to e.day, "at" to e.at)
    fun marks(h: Habit, d: LocalDate) = (0 until h.parts).map { b.done(h.id, d, it) }
    fun square(h: Habit, d: LocalDate, n: Int) = mapOf("day" to d, "text" to day(d, today), "is" to if (n < 0) n else b.bits(h, d))
    val inMonth = b.entries.filter { YearMonth.from(it.day) == month }.sortedWith(compareByDescending<Entry> { it.day }.thenByDescending { it.at })
    val first = listOfNotNull(b.entries.minOfOrNull { it.day }, b.active().minOfOrNull { b.start(it) }).minOrNull()?.let { YearMonth.from(it) } ?: current
    val categories = b.byCategory(month)
    return json(mapOf(
        "today" to today, "todayText" to today.format(DAY), "yesterday" to today.minusDays(1),
        "spentToday" to money(b.spent(today)), "spentMonth" to money(b.spent(current)),
        "entries" to b.entries.filter { it.day == today }.sortedByDescending { it.at }.map(::entry),
        "habits" to b.active().map { h -> val last = b.last30(h, today); mapOf("id" to h.id, "name" to h.name, "parts" to h.parts, "link" to h.link?.name, "always" to h.always, "done" to b.full(h, today), "count" to b.count(h, today), "marks" to marks(h, today),
            "days" to last.mapIndexed { i, d -> square(h, today.minusDays(29L - i), d) }, "full" to last.count { it == h.parts }, "of" to last.withIndex().count { (i, n) -> n == h.parts || n >= 0 && !b.isOff(h, today.minusDays(29L - i)) }, "off" to b.isOff(h, today), "streak" to b.streak(h, today)) },
        "gold" to b.gold(today), "off" to b.offUntil(today),
        "groups" to b.groups(today).map { g -> mapOf("tracker" to g.tracker?.id, "solo" to (g.tracker != null && b.solo(g.tracker)), "name" to g.tracker?.name, "number" to g.tracker?.number(today), "days" to g.tracker?.days, "habits" to g.habits.map { h -> mapOf("id" to h.id, "also" to b.alsoIn(h, today).joinToString(", ") { it.name }) }) },
        "trackers" to b.trackers.sortedBy { it.from }.map { t -> val shown = b.habitsOf(t).filter { it.to == null || today > t.to }; mapOf("id" to t.id, "name" to t.name, "from" to t.from, "fromText" to t.from.format(SHORT), "to" to t.to, "toText" to t.to.format(SHORT), "days" to t.days, "number" to t.number(today), "is" to if (today < t.from) "later" else if (today > t.to) "over" else "now", "closed" to t.closed, "solo" to (shown.isNotEmpty() && b.solo(t)), "last" to (t.to == today && b.habitsOf(t).filter { it.to == null }.let { l -> l.isNotEmpty() && l.all { b.full(it, today) } }),
            "habits" to shown.map { h -> val s = b.score(t, h, today); mapOf("id" to h.id, "name" to h.name, "parts" to h.parts, "here" to (h.to == null), "done" to s.done, "of" to s.of, "marks" to days(t.from, t.to).map { b.mark(h, it, today, it >= t.start(h.id)) }) },
            "next" to b.next(t, today).let { mapOf("name" to it.name, "from" to it.from, "days" to it.days) }) },
        "goals" to b.goals.map { g -> val steps = b.steps.filter { it.goal == g.id }; val on = steps.associate { it.day to it.amount }; mapOf("id" to g.id, "name" to g.name, "from" to g.from, "to" to g.to, "toText" to g.to.format(SHORT), "days" to g.days, "number" to g.number(today), "total" to g.total, "unit" to g.unit, "read" to b.read(g), "need" to b.need(g, today), "over" to b.over(g, today),
            "today" to (on[today] ?: 0), "worked" to steps.size, "finished" to g.finished, "finishedText" to g.finished?.let { day(it, today) }, "is" to if (g.finished != null) "done" else if (today < g.from) "later" else "now",
            "steps" to days(minOf(g.from, on.keys.minOrNull() ?: g.from), if (g.finished == null) today else maxOf(g.finished, on.keys.maxOrNull() ?: g.finished)).takeLast(366).map { d -> mapOf("day" to d, "text" to day(d, today), "amount" to (on[d] ?: 0)) }) },
        "planner" to mapOf("on" to b.settings.planner, "sister" to b.settings.sister, "any" to b.planners.isNotEmpty(), "all" to b.planners, "first" to b.plannerOf(today), "number" to b.plannerOf(today)?.let { days(it, today).size }, "sum" to b.sheet(today).sum, "yesterday" to b.plannerOf(today.minusDays(1))?.let { b.sheet(today.minusDays(1)).sum },
            "last" to b.planners.lastOrNull { it <= today }?.let { minOf(it.plusDays(LENGTH - 1), today) }, "links" to Link.entries.filter { l -> b.active().none { it.link == l } && !(l == Link.MOSQUE && b.settings.sister) }),
        "month" to mapOf("key" to month, "title" to month.title(today), "total" to money(total), "current" to (month == current), "older" to (month > first).let { if (it) month.minusMonths(1) else null }, "newer" to if (month < current) month.plusMonths(1) else null,
            "categories" to categories.map { (c, n) -> mapOf("id" to c.id, "name" to c.name, "money" to money(n), "part" to (100.0 * n / categories.first().second), "entries" to inMonth.filter { b.category(it.category) == c }.map { entry(it) + ("dayText" to day(it.day, today)) }) },
            "habits" to b.habits.mapNotNull { h -> b.monthOf(h, month, today)?.let { mapOf("name" to h.name, "done" to it.done, "of" to it.of) } },
            "days" to inMonth.groupBy { it.day }.map { (d, e) -> mapOf("text" to day(d, today), "money" to money(e.sumOf { it.amount }), "entries" to e.map(::entry)) }),
        "categories" to b.categories.map { c -> mapOf("id" to c.id, "name" to c.name, "used" to (c.id == OTHER || b.entries.any { it.category == c.id })) },
        "settings" to with(b.settings) { mapOf("remind" to remind, "remindAt" to remindAt.toString(), "tellMonth" to tellMonth, "copy" to copy, "feel" to feel) },
    ))
}
