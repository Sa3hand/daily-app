package app.daily.notebook.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS
import kotlin.math.abs

// The 30-day planner: 200 points a day. Points are counted in halves.

/** The parts below the prayers, and the most half points of each. */
enum class Part(val most: Int) { STUDY(60), LEARN(10), READ(10), FAMILY(40), PEOPLE(40), WRONG(40), OWN(40), THANKS(10) }
data class Written(val text: String, val done: Boolean = false) { val blank get() = text.isEmpty() && !done }

/** One day. `stars`: three for each of the five prayers, 0 empty, 1 half, 2 full. `paper`: the total of a day that was filled in on paper, in halves. */
data class Sheet(val stars: List<Int> = List(15) { 0 }, val points: Map<Part, Int> = emptyMap(), val lines: Map<Part, List<Written>> = emptyMap(), val talk: String = "", val paper: Int? = null) {
    val own: Int get() = stars.sum() * 5 + points.values.sum()
    val sum: Int get() = paper ?: own
    val blank get() = own == 0 && paper == null && lines.isEmpty() && talk.isEmpty()

    fun star(at: Int, value: Int): Sheet = copy(stars = stars.toMutableList().also { it[at] = value.coerceIn(0, 2) })
    fun points(p: Part, half: Int): Sheet = copy(points = if (half <= 0) points - p else points + (p to half.coerceAtMost(p.most)))
    fun lines(p: Part, all: List<Written>): Sheet = all.dropLastWhile { it.blank }.let { copy(lines = if (it.isEmpty()) lines - p else lines + (p to it)) }

    /** Is the habit done that is the same as this part? Only full stars and full points count. */
    fun has(l: Link, part: Int) = when (l) { Link.MOSQUE -> stars[part * 3] == 2; Link.FAJR -> stars[1] == 2; else -> points[part(l)] == part(l).most }
    fun put(l: Link, part: Int, on: Boolean) = when (l) { Link.MOSQUE -> star(part * 3, if (on) 2 else 0); Link.FAJR -> star(1, if (on) 2 else 0); else -> points(part(l), if (on) part(l).most else 0) }
    private fun part(l: Link) = when (l) { Link.LEARN -> Part.LEARN; Link.READ -> Part.READ; else -> Part.STUDY }
}

const val LENGTH = 30L
fun Book.plannerOf(day: LocalDate) = covered[day]
internal fun Book.sheet(day: LocalDate) = sheets[day] ?: Sheet()
internal fun Book.with(day: LocalDate, s: Sheet) = copy(sheets = if (s.blank) sheets - day else sheets + (day to s))

/** The marks of linked habits also as ticks. Then links and planners can change, and join() puts every mark where it belongs. */
internal fun Book.loose() = copy(ticks = ticks + habits.filter { it.link != null }.flatMap { h -> sheets.keys.filter { plannerOf(it) != null }.flatMap { d -> (0 until h.parts).filter { done(h.id, d, it) }.map { Tick(h.id, d, it) } } })
/** On the days of a planner the mark of a linked habit is only in the planner. A mark that is there is never lowered. */
internal fun Book.join(): Book {
    val linked = habits.mapNotNull { h -> h.link?.let { h.id to it } }.toMap()
    val (into, stay) = ticks.partition { it.habit in linked && plannerOf(it.day) != null }; if (into.isEmpty()) return this
    val s = sheets.toMutableMap(); for (t in into) s[t.day] = (s[t.day] ?: Sheet()).put(linked.getValue(t.habit), t.part, true)
    return copy(ticks = stay.toSet(), sheets = s)
}

/** Nothing on this day but the marks of habits: then a total from paper can stand for it. */
internal fun Book.onlyHabits(day: LocalDate) = active().filter { it.link != null }.fold(sheet(day)) { s, h -> (0 until h.parts).fold(s) { x, p -> x.put(h.link!!, p, false) } }.own == 0

fun Book.total(first: LocalDate) = (0 until LENGTH).sumOf { sheets[first.plusDays(it)]?.sum ?: 0 }
/** The mark of the 30 days out of 100, in tenths: the points divided by 60. */
fun Book.mark(first: LocalDate) = (total(first) + 6) / 12

private const val LONG_LINE = 300; private const val LONG_TALK = 100_000
private fun cut(s: String, n: Int) = if (s.codePointCount(0, s.length) <= n) s else s.substring(0, s.offsetByCodePoints(0, n))
private fun one(text: String) = cut(text.replace(Regex("[\\s\\p{Cntrl}]+"), " ").trim(), LONG_LINE)
private fun many(text: String) = cut(text.replace("\r\n", "\n").replace('\r', '\n').replace(Regex("[\\p{Cntrl}&&[^\n]]+"), " ").trimEnd(), LONG_TALK)

private fun Book.free(from: LocalDate, but: LocalDate? = null) {
    val other = planners.firstOrNull { it != but && abs(DAYS.between(it, from)) < LENGTH } ?: return
    throw Refused(if (from >= other) "This day is already in a planner." else "Another planner starts on ${short(other)}, within these 30 days.")
}
private fun Book.open(day: LocalDate, today: LocalDate) { if (day > today) throw Refused("This day has not come yet."); if (plannerOf(day) == null) throw Refused("This day is not in a planner.") }

/** startPlanner FROM | movePlanner OLD NEW | star DAY PRAYER STAR 0/1/2 | points DAY PART HALVES | paper DAY HALVES (or -) | write DAY PART INDEX 1/0 TEXT | talk DAY TEXT. Null: not one of these. */
internal fun Book.plan(what: String, a: List<String>, today: LocalDate): Book? {
    if (what == "startPlanner") { val from = LocalDate.parse(a[0]); free(from); return copy(planners = (planners + from).sorted(), settings = settings.copy(planner = true)).join() }
    if (what == "movePlanner") { val old = LocalDate.parse(a[0]); val new = LocalDate.parse(a[1]); free(new, old); return loose().copy(planners = planners.map { if (it == old) new else it }.sorted()).join() }
    if (what !in listOf("star", "points", "paper", "write", "talk")) return null
    val day = LocalDate.parse(a[0]); val s = sheet(day)
    return with(day, when (what) {
        "star" -> { open(day, today); s.star(a[1].toInt().coerceIn(0, 4) * 3 + a[2].toInt().coerceIn(0, 2), a[3].toInt()).copy(paper = null) }
        "points" -> { open(day, today); s.points(Part.valueOf(a[1]), a[2].toInt()).copy(paper = null) }
        "paper" -> if (a[1] == "-") s.copy(paper = null) else {
            open(day, today); if (!onlyHabits(day)) throw Refused("This day already has points. Take them away first.")
            s.copy(paper = a[1].toInt().coerceIn(0, 400))
        }
        "write" -> { val p = Part.valueOf(a[1]); val i = a[2].toInt().coerceIn(0, 19); val l = s.lines[p].orEmpty(); s.lines(p, List(maxOf(l.size, i + 1)) { n -> if (n == i) Written(one(a[4]), a[3] == "1") else l.getOrElse(n) { Written("") } }) }
        else -> s.copy(talk = many(a[1]))
    })
}

/** Two sheets of the same day: the higher mark of each part, all lines, both texts. */
internal fun Sheet.merge(c: Sheet): Sheet {
    val all = (lines.keys + c.lines.keys).associateWith { p -> val mine = lines[p].orEmpty(); val theirs = c.lines[p].orEmpty().filter { !it.blank }
        (if (mine.all { it.blank }) emptyList() else mine.map { m -> if (m.text.isNotEmpty() && mine.none { it.done && key(it.text) == key(m.text) } && theirs.any { it.done && key(it.text) == key(m.text) }) m.copy(done = true) else m }) + theirs.filter { t -> mine.none { !it.blank && key(it.text) == key(t.text) } } }
    val s = Sheet(stars.zip(c.stars, ::maxOf), Part.entries.associateWith { maxOf(points[it] ?: 0, c.points[it] ?: 0) }.filterValues { it > 0 }, all.filterValues { it.isNotEmpty() }, if (c.talk in talk) talk else if (talk in c.talk) c.talk else "$talk\n\n${c.talk}")
    return s.copy(paper = listOfNotNull(paper, c.paper).maxOrNull()?.takeIf { paper != null || it > s.own })
}
