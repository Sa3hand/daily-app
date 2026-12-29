package app.daily.notebook.core

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Two years of use: a tap must not get slow. A phone is a few times slower than this computer. */
class SpeedTest {
    @Test fun `two years of use stay quick`() {
        val end = LocalDate.of(2028, 12, 24); val now = end.atTime(12, 0); val first = end.minusDays(729); val all = days(first, end); val text = "سوپاس بۆ خوا بۆ ئەمڕۆ ".repeat(40)
        val habits = (0..7).map { Habit("h$it", "Habit $it", first, null, prayers = it == 0, link = if (it == 0) Link.MOSQUE else if (it == 1) Link.READ else null) }
        val b = Book(entries = all.flatMap { d -> (1..6).map { Entry("$d$it", d, 5000L * it, "Lunch", "food", it.toLong()) } }, habits = habits, ticks = all.flatMap { d -> habits.drop(1).map { Tick(it.id, d) } }.toSet(), settings = Settings(planner = true),
            trackers = (0..23).map { m -> YearMonth.of(2027, 1).plusMonths(m.toLong()).let { Tracker("t$m", "Month $m", it.atDay(1), it.lengthOfMonth(), habits.map { h -> h.id }) } }, goals = (0..11).map { Goal("g$it", "Book $it", first.plusDays(60L * it), 60, 6000, "pages", if (it < 10) first.plusDays(60L * it + 59) else null) }, steps = all.withIndex().map { (i, d) -> Step("g${minOf(11, i / 60)}", d, 10) },
            planners = (0L..24L).map { first.plusDays(30 * it) }.filter { it <= end }, sheets = all.associateWith { Sheet(List(15) { 2 }, mapOf(Part.READ to 10), mapOf(Part.THANKS to List(5) { Written("سوپاس") }), text) })
        fun ms(name: String, f: () -> Unit): Long { repeat(3) { f() }; val t = System.nanoTime(); repeat(5) { f() }; return ((System.nanoTime() - t) / 5_000_000).also { println("SPEED $name $it ms") } }
        val state = ms("state") { state(b.copy(), YearMonth.from(end), now) }; val page = ms("planner") { plannerState(b, end, now) }; val file = ms("write and read") { readBook(write(b)) }; val save = ms("write") { write(b) }; val rows = ms("box") { b.rows(end) }; val year = ms("year") { yearState(b, "h0", 2028, now) }
        println("SPEED page ${state(b, YearMonth.from(end), now).length / 1024} KB"); println("SPEED size ${write(b).toByteArray().size / 1024} KB"); assertTrue("$state $page $save $rows", state < 150 && page < 50 && save < 100 && rows < 50 && year < 50); assertTrue("$file", file < 500)
    }
}
