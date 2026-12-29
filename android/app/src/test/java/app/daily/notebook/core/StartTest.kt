package app.daily.notebook.core

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

/** The page New. */
class StartTest {
    private val day = d(1, 15)
    private fun one(name: String, five: String = "0", link: String = "-") = arrayOf(name, five, link)
    private fun Book.start(from: String, days: String, name: String, month: String, vararg h: Array<String>, at: LocalDate = day, ids: String = "s") = on(at, listOf("start", from, days, name, month) + h.flatMap { it.toList() }, ids = Ids(ids))
    private fun no(b: Book, vararg s: String) = refusedOn(b, day, "start", *s)

    @Test fun `one habit for 30 days is a tracker with its name`() {
        val b = Book().start("$day", "30", "", "0", one("Read 10 pages")); val h = b.habits.single(); assertFalse(h.always); assertEquals(Tracker("s2", "Read 10 pages", day, 30, listOf(h.id)), b.trackers.single()); assertTrue(b.solo(b.trackers[0])); assertEquals(d(2, 13), b.trackers[0].to)
        val c = b.on(day, listOf("renameHabit", h.id, "Read")); assertEquals("both have the new name", "Read", c.trackers[0].name); assertFalse(january().let { it.solo(it.trackers[0]) })
        assertEquals("You already have Read 10 pages, until 13 February.", no(b, "2027-02-01", "30", "", "0", *one("read 10 pages"))); assertEquals("after it is over there is a next one", 2, b.start("2027-02-14", "30", "", "0", one("Read 10 pages")).trackers.size)
    }
    @Test fun `without an end`() {
        val b = Book().start("$day", "-", "", "0", one("Walk"), one("Mosque", "1")); assertEquals(listOf(true, true), b.habits.map { it.always }); assertEquals(listOf(1, 5), b.habits.map { it.parts }); assertTrue(b.trackers.isEmpty())
        assertEquals("Walk, Mosque are already there every day.", no(b, "$day", "-", "", "0", *one("walk"), *one("Mosque"))); assertEquals("Walk is already there every day.", no(b, "$day", "-", "", "0", *one("walk")))
        val c = Book().start("$day", "30", "", "0", one("Walk")).start("$day", "-", "", "0", one("walk")); assertEquals(1, c.habits.size); assertTrue(c.habits[0].always)
    }
    @Test fun `several habits get one tracker`() {
        val b = Book().start("$day", "٣٠", "", "0", one("Quran"), one(" "), one("Walk"), one("quran")); assertEquals(listOf("Quran", "Walk"), b.habits.map { it.name }); assertEquals("15 January, 30 days", b.trackers.single().name); assertEquals("15 January, 30 days 2", b.start("$day", "30", "", "0", one("Gym"), one("Tea")).trackers[1].name)
        assertEquals("Winter", Book().start("$day", "30", "Winter", "0", one("Quran")).trackers[0].name); assertTrue("already" in no(b, "$day", "30", "15 january, 30 days", "0", *one("Gym")))
        for (x in listOf("0", "367", "", "x")) assertEquals("Choose 1 to 366 days.", no(b, "$day", x, "", "0", *one("Gym"))); assertEquals("Write what you want to do.", no(b, "$day", "30", "", "0")); assertEquals("Write what you want to do.", no(b, "$day", "30", "", "0", *one(" ")))
    }
    @Test fun `a month in the middle of it counts from today`() {
        val b = Book().start("2027-01-01", "31", "January", "1", one("Quran"), one("Walk")); val t = b.trackers.single(); assertEquals("January", t.name); assertEquals(31, t.days); assertEquals(Score(0, 1), b.score(t, b.habits[0], day)); assertEquals(Score(0, 17), b.score(t, b.habits[0], d(1, 31)))
        assertEquals("a day before that was done counts, the others are not missed", Score(1, 2), b.on(day, listOf("tick", b.habits[0].id, "2027-01-03", "1")).let { it.score(t, it.habits[0], day) })
        assertEquals("a month to come has nothing to skip", emptyMap<String, LocalDate>(), Book().start("2027-02-01", "28", "February", "1", one("Quran")).trackers[0].since)
        assertEquals("a first day in the past that was chosen counts from there", Score(0, 11), Book().start("2027-01-05", "30", "", "0", one("Quran")).let { it.score(it.trackers[0], it.habits[0], day) })
    }
    @Test fun `it joins what runs in this month`() {
        val b = january(); val c = b.start("2027-01-01", "31", "January", "1", one("Walk"), one("Quran")); assertEquals(2, c.trackers.size); val t = c.trackers[0]; assertEquals(4, t.habits.size); assertEquals(5, c.habits.size); assertEquals(mapOf(c.id("Walk") to day), t.since); assertEquals(Score(0, 1), c.score(t, c.habits.last(), day)); assertEquals(Score(0, 15), c.score(t, c.habits[1], day))
        assertEquals("Quran is already in January.", no(b, "2027-01-01", "31", "January", "1", *one("quran"))); assertEquals("only the same days join", 3, b.start("2027-01-01", "30", "January", "1", one("Walk")).trackers.size); assertEquals("January 2", b.start("2027-01-02", "30", "January", "1", one("Walk")).trackers.last().name)
        val solo = Book().start("2027-01-01", "31", "", "0", one("Walk"), at = d(1, 1)); assertEquals("a habit that stands alone is not joined", listOf("Walk", "January"), solo.start("2027-01-01", "31", "January", "1", one("Quran")).trackers.map { it.name })
        assertEquals(Found(c, true), readBook(write(c))); assertEquals(c, Book().merge(c).first); assertEquals(c, c.merge(c).first)
    }
    @Test fun `a habit that is put into a tracker by hand also counts from today`() {
        val b = january(); val (one, two) = b.trackers; val c = b.on(day, listOf("changeTracker", one.id, "January", "2027-01-01", "31", "n1,n2,n4")); assertEquals(mapOf("n4" to day), c.trackers[0].since); assertEquals(Score(0, 15), c.score(c.trackers[0], c.habits[1], day))
        assertEquals("taken out, and moved to begin today", emptyMap<String, LocalDate>(), c.on(day, listOf("changeTracker", one.id, "January", "2027-01-15", "31", "n1,n4")).trackers[0].since); assertEquals("one that is over is filled in from its first day", emptyMap<String, LocalDate>(), b.on(d(2, 9), listOf("changeTracker", two.id, "Exam weeks", "2027-01-13", "14", "n1,n4,n2")).trackers[1].since)
    }
    @Test fun `a habit that was removed comes back, one that is linked says so`() {
        val b = january().on(day, listOf("tick", "n2", "2027-01-14", "1"), listOf("removeHabit", "n2")); val c = b.start("$day", "-", "", "0", one("quran")); assertEquals("n2", c.habits.last().id); assertEquals(1, c.streak(c.habits.last(), day))
        val l = Book().start("$day", "-", "", "0", one("Quran", "0", "READ")); assertEquals(Link.READ, l.habits[0].link); assertTrue("already the same" in no(l, "$day", "-", "", "0", *one("Quran 2", "0", "READ")))
    }
    @Test fun `a habit that runs alone is removed together with its days, and can start again`() {
        val b = Book().start("$day", "30", "", "0", one("Gym"), at = day).on(day, listOf("tick", "s1", "$day", "1")); val c = b.on(day, listOf("removeHabit", "s1")); assertTrue(c.active().isEmpty()); assertTrue("nothing of it is left on the pages", c.trackers.isEmpty())
        val again = c.start("$day", "30", "", "0", one("gym"), ids = "t"); assertEquals(listOf("gym"), again.trackers.map { it.name }); assertEquals("what was ticked is still there", 1, again.count(again.habits.single(), day))
        assertTrue("one that has not begun", Book().start("2027-02-01", "30", "", "0", one("Gym")).on(day, listOf("removeHabit", "s1")).trackers.isEmpty())
        assertEquals("one that is over stays", 1, b.on(d(2, 14), listOf("removeHabit", "s1")).trackers.size); assertEquals("a tracker with a name of its own stays", 2, january().on(day, listOf("removeHabit", "n1"), listOf("removeHabit", "n4")).trackers.size)
    }
    @Test fun `what 0-3 left behind of a removed habit goes away by itself`() {
        val b = Book().start("$day", "30", "", "0", one("Gym"), one("Tea"), at = day).start("$day", "30", "", "0", one("Walk"), ids = "t"); val walk = b.id("Walk"); val left = b.copy(habits = b.habits.map { if (it.id == walk) it.copy(to = day) else it }); assertEquals(2, left.trackers.size)
        val f = readBook(write(left)); assertTrue(f.complete); assertEquals(left.habits, f.book.habits); assertEquals(1, f.book.trackers.size)
        val gone = b.on(day, listOf("removeHabit", walk)); assertEquals("and does not come back out of a copy", gone, gone.merge(b).first)
    }
    @Test fun `also when the clock of the phone goes back`() {
        val b = Book().start("2027-01-01", "5", "", "0", one("Gym")).on(day, listOf("removeHabit", "s1")); fun solo(at: LocalDate) = Regex(""""trackers":\[.*?"solo":(true|false)""").find(state(b, java.time.YearMonth.from(at), at.atTime(9, 0)))!!.groupValues[1]
        assertEquals("true", solo(day)); assertEquals("no habit is shown then, so it is not shown as one", "false", solo(d(1, 3)))
    }
    @Test fun `a file of 0-2 opens with nothing lost`() {
        val f = readBook(javaClass.getResource("/book-0.2.txt")!!.readText()); assertTrue(f.complete); val b = f.book; assertTrue(b.other.isEmpty()); assertEquals(listOf(5, 3, 2, 5, 2), listOf(b.habits.size, b.trackers.size, b.goals.size, b.steps.size, b.planners.size)); assertTrue(b.settings.feel && b.off.isEmpty() && b.sheets.size > 30)
        assertEquals(app.daily.notebook.neutral(day, true), b); assertEquals(f, readBook(write(b)))
    }
}

class WishTest {
    private fun ok(text: String, name: String, days: Int? = null, much: Int? = null, unit: String = "", finish: Boolean = false, bare: String = name) = assertEquals(text, Wish(name, bare, days, much, unit, finish), wish(text))

    @Test fun `a length in the name`() {
        ok("Walk", "Walk"); ok("", ""); ok("Walk 40 days", "Walk", 40); ok("Walk for 40 days", "Walk", 40); ok("40-day course", "course", 40); ok("Course in the next 20 days", "Course", 20); ok("Course, 2 weeks", "Course", 14); ok("Walk, 20 days, every morning", "Walk every morning", 20); ok("Gym 1 month", "Gym", 30); ok("20 days", "", 20)
        ok("خوێندن ٢٠ ڕۆژ", "خوێندن", 20); ok("وەرزش بۆ ٣٠ ڕۆژ", "وەرزش", 30); ok("کۆرس لە ٢ هەفتەدا", "کۆرس", 14); ok("مشي ٣٠ يوم", "مشي", 30)
    }
    @Test fun `what is no length`() { for (t in listOf("Gym 3 days a week", "Gym 3 days per week", "Fast 2 days every month", "Water every 2 days", "Walk 0 days", "Walk 400 days", "Sleep before 12", "Read 5daysy", "Room 20 daytime", "وەرزش ٣ ڕۆژ لە هەفتەیەکدا")) ok(t, plain(t)) }
    @Test fun `pages and lessons`() {
        ok("Book 300 pages 20 days", "Book 300 pages", 20, 300, "pages", true, "Book"); ok("Book, 1,200 pages, 60 days", "Book, 1,200 pages", 60, 1200, "pages", true, "Book"); ok("300-page book", "300-page book", null, 300, "pages", true, "book"); ok("Course 24 lessons", "Course 24 lessons", null, 24, "lessons", true, "Course")
        ok("کتێب ٣٠٠ لاپەڕە ٢٠ ڕۆژ", "کتێب 300 لاپەڕە", 20, 300, "pages", true, "کتێب"); ok("Read 10 pages", "Read 10 pages", null, 10, "pages", false, "Read"); ok("Quran 5 pages 30 days", "Quran 5 pages", 30, 5, "pages", false, "Quran"); ok("English 1 lesson", "English 1 lesson", null, 1, "lessons", false, "English")
        for (t in listOf("Read 100 pages a day", "10 lessons every week", "Read 60 pages daily")) ok(t, t)
        assertTrue(wish("x".repeat(500) + " 20 days").name.length <= 80)
    }
}
