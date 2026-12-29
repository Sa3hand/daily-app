package app.daily.notebook.core

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

internal fun d(month: Int, day: Int, year: Int = 2027): LocalDate = LocalDate.of(year, month, day)
internal fun Book.on(day: LocalDate, vararg steps: List<String>, ids: () -> String = Ids("i${day.dayOfYear}-")) = doing(*steps, now = day.atTime(9, 41), ids = ids)
internal fun refusedOn(b: Book, day: LocalDate, vararg s: String): String { try { b.on(day, s.toList()) } catch (e: Refused) { return e.message!! }; fail("not refused"); return "" }
internal fun Book.id(name: String) = habits.first { it.name == name }.id

/** January with Mosque (five prayers), Quran and Read; Exam weeks from the 13th with Mosque and Sleep early. */
internal fun january(): Book {
    val ids = Ids()
    var b = Book().on(d(1, 1), listOf("addHabit", "Mosque", "1", "-", "0"), listOf("addHabit", "Quran", "0", "-", "0"), listOf("addHabit", "Read", "0", "-", "0"), listOf("addHabit", "Sleep early", "0", "-", "0"), ids = ids)
    val (m, q, r, s) = b.habits.map { it.id }
    b = b.on(d(1, 1), listOf("addTracker", "January", "2027-01-01", "31", "$m,$q,$r"), listOf("addTracker", "Exam weeks", "2027-01-13", "14", "$m,$s"), ids = ids)
    return b
}

class TrackerTest {
    @Test fun `a file of 0-1 opens with nothing lost`() {
        val text = javaClass.getResource("/book-0.1.txt")!!.readText(); val f = readBook(text); assertTrue(f.complete); val b = f.book
        assertEquals(15, b.entries.size); assertEquals(listOf("Read", "Walk", "Water"), b.active().map { it.name }); assertEquals(147, b.ticks.size); assertTrue(b.other.isEmpty())
        assertTrue(b.habits.all { it.always && it.parts == 1 && it.link == null }); assertEquals(LocalDate.of(2026, 12, 20), b.habits[3].to)
        assertEquals(f, readBook(write(b))); assertEquals(listOf(Group(null, b.active())), b.groups(TODAY))
        assertEquals(12, b.streak(b.habits[0], TODAY)); assertEquals(Score(21, 25), b.monthOf(b.habits[0], java.time.YearMonth.of(2026, 12), TODAY))
    }

    @Test fun `a tracker has its own days`() {
        var b = january(); val t = b.trackers[0]; val q = b.habits[1]; val m = b.habits[0]
        assertEquals(d(1, 31), t.to); assertEquals(15, t.number(d(1, 15)))
        for (x in 1..15) if (x != 4 && x != 9) b = b.on(d(1, 15), listOf("tick", q.id, "2027-01-%02d".format(x), "1"))
        assertEquals(Score(13, 15), b.score(t, q, d(1, 15)))
        var n = 0; for (x in 1..15) for (p in 0..4) if (n < 66) { n++; b = b.on(d(1, 15), listOf("tick", m.id, "2027-01-%02d".format(x), "1", "$p")) }
        assertEquals(Score(66, 75), b.score(t, m, d(1, 15)))
        val later = b.on(d(2, 1), listOf("tick", q.id, "2027-02-01", "1")); assertEquals(Score(13, 31), later.score(t, q, d(2, 1))); assertEquals(Score(0, 0), january().score(b.trackers[1], m, d(1, 5)))
    }

    @Test fun `a habit in two trackers is there once, and one tick counts in both`() {
        val b = january(); val (one, two) = b.trackers; val m = b.habits[0]
        assertEquals(listOf(one to listOf("Mosque", "Quran", "Read"), two to listOf("Sleep early")), b.groups(d(1, 15)).map { it.tracker to it.habits.map { h -> h.name } })
        assertEquals(listOf(two), b.alsoIn(m, d(1, 15))); assertEquals(emptyList<Tracker>(), b.alsoIn(m, d(1, 12)))
        val c = b.on(d(1, 15), listOf("tick", m.id, "2027-01-15", "1", "2")); assertEquals(1, c.ticks.size); assertTrue(c.done(m.id, d(1, 15), 2)); assertFalse(c.done(m.id, d(1, 15)))
        assertEquals(1, c.count(m, d(1, 15))); assertFalse(c.full(m, d(1, 15))); assertEquals(Score(1, 75), c.score(one, m, d(1, 15))); assertEquals(Score(1, 15), c.score(two, m, d(1, 15)))
    }

    @Test fun `only running trackers are there today`() {
        val b = january(); assertEquals(listOf("January"), b.groups(d(1, 12)).map { it.tracker!!.name }); assertEquals(emptyList<Group>(), b.groups(d(2, 1)))
        assertEquals("the day before it starts", emptyList<Group>(), b.groups(d(12, 31, 2026)))
        val c = b.on(d(2, 1), listOf("addHabit", "Walk")); assertEquals(listOf(Group(null, listOf(c.habits.last()))), c.groups(d(2, 1)))
        assertEquals("an every day habit in a tracker is not there twice", 1, c.on(d(2, 1), listOf("addTracker", "February", "2027-02-01", "28", c.habits.last().id)).groups(d(2, 1)).size)
    }

    @Test fun `what a tracker needs`() {
        val b = january(); val q = b.id("Quran")
        assertEquals("Choose at least one habit.", refusedOn(b, d(1, 2), "addTracker", "New", "2027-01-02", "5", "")); assertEquals("Choose at least one habit.", refusedOn(b, d(1, 2), "addTracker", "New", "2027-01-02", "5", "nobody"))
        for (n in listOf("0", "367", "x", "")) assertEquals("Choose 1 to 366 days.", refusedOn(b, d(1, 2), "addTracker", "New", "2027-01-02", n, q))
        assertTrue("name" in refusedOn(b, d(1, 2), "addTracker", " ", "2027-01-02", "5", q)); assertTrue("already" in refusedOn(b, d(1, 2), "addTracker", "january", "2027-01-02", "5", q))
        assertEquals("the name of one that is over is free", 3, b.on(d(2, 1), listOf("addTracker", "January", "2027-02-01", "5", q)).trackers.size)
        assertEquals("a first day in the past", 14, b.on(d(1, 20), listOf("addTracker", "Course", "2027-01-07", "٤٠", q)).trackers.last().number(d(1, 20)))
        assertEquals(40, b.on(d(1, 20), listOf("addTracker", "Course", "2027-01-07", "٤٠", q)).trackers.last().days)
    }

    @Test fun `a tracker is changed and removed, the ticks stay`() {
        var b = january(); val t = b.trackers[0].id; val q = b.id("Quran"); b = b.on(d(1, 3), listOf("tick", q, "2027-01-03", "1"))
        val c = b.on(d(1, 3), listOf("changeTracker", t, "January", "2027-01-03", "10", q)); assertEquals(Tracker(t, "January", d(1, 3), 10, listOf(q)), c.trackers[0])
        val e = b.on(d(1, 3), listOf("removeTracker", t)); assertEquals(1, e.trackers.size); assertEquals(b.ticks, e.ticks); assertEquals(b.habits, e.habits)
    }

    @Test fun `what comes after a tracker`() {
        val b = january(); assertEquals(Next("February", d(2, 1), 28), b.next(b.trackers[0], d(2, 1))); assertEquals("opened late, still the whole month", Next("March", d(3, 1), 31), b.next(b.trackers[0], d(3, 9)))
        assertEquals(Next("Exam weeks", d(1, 27), 14), b.next(b.trackers[1], d(1, 20))); assertEquals(Next("Exam weeks", d(2, 3), 14), b.next(b.trackers[1], d(2, 3)))
        assertEquals(Next("January 2028", d(1, 1, 2028), 31), Book().next(Tracker("t", "December 2027", d(12, 1), 31, listOf("x")), d(1, 1, 2028)))
        assertEquals("a month with another name keeps it", Next("Winter", d(2, 1), 28), b.next(b.trackers[0].copy(name = "Winter"), d(2, 1)))
    }

    @Test fun `the kind of a habit can change, and done days stay done`() {
        var b = readBook(javaClass.getResource("/book-0.1.txt")!!.readText()).book; val h = b.habits[0]; val before = b.streak(h, TODAY)
        b = b.doing(listOf("setHabit", h.id, "1", "-", "1")); assertEquals(before, b.streak(b.habits[0], TODAY)); assertEquals(5, b.count(b.habits[0], TODAY))
        b = b.doing(listOf("tick", h.id, "2026-12-25", "0", "0"), listOf("setHabit", h.id, "0", "-", "0")); assertEquals(before, b.streak(b.habits[0], TODAY)); assertFalse(b.habits[0].always); assertEquals(b.ticks.size, b.ticks.map { it.copy(part = 0) }.toSet().size)
        assertEquals("a part that is not there", b, b.doing(listOf("tick", h.id, "2026-12-25", "0", "3")))
    }

    @Test fun `the days of a habit in the month`() {
        var b = january(); val s = b.habits[3]; val jan = java.time.YearMonth.of(2027, 1); assertNull("its tracker has not started", b.monthOf(s, jan, d(1, 12)))
        b = b.on(d(1, 15), listOf("tick", s.id, "2027-01-13", "1")); assertEquals(Score(1, 3), b.monthOf(s, jan, d(1, 15))); assertEquals(Score(1, 14), b.monthOf(s, jan, d(1, 31))); assertEquals(Score(0, 75), b.monthOf(b.habits[0], jan, d(1, 15)))
        assertNull(b.monthOf(s, jan.plusMonths(1), d(2, 5)))
    }
}

class GoalTest {
    @Test fun `the days of a finished goal end when it was finished`() {
        val d = LocalDate.of(2027, 1, 10); val open = Book(goals = listOf(Goal("g", "Book", d, 20, 100, "pages", null)), steps = listOf(Step("g", d, 50), Step("g", d.plusDays(2), 50)))
        fun days(b: Book) = Regex(""""day":"([^"]*)","text"""").findAll(state(b, java.time.YearMonth.of(2027, 1), d.plusDays(9).atTime(12, 0))).map { it.groupValues[1].takeLast(2).toInt() }.toList()
        assertEquals((10..19).toList(), days(open)); assertEquals(listOf(10, 11, 12), days(open.copy(goals = open.goals.map { it.copy(finished = d.plusDays(2)) })))
        assertEquals(listOf(10, 11, 12), days(open.copy(goals = open.goals.map { it.copy(finished = d.plusDays(1)) })))          // a day written later is still in the list
    }

    private val book = Book().on(d(1, 7), listOf("addGoal", "Book", "2027-01-07", "20", "300", "pages"), listOf("addGoal", "Course", "2027-01-12", "40", "-", ""), ids = Ids())
    private val g = book.goals[0].id; private val c = book.goals[1].id
    private fun Book.goal(id: String = g) = goals.first { it.id == id }

    @Test fun `pages for today`() {
        val day = d(1, 15); val b = book.on(day, listOf("step", g, "2027-01-08", "80"), listOf("step", g, "2027-01-14", "40"))
        assertEquals(120, b.read(b.goal())); assertEquals(9, b.goal().number(day)); assertEquals(15, b.need(b.goal(), day))
        assertEquals(0, b.on(day, listOf("step", g, "2027-01-15", "15")).let { it.need(it.goal(), day) }); assertEquals(10, b.on(day, listOf("step", g, "2027-01-15", "5")).let { it.need(it.goal(), day) })
        assertEquals("written twice is changed, not added", 125, b.on(day, listOf("step", g, "2027-01-15", "9"), listOf("step", g, "2027-01-15", "5")).let { it.read(it.goal()) })
        assertEquals(120, b.on(day, listOf("step", g, "2027-01-15", "9"), listOf("step", g, "2027-01-15", "0")).let { it.read(it.goal()) })
        assertEquals("not in the future", b, b.on(day, listOf("step", g, "2027-01-16", "5")))
    }
    @Test fun `over the time`() {
        val b = book.on(d(1, 20), listOf("step", g, "2027-01-20", "260")); assertEquals(0, b.over(b.goal(), d(1, 26))); assertEquals(40, b.need(b.goal(), d(1, 26)))
        assertEquals(1, b.over(b.goal(), d(1, 27))); assertEquals(40, b.need(b.goal(), d(1, 27)))
        val more = b.on(d(1, 27), listOf("changeGoal", g, "Book", "2027-01-07", "24", "300", "pages")); assertEquals(0, more.over(more.goal(), d(1, 27))); assertEquals(10, more.need(more.goal(), d(1, 27)))
    }
    @Test fun `finished by itself or by hand`() {
        val b = book.on(d(1, 20), listOf("step", g, "2027-01-20", "300")); assertEquals(d(1, 20), b.goal().finished); assertEquals(0, b.need(b.goal(), d(1, 21)))
        assertNull(b.on(d(1, 20), listOf("step", g, "2027-01-20", "299")).goal().finished)
        val e = book.on(d(1, 20), listOf("step", c, "2027-01-20", "1"), listOf("finishGoal", c, "1")); assertEquals(d(1, 20), e.goal(c).finished); assertNull(e.on(d(1, 21), listOf("finishGoal", c, "0")).goal(c).finished)
        assertEquals("fewer pages than thought", d(1, 20), book.on(d(1, 20), listOf("step", g, "2027-01-20", "280"), listOf("changeGoal", g, "Book", "2027-01-07", "20", "280", "pages")).goal().finished)
    }
    @Test fun `what a goal needs`() {
        assertTrue("name" in refusedOn(book, d(1, 8), "addGoal", "", "2027-01-08", "20", "300", "pages")); assertTrue("already" in refusedOn(book, d(1, 8), "addGoal", "book", "2027-01-08", "20", "300", "pages"))
        assertEquals("Choose 1 to 366 days.", refusedOn(book, d(1, 8), "addGoal", "X", "2027-01-08", "0", "300", "pages")); assertTrue("How many" in refusedOn(book, d(1, 8), "addGoal", "X", "2027-01-08", "20", "0", "pages")); assertTrue("How many" in refusedOn(book, d(1, 8), "addGoal", "X", "2027-01-08", "20", "", "pages"))
        val b = book.on(d(1, 9), listOf("step", g, "2027-01-09", "7"), listOf("removeGoal", g)); assertEquals(1, b.goals.size); assertTrue(b.steps.isEmpty())
    }
}

class TrackerKeepingTest {
    private val b = january().on(d(1, 15), listOf("addGoal", "کتێب", "2027-01-07", "20", "300", "لاپەڕە"), listOf("addGoal", "Course", "2027-01-12", "40", "-", ""), ids = Ids("g")).let { b -> b.on(d(1, 15), listOf("tick", b.habits[0].id, "2027-01-15", "1", "2"), listOf("tick", b.habits[0].id, "2027-01-14", "1", "0"), listOf("tick", b.habits[1].id, "2027-01-15", "1"),
        listOf("step", b.goals[0].id, "2027-01-15", "12"), listOf("step", b.goals[1].id, "2027-01-15", "1"), listOf("finishGoal", b.goals[1].id, "1")) }

    @Test fun `written and read again it is the same`() { val f = readBook(write(b)); assertTrue(f.complete); assertEquals(b, f.book) }
    @Test fun `a damaged line is kept but not counted`() {
        val f = readBook(write(b).replace("\t2027-01-13\t14\t", "\t2027-01-13\t999\t")); assertEquals(1, f.book.trackers.size); assertEquals(1, f.book.other.size)
    }
    @Test fun `everything comes back once, also after making things again`() {
        assertEquals(b, Book().merge(b).first); assertEquals(b, b.merge(b).first)
        val fresh = Book().on(d(1, 15), listOf("addHabit", "mosque", "1", "-", "0"), listOf("addHabit", "Gym"), ids = Ids("f")).let { f -> f.on(d(1, 15), listOf("addTracker", "Exam weeks", "2027-01-13", "14", f.habits[0].id), listOf("addGoal", "کتێب", "2027-01-07", "20", "300", "لاپەڕە"), ids = Ids("k")).let { it.on(d(1, 15), listOf("step", it.goals[0].id, "2027-01-15", "20")) } }
        val all = fresh.merge(b).first; val m = fresh.habits[0].id
        assertEquals(listOf("mosque", "Gym", "Quran", "Read", "Sleep early"), all.habits.map { it.name }); assertEquals(listOf("Exam weeks", "January"), all.trackers.map { it.name }); assertEquals(m, all.trackers[1].habits[0])
        assertEquals(2, all.score(all.trackers[1], all.habits[0], d(1, 15)).done); assertEquals(2, all.goals.size); assertEquals(20, all.read(all.goals[0])); assertEquals(2, all.steps.size); assertEquals(all, all.merge(b).first)
        assertTrue(all.trackers.all { t -> t.habits.all { id -> all.habits.any { it.id == id } } })
    }
    @Test fun `the pages get all of it`() { val s = state(b, java.time.YearMonth.of(2027, 1), d(1, 15).atTime(9, 41)); for (x in listOf("\"January\"", "Exam weeks", "کتێب", "\"need\":")) assertTrue(x, x in s) }
}
