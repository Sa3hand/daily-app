package app.daily.notebook.core

import app.daily.notebook.filled
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Days that do not count, the gold day and the year. */
class OffTest {
    private val day = d(1, 15)
    /** Read is there every day from 1 January, done on all days but the 10th, 11th and today. */
    private val read = Book().on(d(1, 1), listOf("addHabit", "Read"), ids = Ids()).let { b -> days(d(1, 1), d(1, 14)).filter { it.dayOfMonth !in 10..11 }.fold(b) { x, t -> x.on(day, listOf("tick", "n1", "$t", "1")) } }
    private val h = read.habits[0]
    private fun Book.off(from: Int, to: Int, on: Int = 1, vararg habit: String) = on(day, listOf("off", "2027-01-%02d".format(from), "2027-01-%02d".format(to), "$on", *habit))
    private fun full(b: Book) = Regex(""""full":(\d+),"of":(\d+),"off":(\w+)""").find(state(b, YearMonth.of(2027, 1), day.atTime(9, 0)))!!.groupValues.drop(1).joinToString(" ")

    @Test fun `a day off is not missed and does not break the row`() {
        assertEquals(3, read.streak(h, day)); assertEquals(Score(12, 15), read.monthOf(h, YearMonth.of(2027, 1), day)); assertEquals("12 15 false", full(read))
        val b = read.off(10, 11); assertEquals("over the two days, and they are not counted in it", 12, b.streak(h, day)); assertEquals(Score(12, 13), b.monthOf(h, YearMonth.of(2027, 1), day)); assertEquals("12 13 false", full(b)); assertEquals(read.ticks, b.ticks)
        assertEquals("12 12 true", full(b.off(15, 17))); assertEquals(12, b.off(15, 17).streak(h, day))
        assertEquals("done anyway", Score(13, 13), b.off(15, 15).on(day, listOf("tick", "n1", "2027-01-15", "1")).monthOf(h, YearMonth.of(2027, 1), day)); assertEquals(13, b.off(15, 15).on(day, listOf("tick", "n1", "2027-01-15", "1")).streak(h, day))
        assertNull("a month of only days off", Book().on(d(2, 1), listOf("addHabit", "Walk")).let { it.on(d(2, 3), listOf("off", "2027-02-01", "2027-02-28", "1")).monthOf(it.habits[0], YearMonth.of(2027, 2), d(2, 3)) })
    }

    @Test fun `some prayers on a day off count for themselves`() {
        val b = january().on(day, listOf("tick", "n1", "2027-01-14", "1", "0"), listOf("tick", "n1", "2027-01-14", "1", "3"), listOf("off", "2027-01-14", "2027-01-14", "1")); assertEquals(Score(2, 72), b.score(b.trackers[0], b.habits[0], day)); assertEquals(Score(0, 14), b.score(b.trackers[0], b.habits[1], day))
    }

    @Test fun `it can be taken back, for all and for one`() {
        val two = read.on(day, listOf("addHabit", "Walk"), ids = Ids("w")); val b = two.off(15, 17); assertEquals(d(1, 17), b.offUntil(day)); assertNull(two.offUntil(day)); assertNull(b.offUntil(d(1, 18)))
        assertEquals(two, b.off(15, 17, 0)); assertEquals("only today", d(1, 17), b.off(15, 15, 0).offUntil(d(1, 16)))
        val one = b.off(16, 16, 0, "n1"); assertFalse(one.isOff(h, d(1, 16))); assertTrue("the other habit keeps its day off", one.isOff(one.habits[1], d(1, 16))); assertTrue(one.isOff(h, d(1, 17)))
        val own = two.off(12, 12, 1, "n1"); assertTrue(own.isOff(h, d(1, 12))); assertFalse(own.isOff(own.habits[1], d(1, 12))); assertEquals(two, own.off(12, 12, 0, "n1")); assertEquals("twice is once", b, b.off(16, 16, 1, "n1")); assertEquals(two, two.off(12, 12, 1, "nobody"))
        assertEquals("The last day is before the first day.", refusedOn(two, day, "off", "2027-01-17", "2027-01-16", "1")); assertEquals("Choose days within one year.", refusedOn(two, day, "off", "2027-01-15", "2028-01-20", "1")); assertEquals("Choose days within one year.", refusedOn(two, day, "off", "2028-03-01", "2028-03-02", "1"))
    }

    @Test fun `no point of the planner is touched`() {
        val b = filled(); val off = b.doing(listOf("off", "2026-12-20", "2026-12-25", "1"), listOf("off", "2026-12-18", "2026-12-18", "1", b.habits[1].id)); assertEquals(b.sheets, off.sheets); assertEquals(b.total(LocalDate.of(2026, 12, 12)), off.total(LocalDate.of(2026, 12, 12)))
    }

    @Test fun `saved, read, and brought back with the habit of that name`() {
        val b = read.off(10, 11).off(5, 5, 1, "n1").off(3, 3, 1, "n1"); assertEquals(Found(b, true), readBook(write(b))); assertTrue("off\tn1\t2027-01\t3,5\n" in write(b)); assertEquals(b, b.merge(b).first); assertEquals(b, Book().merge(b).first)
        val fresh = Book().on(day, listOf("addHabit", "read"), ids = Ids("f")).merge(b).first; assertTrue(fresh.isOff(fresh.habits[0], d(1, 5))); assertTrue(fresh.isOff(fresh.habits[0], d(1, 10))); assertEquals(fresh, fresh.merge(b).first)
        assertFalse(readBook(write(b.copy(settings = Settings(feel = false)))).book.settings.feel)
    }

    @Test fun `the evening reminder knows it, and comes back after a long journey`() {
        val b = read.off(15, 30); assertNull(reminder(b, day)); assertNull(reminder(b, d(1, 30))); assertEquals("Still open today: Read", reminder(b, d(1, 31))!!.first)
        assertEquals("one of two", "Still open today: Walk", reminder(read.on(day, listOf("addHabit", "Walk")).off(15, 15, 1, "n1"), day)!!.first)
    }

    @Test fun `the box says it`() { val r = read.off(15, 15).rows(day)[0]; assertEquals("day off", r.text); assertEquals("tick" to "n1", r.act); assertEquals("", read.off(15, 15).on(day, listOf("tick", "n1", "2027-01-15", "1")).rows(day)[0].text) }

    @Test fun `the gold day`() {
        fun gold(b: Book, vararg s: List<String>) = b.on(day, *s).gold(day)
        val done = listOf("tick", "n1", "2027-01-15", "1")
        assertFalse("nothing to do is not gold", Book().gold(day)); assertFalse(read.gold(day)); assertTrue(gold(read, done)); assertFalse(gold(read, done, listOf("tick", "n1", "2027-01-15", "0"))); assertFalse("only a day off", gold(read, listOf("off", "2027-01-15", "2027-01-15", "1")))
        assertTrue("the habit that does not count is not needed", gold(read.on(day, listOf("addHabit", "Walk"), ids = Ids("w")), done, listOf("off", "2027-01-15", "2027-01-15", "1", "w1")))
        val ill = read.on(day, listOf("addHabit", "Walk"), listOf("off", "2027-01-15", "2027-01-15", "1"), done, ids = Ids("w")); assertFalse("ill, and one of two done: that is not everything", ill.gold(day)); assertTrue(gold(ill, listOf("tick", "w1", "2027-01-15", "1")))
        val goals = read.on(day, listOf("addGoal", "Book", "2027-01-15", "20", "300", "pages"), listOf("addGoal", "Course", "2027-01-15", "40", "-", ""), listOf("addGoal", "Later", "2027-02-01", "40", "-", ""), ids = Ids("g"))
        assertFalse(gold(goals, done)); assertFalse(gold(goals, done, listOf("step", "g1", "2027-01-15", "14"), listOf("step", "g2", "2027-01-15", "1"))); assertTrue(gold(goals, done, listOf("step", "g1", "2027-01-15", "15"), listOf("step", "g2", "2027-01-15", "1")))
        assertTrue("finished today", Book().on(day, listOf("addGoal", "Course", "2027-01-15", "40", "-", ""), listOf("finishGoal", "n1", "1"), ids = Ids()).gold(day))
        val five = january(); assertFalse(gold(five, *(0..3).map { listOf("tick", "n1", "2027-01-15", "1", "$it") }.toTypedArray())); assertTrue(gold(five, *((0..4).map { listOf("tick", "n1", "2027-01-15", "1", "$it") } + listOf("n2", "n3", "n4").map { listOf("tick", it, "2027-01-15", "1") }).toTypedArray()))
        assertTrue("the planner is not needed", filled().let { b -> b.doing(*((0..4).map { listOf("tick", b.habits[0].id, "2026-12-25", "1", "$it") } + listOf(listOf("tick", b.habits[1].id, "2026-12-25", "1"))).toTypedArray()).gold(TODAY) })
    }

    private fun year(b: Book, id: String, y: Int, at: LocalDate = day) = yearState(b, id, y, at.atTime(9, 0))
    private fun months(s: String) = Regex("""\[(-?\d[^\[\]]*)]""").findAll(s.substringAfter("\"months\":")).map { m -> m.groupValues[1].split(',').map { it.toInt() } }.toList()
    @Test fun `the year of a habit`() {
        val s = year(read.off(10, 10).off(20, 21), "n1", 2027); val m = months(s); assertTrue(s, s.startsWith("""{"year":2027,"older":null,"newer":null,"done":12,"of":14,"""))
        assertEquals(listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31), m.map { it.size }); assertEquals(listOf(1, 32, 0, 1), m[0].subList(8, 12)); assertEquals("today is open, then nothing yet, and two days off that were chosen before", listOf(0, -1, -1, -1, -1, 32, 32, -1), m[0].subList(14, 22)); assertTrue(m.drop(1).flatten().all { it == -1 })
        val old = readBook(javaClass.getResource("/book-0.1.txt")!!.readText()).book; val a = year(old, old.habits[0].id, 2026, day); assertTrue(a.take(60), a.startsWith("""{"year":2026,"older":null,"newer":2027,""")); assertTrue("before it was there", months(a)[0].all { it == -1 }); assertEquals("null", year(old, "nobody", 2026))
    }
    @Test fun `the year of a habit that is only in trackers shows their days`() {
        val b = january().on(d(2, 3), listOf("tick", "n4", "2027-02-02", "1")); val m = months(year(b, "n4", 2027, d(2, 3))); assertEquals(listOf(-1, 0), m[0].subList(11, 13)); assertEquals(listOf(0, -1), m[0].subList(25, 27)); assertEquals(listOf(-1, 1, -1), m[1].take(3)); assertTrue("\"done\":1,\"of\":15," in year(b, "n4", 2027, d(2, 3)))
    }
}
