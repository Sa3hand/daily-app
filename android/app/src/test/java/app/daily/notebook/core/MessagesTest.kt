package app.daily.notebook.core

import app.daily.notebook.filled
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

class MessagesTest {
    @Test fun `who only keeps habits is not asked about spending`() {
        val b = Book(habits = listOf(Habit("h", "Read", TODAY.minusDays(3), null)))
        assertEquals("Still open today: Read" to "Tap to tick it.", reminder(b, TODAY)); assertNull(reminder(b.copy(ticks = setOf(Tick("h", TODAY))), TODAY))
    }

    private val b = example()
    private val at = LocalTime.of(21, 0)

    @Test fun `what is still open`() {
        assertEquals("Still open today: Water, Sleep before 12" to "Spent today: 12,500", reminder(b, TODAY))
        assertEquals("Still open today: Water, Sleep before 12" to "No spending written today", reminder(b.copy(entries = b.entries.filter { it.day < TODAY }), TODAY))
    }
    @Test fun `nothing open means no message`() {
        val done = b.copy(ticks = b.ticks + Tick("h2", TODAY) + Tick("h3", TODAY)); assertNull(reminder(done, TODAY))
        assertEquals("No spending written today", reminder(done.copy(entries = done.entries.filter { it.day < TODAY }), TODAY)!!.first)
    }
    @Test fun `it does not go on for ever when the app is not used`() {
        assertNotNull(reminder(b, TODAY.plusDays(7))); assertNull(reminder(b, TODAY.plusDays(8))); assertNull(reminder(Book(), TODAY))
        assertNotNull("a habit was just made", reminder(Book().doing(listOf("addHabit", "Read")), TODAY))
    }
    private val ids = Ids("x"); private fun Book.does(vararg a: String) = act(a[0], a.drop(1), NOW, ids)
    @Test fun `trackers, prayers, goals and the planner`() {
        val b = filled(); assertEquals("Still open today: Mosque 2 of 5, Quran, 5 pages" to "Tap to tick it.", reminder(b, TODAY))
        val goals = b.does("addGoal", "Clean Code", "2026-12-20", "20", "320", "pages").does("addGoal", "Later", "2027-01-05", "20", "-", ""); assertEquals("Still open today: Mosque 2 of 5, Quran, 5 pages, Clean Code", reminder(goals, TODAY)!!.first)
        assertEquals("worked on it", "Still open today: Mosque 2 of 5, Quran, 5 pages", reminder(goals.does("step", goals.goals[0].id, "$TODAY", "3"), TODAY)!!.first)
        val later = Book(entries = b.entries).does("addHabit", "Read", "0", "-", "0").let { it.does("addTracker", "January", "2027-01-01", "31", it.habits.last().id) }; assertNull("nothing to do before it starts", reminder(later, TODAY))
    }
    @Test fun `the planner is only named when nothing is marked in it`() {
        val b = Book().does("startPlanner", "2026-12-12"); val used = b.does("star", "2026-12-24", "0", "0", "2")
        assertEquals("Your planner is still empty today" to "Tap to fill it in.", reminder(used, TODAY)); assertNull(reminder(used.does("star", "2026-12-25", "0", "0", "1"), TODAY)); assertNull(reminder(used.does("set", "planner", "0"), TODAY)); assertNotNull(reminder(used.does("write", "2026-12-25", "OWN", "0", "0", "secret"), TODAY))
        val habit = used.does("addHabit", "Read"); assertEquals("Still open today: Read" to "Your planner is still empty today. Tap to open it.", reminder(habit, TODAY))
        assertEquals("Your planner is still empty today. Spent today: 5,000", reminder(habit.does("add", "5000 lunch"), TODAY)!!.second)
        assertNull("30 days are over", reminder(used.copy(sheets = used.sheets + (TODAY.plusDays(20) to Sheet(paper = 10))), TODAY.plusDays(20)))
    }
    @Test fun `steps and the planner count as use`() {
        val old = Book(habits = listOf(Habit("h", "Read", TODAY.minusDays(60), null)), goals = listOf(Goal("g", "Book", TODAY.minusDays(60), 90, null, "", null)), planners = listOf(TODAY.minusDays(20)), settings = Settings(planner = true)); assertNull(reminder(old, TODAY))
        assertNotNull(reminder(old.copy(steps = listOf(Step("g", TODAY.minusDays(3), 1))), TODAY)); assertNotNull(reminder(old.copy(sheets = mapOf(TODAY.minusDays(3) to Sheet(paper = 300))), TODAY)); assertNotNull(reminder(old.does("addGoal", "New", "$TODAY", "20", "-", ""), TODAY))
        assertNull("a plan for later is no use", reminder(old.copy(goals = old.goals + Goal("n", "Next", TODAY.plusDays(20), 20, null, "", null)), TODAY))
    }
    @Test fun `never a word of what was written in the planner`() { val b = filled(); val words = b.sheets.values.flatMap { s -> s.lines.values.flatten().map { it.text } + s.talk.lines() }.filter { it.isNotEmpty() }; assertTrue(words.size > 3)
        for (x in listOf(b, b.does("addHabit", "Read"), b.does("add", "5000 lunch"))) for (d in 0L..7L) reminder(x, TODAY.plusDays(d))?.let { m -> assertTrue(words.none { it in m.first || it in m.second }) } }

    @Test fun `the next evening`() {
        assertEquals(TODAY.atTime(21, 0), nextReminder(NOW, at)); assertEquals(TODAY.plusDays(1).atTime(21, 0), nextReminder(TODAY.atTime(21, 0), at))
    }
    @Test fun `the month`() {
        assertEquals("November is ready: 486,250 dinar" to "Most went to Food. Best habit: Water, 28 of 30.", monthNews(b, YearMonth.of(2026, 11), TODAY))
        assertNull(monthNews(b, YearMonth.of(2026, 9), TODAY))
        assertEquals("Most went to Food.", monthNews(b.copy(habits = emptyList()), YearMonth.of(2026, 11), TODAY)!!.second)
        assertEquals("November is ready", monthNews(b.copy(entries = emptyList()), YearMonth.of(2026, 11), TODAY)!!.first)
    }
    @Test fun `when the month is told`() {
        val told = b.copy(settings = Settings(told = YearMonth.of(2026, 11))); val first = LocalDateTime.of(2027, 1, 1, 10, 0)
        assertEquals("everything told", first, nextMonthNews(told, NOW)); assertEquals("nothing written in the month before", first, nextMonthNews(Book(), NOW))
        assertEquals("the phone was off", NOW.minusHours(3).toLocalDate().atTime(10, 0), nextMonthNews(b, NOW.minusHours(3)))
        assertEquals(TODAY.atTime(15, 1), nextMonthNews(b, TODAY.atTime(15, 0)))
        assertEquals(first, nextMonthNews(told, LocalDateTime.of(2026, 12, 31, 23, 59)))
    }
}
