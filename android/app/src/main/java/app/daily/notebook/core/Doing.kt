package app.daily.notebook.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Said to the person as it is. */
class Refused(message: String) : Exception(message)

private fun name(text: String, taken: List<String>, what: String): String {
    val n = word(text)
    if (n.isEmpty()) throw Refused("Write a name for the $what.")
    if (taken.any { key(it) == key(n) }) throw Refused("You already have a $what called $n.")
    return n
}

private const val MOST = 99_999
private fun number(text: String, within: IntRange) = plain(text).replace(",", "").toIntOrNull()?.takeIf { it in within }
private fun length(text: String) = number(text, 1..366) ?: throw Refused("Choose 1 to 366 days.")
private fun link(name: String?) = Link.entries.firstOrNull { it.name == name }

/** NAME FROM DAYS HABITS */
private fun Book.tracker(id: String, a: List<String>, today: LocalDate): Tracker {
    val n = name(a[0], trackers.filter { it.id != id && it.to >= today }.map { it.name }, "tracker")
    return Tracker(id, n, LocalDate.parse(a[1]), length(a[2]), a[3].split(',').filter { h -> active().any { it.id == h } }.distinct().ifEmpty { throw Refused("Choose at least one habit.") }).let { t ->
        val old = trackers.firstOrNull { it.id == id } ?: return t          // what is put in later counts from today
        t.copy(since = (old.since + (t.habits - old.habits.toSet()).associateWith { today }).filter { (h, d) -> h in t.habits && d > t.from && d <= t.to })
    }
}

/** NAME FROM DAYS TOTAL UNIT */
private fun Book.goal(id: String, a: List<String>, finished: LocalDate?): Goal {
    val n = name(a[0], goals.filter { it.id != id && it.finished == null }.map { it.name }, "goal")
    return Goal(id, n, LocalDate.parse(a[1]), length(a[2]), if (a[3] == "-") null else number(a[3], 1..MOST) ?: throw Refused("How many are there? Write a number."), word(a[4]), finished)
}

/** A goal with a number is finished on the day the number is reached, and open again when it is not. */
private fun Book.settle(id: String) = copy(goals = goals.map { g -> if (g.id != id || g.total == null) g else g.copy(finished = if (read(g) < g.total) null else g.finished ?: steps.filter { it.goal == id }.maxOf { it.day }) })

private fun Book.mark(h: Habit, t: Tick, on: Boolean) = if (h.link != null && plannerOf(t.day) != null) with(t.day, sheet(t.day).put(h.link, t.part, on)) else copy(ticks = if (on) ticks + t else ticks - t)

/** One tick when "once a day" becomes "the five prayers" or the other way: a day that was done stays done. */
internal fun Tick.fit(was: Boolean, now: Boolean) = if (was == now) listOf(this) else if (now) (0..4).map { copy(part = it) } else listOf(copy(part = 0))

private fun Book.kind(id: String, prayers: Boolean, link: Link?, always: Boolean): Book {
    val h = active().firstOrNull { it.id == id } ?: return this
    val l = link.takeIf { it != Link.MOSQUE || !settings.sister }; val five = l == Link.MOSQUE || l == null && prayers       // for a sister the first star is not the mosque
    if (l != null) active().firstOrNull { it.id != id && it.link == l }?.let { throw Refused("${it.name} is already the same as this part of the planner.") }
    val b = loose()
    return b.copy(habits = habits.map { if (it.id == id) h.copy(prayers = five, link = l, always = always) else it }, ticks = b.ticks.flatMapTo(LinkedHashSet()) { if (it.habit == id) it.fit(h.prayers, five) else listOf(it) }).join()
}

/** A new habit, or one that was removed: then its days come back. It stands last. */
private fun Book.habit(n: String, prayers: Boolean, link: Link?, always: Boolean, today: LocalDate, id: () -> String): Book {
    val old = habits.firstOrNull { it.to != null && key(it.name) == key(n) }; val h = old?.copy(name = n, to = null) ?: Habit(id(), n, today, null)
    return copy(habits = habits - (old ?: h) + h).kind(h.id, prayers, link, always)
}

/** Everything from the page New that is done every day: start FROM DAYS NAME MONTH, then NAME PRAYERS LINK of each habit. DAYS is - without an end. MONTH 1: a whole month, together with what already runs in it. */
private fun Book.start(a: List<String>, today: LocalDate, id: () -> String): Book {
    val all = a.drop(4).chunked(3).filter { word(it[0]).isNotEmpty() }.distinctBy { key(word(it[0])) }.ifEmpty { throw Refused("Write what you want to do.") }
    val always = a[1] == "-"; val month = a[3] == "1"; val from = LocalDate.parse(a[0]); val days = if (always) 1 else length(a[1]); var b = this
    val ids = all.map { (name, five, l) ->
        val h = b.active().firstOrNull { key(it.name) == key(word(name)) }
        if (h == null) { b = b.habit(word(name), five == "1", link(l), always, today, id); b.habits.last().id } else { if (always) b = b.copy(habits = b.habits.map { if (it.id == h.id) it.copy(always = true) else it }); h.id }
    }
    fun names(of: List<String>) = of.map { x -> b.habits.first { it.id == x }.name }
    fun said(of: List<String>) = names(of).joinToString(", ") + if (of.size == 1) " is" else " are"
    if (always) return if (b == this) throw Refused("${said(ids)} already there every day.") else b
    val t = Tracker(id(), "", from, days, ids); val taken = trackers.filter { it.to >= today }.map { it.name }
    val same = trackers.filter { month && it.from == from && it.days == days && !solo(it) }.let { l -> l.firstOrNull { key(it.name) == key(a[2]) } ?: l.firstOrNull() }
    if (same != null) {
        val new = (ids - same.habits.toSet()).ifEmpty { throw Refused("${said(ids)} already in ${same.name}.") }
        return b.copy(trackers = trackers.map { if (it.id == same.id) it.copy(habits = it.habits + new, since = if (from < today) it.since + new.associateWith { today } else it.since) else it })
    }
    if (!month) trackers.firstOrNull { it.habits == ids && solo(it) && from <= it.to && t.to >= it.from }?.let { throw Refused("You already have ${it.name}, until ${short(it.to)}.") }
    fun free(n: String) = generateSequence(1) { it + 1 }.map { if (it == 1) n else "$n $it" }.first { x -> taken.none { key(it) == key(x) } }
    val name = if (month) free(a[2]) else if (word(a[2]).isNotEmpty()) name(a[2], taken, "tracker") else if (ids.size == 1) names(ids)[0] else free("${short(from)}, $days ${if (days == 1) "day" else "days"}")
    return b.copy(trackers = trackers + t.copy(name = name, since = if (month && from < today) ids.associateWith { today } else emptyMap()))
}

private fun Book.learn(word: String, category: String) = if (word.isEmpty() || guess(word) == category) this else copy(words = words + (key(word) to category))

/**
 * Everything that can be done, by name, from the pages, the box and the entry window.
 * add TEXT [category] | change ID AMOUNT WORD CATEGORY DAY | delete ID | restore ID DAY AMOUNT WORD CATEGORY AT | tick HABIT DAY 1/0 [PART]
 * addHabit NAME [prayers 1/0] [link or -] [always 1/0] | setHabit ID PRAYERS LINK ALWAYS | renameHabit ID NAME | moveHabit ID PLACE | removeHabit ID
 * start and off: above, and Off.kt
 * addTracker NAME FROM DAYS HABITS | changeTracker ID NAME FROM DAYS HABITS | closeTracker ID | removeTracker ID (HABITS with commas)
 * addGoal NAME FROM DAYS TOTAL UNIT | changeGoal ID NAME FROM DAYS TOTAL UNIT | removeGoal ID (TOTAL can be -) | step GOAL DAY AMOUNT | finishGoal ID 1/0
 * and the planner: Planner.kt
 * addCategory NAME | renameCategory ID NAME | removeCategory ID | set WHAT VALUE
 */
fun Book.act(what: String, a: List<String>, now: LocalDateTime, id: () -> String): Book {
    val today = now.toLocalDate()
    return when (what) {
        "add" -> {
            val l = read(a[0]); val amount = l.amount ?: throw Refused("Write an amount, for example 5000 lunch.")
            val c = a.getOrNull(1)?.takeIf { x -> categories.any { it.id == x } } ?: guess(l.word)
            learn(l.word, c).copy(entries = entries + Entry(id(), today, amount, l.word, c, now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
        }
        "change" -> {
            val old = entries.firstOrNull { it.id == a[0] } ?: throw Refused("This entry is not there any more.")
            val day = LocalDate.parse(a[4])
            val new = old.copy(amount = read(a[1]).amount ?: throw Refused("Write an amount, for example 5000."), word = word(a[2]), category = category(a[3]).id, day = day)
            if (day > today) throw Refused("Choose today or an earlier day.")
            learn(new.word, new.category).copy(entries = entries.map { if (it.id == new.id) new else it })
        }
        "delete" -> copy(entries = entries.filter { it.id != a[0] })
        "restore" -> if (entries.any { it.id == a[0] }) this else copy(entries = entries + Entry(a[0], LocalDate.parse(a[1]), a[2].toLong(), a[3], category(a[4]).id, a[5].toLong()))
        "tick" -> {
            val t = Tick(a[0], LocalDate.parse(a[1]), a.getOrNull(3)?.toInt() ?: 0); val h = active().firstOrNull { it.id == t.habit }
            if (t.day > today || h == null || t.part !in 0 until h.parts) this else mark(h, t, a[2] == "1")
        }
        "addHabit" -> {
            habit(name(a[0], active().map { it.name }, "habit"), a.getOrNull(1) == "1", link(a.getOrNull(2)), a.getOrNull(3) != "0", today, id)
        }
        "start" -> start(a, today, id)
        "off" -> off(a, today)
        "setHabit" -> kind(a[0], a[1] == "1", link(a[2]), a[3] == "1")
        "renameHabit" -> { val n = name(a[1], active().filter { it.id != a[0] }.map { it.name }, "habit"); copy(habits = habits.map { if (it.id == a[0]) it.copy(name = n) else it }, trackers = trackers.map { if (a[0] in it.habits && solo(it)) it.copy(name = n) else it }) }
        "moveHabit" -> {
            val h = active().firstOrNull { it.id == a[0] } ?: return this; val rest = active() - h
            copy(habits = rest.toMutableList().apply { add(a[1].toInt().coerceIn(0, rest.size), h) } + habits.filter { it.to != null })
        }
        "removeHabit" -> loose().copy(habits = habits.map { if (it.id == a[0] && it.to == null) it.copy(to = today, link = null) else it }).join().whole()
        "addTracker" -> copy(trackers = trackers + tracker(id(), a, today))
        "changeTracker" -> copy(trackers = trackers.map { if (it.id == a[0]) tracker(it.id, a.drop(1), today) else it })
        "closeTracker" -> copy(trackers = trackers.map { if (it.id == a[0]) it.copy(closed = true) else it })
        "removeTracker" -> copy(trackers = trackers.filter { it.id != a[0] })
        "addGoal" -> copy(goals = goals + goal(id(), a, null))
        "changeGoal" -> copy(goals = goals.map { if (it.id == a[0]) goal(it.id, a.drop(1), it.finished) else it }).settle(a[0])
        "removeGoal" -> copy(goals = goals.filter { it.id != a[0] }, steps = steps.filter { it.goal != a[0] })
        "step" -> {
            val s = Step(a[0], LocalDate.parse(a[1]), number(a[2], 0..MOST) ?: throw Refused("Write a number, for example 15."))
            if (s.day > today || goals.none { it.id == s.goal }) this
            else copy(steps = steps.filter { it.goal != s.goal || it.day != s.day } + listOfNotNull(s.takeIf { it.amount > 0 })).settle(s.goal)
        }
        "finishGoal" -> copy(goals = goals.map { if (it.id == a[0]) it.copy(finished = if (a[1] == "1") it.finished ?: today else null) else it })
        "addCategory" -> copy(categories = categories + Category(id(), name(a[0], categories.map { it.name }, "category")))
        "renameCategory" -> { val n = name(a[1], categories.filter { it.id != a[0] }.map { it.name }, "category"); copy(categories = categories.map { if (it.id == a[0]) it.copy(name = n) else it }) }
        "removeCategory" -> {
            if (a[0] == OTHER) throw Refused("${category(OTHER).name} stays, for everything that fits nowhere else.")
            if (entries.any { it.category == a[0] }) throw Refused("${category(a[0]).name} still has entries. Move them to another category first.")
            copy(categories = categories.filter { it.id != a[0] }, words = words.filterValues { it != a[0] })
        }
        "set" -> if (a[0] == "sister" && a[1] == "1") loose().copy(settings = settings.copy(sister = true), habits = habits.map { if (it.link == Link.MOSQUE) it.copy(link = null) else it }).join() else copy(settings = when (a[0]) {
            "planner" -> settings.copy(planner = a[1] == "1"); "sister" -> settings.copy(sister = false)
            "remind" -> settings.copy(remind = a[1] == "1"); "remindAt" -> settings.copy(remindAt = LocalTime.parse(a[1]))
            "tellMonth" -> settings.copy(tellMonth = a[1] == "1"); "feel" -> settings.copy(feel = a[1] == "1"); "copy" -> settings.copy(copy = a[1] == "1"); else -> settings
        })
        else -> plan(what, a, today) ?: throw IllegalArgumentException(what)
    }
}
