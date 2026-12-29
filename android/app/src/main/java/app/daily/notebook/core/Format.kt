package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** What was found in a file. `complete` is false when its end is missing. */
data class Found(val book: Book, val complete: Boolean)
class NotABook(message: String) : Exception(message)

private const val VERSION = 1
private fun flag(b: Boolean) = if (b) "1" else "0"
private fun date(s: String) = if (s == "-") null else LocalDate.parse(s)

/** The book as text, one line for each thing, parts with tabs between them. The file in the app and the copy in Documents are the same. */
fun write(b: Book): String {
    val lines = buildList {
        for (c in b.categories) add("category\t${c.id}\t${c.name}")
        for (e in b.entries) add("entry\t${e.id}\t${e.day}\t${e.amount}\t${e.category}\t${e.at}\t${e.word}")
        for (h in b.habits) add("habit\t${h.id}\t${h.from}\t${h.to ?: "-"}\t${h.name}\t${flag(h.prayers)}\t${h.link ?: "-"}\t${flag(h.always)}")
        for ((of, ticks) in b.ticks.groupBy { Triple(it.habit, YearMonth.from(it.day), it.part) }.toSortedMap(compareBy({ it.first }, { it.second }, { it.third }))) add("done\t${of.first}\t${of.second}\t${ticks.map { it.day.dayOfMonth }.sorted().joinToString(",")}\t${of.third}")
        for (t in b.trackers) add("tracker\t${t.id}\t${t.from}\t${t.days}\t${t.habits.joinToString(",")}\t${t.name}\t${flag(t.closed)}" + if (t.since.isEmpty()) "" else "\t" + t.since.map { (h, d) -> "$h:$d" }.joinToString(","))
        for (g in b.goals) add("goal\t${g.id}\t${g.from}\t${g.days}\t${g.total ?: "-"}\t${g.finished ?: "-"}\t${g.unit}\t${g.name}")
        for (s in b.steps) add("step\t${s.goal}\t${s.day}\t${s.amount}")
        for ((of, days) in b.off.groupBy { it.habit to YearMonth.from(it.day) }.toSortedMap(compareBy({ it.first }, { it.second }))) add("off\t${of.first}\t${of.second}\t${days.map { it.day.dayOfMonth }.sorted().joinToString(",")}")
        for (p in b.planners) add("planner\t$p")
        for ((d, s) in b.sheets.toSortedMap()) {
            if (s.own > 0 || s.paper != null) add("sheet\t$d\t${s.stars.joinToString("")}\t${Part.entries.joinToString(",") { "${s.points[it] ?: 0}" }}\t${s.paper ?: "-"}")
            for ((p, l) in s.lines) l.forEachIndexed { i, w -> if (!w.blank) add("written\t$d\t$p\t$i\t${flag(w.done)}\t${w.text}") }
            if (s.talk.isNotEmpty()) add("talk\t$d\t${s.talk.replace("\\", "\\\\").replace("\n", "\\n")}")
        }
        for ((w, c) in b.words) add("word\t$c\t$w")
        with(b.settings) { add("set\tremind\t${flag(remind)}"); add("set\tremindAt\t$remindAt"); add("set\ttellMonth\t${flag(tellMonth)}"); add("set\ttold\t${told ?: "-"}"); add("set\tcopy\t${flag(copy)}"); add("set\tplanner\t${planner?.let(::flag) ?: "-"}"); add("set\tsister\t${flag(sister)}"); add("set\tfeel\t${flag(feel)}") }
        addAll(b.other)
    }
    return "daily\t$VERSION\n# Your entries from the app Daily. To bring them back: Settings, Bring entries back from a copy.\n" + lines.joinToString("") { "$it\n" } + "end\t${lines.size}\n"
}

fun readBook(text: String): Found {
    val lines = text.removePrefix("\uFEFF").split('\n').map { it.removeSuffix("\r") }
    val head = lines.first().split('\t')
    if (head[0] != "daily" || head.size != 2) throw NotABook("This is not a copy of your entries.")
    val version = head[1].toIntOrNull() ?: throw NotABook("This is not a copy of your entries.")
    if (version > VERSION) throw NotABook("This copy was made by a newer version of Daily. Install that version first.")
    val categories = ArrayList<Category>(); val entries = LinkedHashMap<String, Entry>(); val habits = LinkedHashMap<String, Habit>(); val ticks = LinkedHashSet<Tick>(); val words = LinkedHashMap<String, String>(); val other = ArrayList<String>()
    val trackers = LinkedHashMap<String, Tracker>(); val goals = LinkedHashMap<String, Goal>(); val steps = LinkedHashMap<Pair<String, LocalDate>, Step>(); val off = LinkedHashSet<Off>()
    val planners = ArrayList<LocalDate>(); val sheets = LinkedHashMap<LocalDate, Sheet>(); fun sheet(day: String, f: (Sheet) -> Sheet) { val d = LocalDate.parse(day); sheets[d] = f(sheets[d] ?: Sheet()) }
    var s = Settings(); var end = -1; var count = 0
    // the last piece has no line end: when a file was cut off, it is only half a line
    for ((i, line) in lines.withIndex()) {
        if (i == 0 || line.isEmpty() || line.startsWith("#")) continue
        val whole = i < lines.size - 1; val p = line.split('\t')
        if (p[0] == "end" && whole) { end = p.getOrNull(1)?.toIntOrNull() ?: -1; break }
        if (!whole) break
        count++
        try {
            when (p[0]) {
                "category" -> categories += Category(p[1], p[2])
                "entry" -> entries[p[1]] = Entry(p[1], LocalDate.parse(p[2]), p[3].toLong().also { require(it in 1..LARGEST) }, p[6], p[4], p[5].toLong())
                "habit" -> habits[p[1]] = Habit(p[1], p[4], LocalDate.parse(p[2]), date(p[3]), p.getOrNull(5) == "1", Link.entries.firstOrNull { it.name == p.getOrNull(6) }, p.getOrNull(7) != "0")        // 0.1 wrote no more than the name
                "done" -> { val m = YearMonth.parse(p[2]); val part = p.getOrElse(4) { "0" }.toInt().also { require(it in 0..4) }; ticks += p[3].split(',').map { Tick(p[1], m.atDay(it.toInt()), part) } }
                "tracker" -> trackers[p[1]] = Tracker(p[1], p[5], LocalDate.parse(p[2]), p[3].toInt().also { require(it in 1..366) }, p[4].split(',').filter { it.isNotEmpty() }, p.getOrNull(6) == "1", p.getOrNull(7).orEmpty().split(',').filter { it.isNotEmpty() }.associate { it.substringBeforeLast(':') to LocalDate.parse(it.substringAfterLast(':')) })
                "off" -> { val m = YearMonth.parse(p[2]); off += p[3].split(',').map { Off(m.atDay(it.toInt()), p[1]) } }
                "goal" -> goals[p[1]] = Goal(p[1], p[7], LocalDate.parse(p[2]), p[3].toInt().also { require(it in 1..366) }, if (p[4] == "-") null else p[4].toInt().also { require(it > 0) }, p[6], date(p[5]))
                "step" -> Step(p[1], LocalDate.parse(p[2]), p[3].toInt().also { require(it > 0) }).let { steps[it.goal to it.day] = it }
                "planner" -> LocalDate.parse(p[1]).let { d -> require(planners.none { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(it, d)) < LENGTH }); planners += d }
                "sheet" -> { val stars = p[2].map { it.digitToInt() }.also { require(it.size == 15 && it.all { n -> n in 0..2 }) }; val points = p[3].split(',').map { it.toInt() }.also { require(it.size == Part.entries.size) }; val paper = if (p[4] == "-") null else p[4].toInt().also { require(it in 0..400) }
                    sheet(p[1]) { x -> Part.entries.zip(points).fold(x.copy(stars = stars, paper = paper)) { y, (part, n) -> y.points(part, n) } } }
                "written" -> { val part = Part.valueOf(p[2]); val n = p[3].toInt().also { require(it in 0..999) }; sheet(p[1]) { x -> val l = x.lines[part].orEmpty(); x.lines(part, List(maxOf(l.size, n + 1)) { if (it == n) Written(p[5], p[4] == "1") else l.getOrElse(it) { Written("") } }) } }
                "talk" -> sheet(p[1]) { it.copy(talk = p[2].replace(Regex("""\\(.)""")) { m -> if (m.groupValues[1] == "n") "\n" else m.groupValues[1] }) }
                "word" -> words[p[2]] = p[1]
                "set" -> s = when (p[1]) {
                    "remind" -> s.copy(remind = p[2] == "1"); "remindAt" -> s.copy(remindAt = LocalTime.parse(p[2])); "tellMonth" -> s.copy(tellMonth = p[2] == "1")
                    "told" -> s.copy(told = if (p[2] == "-") null else YearMonth.parse(p[2])); "copy" -> s.copy(copy = p[2] == "1"); "planner" -> s.copy(planner = if (p[2] == "-") null else p[2] == "1"); "sister" -> s.copy(sister = p[2] == "1"); "feel" -> s.copy(feel = p[2] == "1"); else -> { other += line; s }
                }
                else -> other += line
            }
        } catch (e: RuntimeException) { other += line }          // a damaged line stays in the file, but is not counted
    }
    val known = if (categories.isEmpty()) CATEGORIES else if (categories.any { it.id == OTHER }) categories else categories + CATEGORIES.last()
    return Found(Book(entries.values.toList(), habits.values.toList(), ticks, known, words, s, trackers.values.toList(), goals.values.toList(), steps.values.toList(), planners, sheets, off, other).whole(), end == count)          // 0.3 left trackers of removed habits behind
}
