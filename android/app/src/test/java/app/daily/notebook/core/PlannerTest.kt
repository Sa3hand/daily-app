package app.daily.notebook.core

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

private val FIRST = LocalDate.of(2026, 12, 12)
private val MOSQUE5 = listOf("addHabit", "Mosque", "1", "MOSQUE", "1")
private fun started(vararg more: List<String>, ids: () -> String = Ids()) = Book().doing(listOf("startPlanner", "$FIRST"), *more, ids = ids)
private fun Book.sheet(day: LocalDate = TODAY) = sheets[day] ?: Sheet()

class PlannerTest {
    @Test fun `the example of the guide is 190, everything is 200`() {
        var b = started(); for (p in 0..4) for (s in 0..2) if (p != 4 || s != 2) b = b.doing(listOf("star", "$TODAY", "$p", "$s", "2"))
        for ((part, half) in mapOf("STUDY" to 60, "LEARN" to 10, "READ" to 10, "FAMILY" to 40, "PEOPLE" to 30, "WRONG" to 40, "OWN" to 40, "THANKS" to 10)) b = b.doing(listOf("points", "$TODAY", part, "$half"))
        assertEquals(380, b.sheet().sum); b = b.doing(listOf("star", "$TODAY", "4", "2", "1")); assertEquals("half a star is 2.5", 385, b.sheet().sum)
        b = b.doing(listOf("star", "$TODAY", "4", "2", "2"), listOf("points", "$TODAY", "PEOPLE", "40")); assertEquals(400, b.sheet().sum)
        assertEquals("not more than a part has", 400, b.doing(listOf("points", "$TODAY", "THANKS", "99")).sheet().sum)
    }

    @Test fun `the month of the guide`() {
        val points = listOf(190, 185, 175, 180, 195, 170, 185, 180, 175, 190, 180, 185, 170, 190, 180, 175, 185, 180, 170, 185, 190, 175, 180, 185, 170, 190, 180, 185, 175, 155)
        val b = points.foldIndexed(Book().on(FIRST, listOf("startPlanner", "$FIRST"))) { i, b, p -> b.on(FIRST.plusDays(29), listOf("paper", "${FIRST.plusDays(i.toLong())}", "${2 * p}")) }
        assertEquals(10_820, b.total(FIRST)); assertEquals(902, b.mark(FIRST)); assertEquals(1000, points.indices.fold(b) { c, i -> c.on(FIRST.plusDays(29), listOf("paper", "${FIRST.plusDays(i.toLong())}", "400")) }.mark(FIRST))
    }

    @Test fun `the first star and the mosque habit are one thing`() {
        var b = started(MOSQUE5); val h = b.habits[0]
        b = b.doing(listOf("addTracker", "One", "2026-12-20", "10", h.id), listOf("addTracker", "Two", "2026-12-25", "10", h.id), ids = Ids("t"))
        b = b.doing(listOf("tick", h.id, "$TODAY", "1", "2")); assertEquals(2, b.sheet().stars[6]); assertTrue(b.ticks.isEmpty()); assertEquals(10, b.sheet().sum); assertTrue(b.done(h.id, TODAY, 2))
        assertEquals(listOf(Score(1, 30), Score(1, 5)), b.trackers.map { b.score(it, h, TODAY) })
        b = b.doing(listOf("star", "$TODAY", "2", "0", "1"), listOf("star", "$TODAY", "0", "0", "2")); assertFalse("half is not gone to the mosque", b.done(h.id, TODAY, 2)); assertTrue(b.done(h.id, TODAY, 0)); assertEquals(1, b.count(h, TODAY))
        b = b.doing(listOf("tick", h.id, "$TODAY", "0", "0")); assertEquals(0, b.sheet().stars[0])
        val before = b.doing(listOf("tick", h.id, "2026-12-11", "1", "4")); assertEquals("before the planner it is a tick", setOf(Tick(h.id, FIRST.minusDays(1), 4)), before.ticks); assertEquals(b.sheets, before.sheets)
        assertEquals(1, before.last30(h, TODAY).count { it == 1 })
    }

    @Test fun `the other parts that can be a habit`() {
        for ((link, part, full) in listOf(Triple("FAJR", null, 10), Triple("LEARN", "LEARN", 10), Triple("READ", "READ", 10), Triple("STUDY", "STUDY", 60))) {
            var b = started(listOf("addHabit", "X", "0", link, "1")); val h = b.habits[0]; b = b.doing(listOf("tick", h.id, "$TODAY", "1"))
            assertEquals(link, full, b.sheet().sum); assertTrue(b.full(h, TODAY)); if (part == null) assertEquals(2, b.sheet().stars[1]) else { assertEquals(full, b.sheet().points[Part.valueOf(part)]); b = b.doing(listOf("points", "$TODAY", part, "${full - 1}")); assertFalse("a part of the points is not done", b.full(h, TODAY)) }
            assertTrue(b.doing(listOf("tick", h.id, "$TODAY", "0")).sheet().own.let { it == 0 })
        }
        assertEquals("a link that is once a day", false, started(listOf("addHabit", "X", "1", "READ", "1")).habits[0].prayers); assertTrue(started(listOf("addHabit", "X", "0", "MOSQUE", "1")).habits[0].prayers)
        assertTrue("already" in refusedOn(started(MOSQUE5), TODAY, "addHabit", "Second", "1", "MOSQUE", "1"))
    }

    @Test fun `linking later, unlinking and moving the first day keep every mark`() {
        var b = Book().doing(listOf("addHabit", "Mosque", "1"), listOf("addHabit", "Read")); val h = b.habits[0].id
        for (i in 0L..19) b = b.doing(listOf("tick", h, "${TODAY.minusDays(i)}", "1", "${i % 5}")); val all = (0L..19).map { TODAY.minusDays(it) to (it % 5).toInt() }
        fun kept(c: Book, text: String) { for ((d, p) in all) assertTrue("$text $d", c.done(h, d, p)); assertEquals(text, 20, c.last30(c.habits[0], TODAY).filter { it > 0 }.sum()); c.neverBoth() }
        b = b.doing(listOf("startPlanner", "$FIRST"), listOf("star", "$TODAY", "0", "0", "1"), listOf("star", "$TODAY", "1", "0", "1")); assertEquals(20, b.ticks.size)
        val linked = b.doing(listOf("setHabit", h, "1", "MOSQUE", "1")); kept(linked, "linked"); assertEquals(6, linked.ticks.size); assertEquals("a half star of a prayer that was ticked is full now, the other stays", listOf(2, 1), listOf(linked.sheet().stars[0], linked.sheet().stars[3]))
        val moved = linked.doing(listOf("movePlanner", "$FIRST", "2026-12-14")); kept(moved, "moved"); assertEquals(8, moved.ticks.size)
        val back = moved.doing(listOf("movePlanner", "2026-12-14", "$FIRST")); kept(back, "moved back"); assertEquals(linked.sheets, back.sheets); assertEquals(linked.ticks, back.ticks)
        val free = back.doing(listOf("setHabit", h, "1", "-", "1")); kept(free, "unlinked"); assertEquals(back.sheets, free.sheets)
        val sister = back.doing(listOf("set", "sister", "1")); assertNull(sister.habits[0].link); kept(sister, "sister"); assertNull(sister.doing(listOf("setHabit", h, "1", "MOSQUE", "1")).habits[0].link)
        kept(back.doing(listOf("removeHabit", h), listOf("addHabit", "mosque", "1", "-", "1")).let { c -> c.copy(habits = c.habits.sortedBy { it.id != h }) }, "removed and made again")
    }

    @Test fun `where a planner can start`() {
        val b = started(); assertEquals(true, b.settings.planner); assertEquals(FIRST, b.plannerOf(FIRST.plusDays(29))); assertNull(b.plannerOf(FIRST.plusDays(30))); assertNull(b.plannerOf(FIRST.minusDays(1)))
        assertEquals("This day is already in a planner.", refusedOn(b, TODAY, "startPlanner", "2026-12-25")); assertTrue("12 December" in refusedOn(b, TODAY, "startPlanner", "2026-12-01"))
        assertEquals(2, b.doing(listOf("startPlanner", "2027-01-11")).planners.size); assertTrue("12 December" in refusedOn(b.doing(listOf("startPlanner", "2027-01-11")), TODAY, "movePlanner", "2027-01-11", "2026-11-20"))
        assertEquals("a day can be moved by one", listOf(FIRST.plusDays(1)), b.doing(listOf("movePlanner", "$FIRST", "2026-12-13")).planners)
    }

    @Test fun `a day to come is not marked, a day without a planner neither`() {
        val b = started(); for (s in listOf(listOf("star", "2026-12-26", "0", "0", "2"), listOf("points", "2026-12-26", "STUDY", "60"), listOf("paper", "2026-12-26", "100"))) assertEquals("This day has not come yet.", refusedOn(b, TODAY, *s.toTypedArray()))
        assertEquals("This day is not in a planner.", refusedOn(b, TODAY, "star", "2026-12-11", "0", "0", "2"))
        assertEquals("tasks for tomorrow can be written", "Study", b.doing(listOf("write", "2026-12-26", "OWN", "0", "0", "Study")).sheet(TODAY.plusDays(1)).lines.getValue(Part.OWN)[0].text)
    }

    @Test fun `only the total from paper`() {
        var b = started(MOSQUE5); val h = b.habits[0].id; val y = TODAY.minusDays(1)
        b = b.doing(listOf("tick", h, "$y", "1", "0"), listOf("paper", "$y", "370")); assertEquals("habit ticks do not lower it", 370, b.sheet(y).sum)
        b = b.doing(listOf("tick", h, "$y", "1", "1")); assertEquals(370, b.sheet(y).sum); assertTrue(b.done(h, y, 1))
        val star = b.doing(listOf("star", "$y", "0", "1", "2")); assertNull(star.sheet(y).paper); assertEquals(30, star.sheet(y).sum)
        assertTrue("already has points" in refusedOn(star, TODAY, "paper", "$y", "370")); assertNull(b.doing(listOf("paper", "$y", "-")).sheet(y).paper)
        assertEquals(400, b.doing(listOf("paper", "$y", "999")).sheet(y).sum)
    }

    @Test fun `what is written stays as it was written`() {
        val text = "یا خوا \\n not a line\nسوپاس\tبۆ تۆ 🤲\r\n\r\n  end\\"
        val b = started(listOf("talk", "$TODAY", text), listOf("write", "$TODAY", "THANKS", "1", "0", "دایکم\tو باوکم"), listOf("write", "$TODAY", "OWN", "0", "1", ""))
        assertEquals("یا خوا \\n not a line\nسوپاس بۆ تۆ 🤲\n\n  end\\", b.sheet().talk); assertEquals(listOf(Written(""), Written("دایکم و باوکم")), b.sheet().lines[Part.THANKS]); assertEquals(listOf(Written("", true)), b.sheet().lines[Part.OWN])
        assertEquals(b, readBook(write(b)).book); val long = started(listOf("talk", "$TODAY", "ئ\n".repeat(20_000))); assertEquals(long, readBook(write(long)).book); assertEquals(39_999, long.sheet().talk.length)
        assertEquals("nothing is left of what was emptied", started(), b.doing(listOf("talk", "$TODAY", " \n"), listOf("write", "$TODAY", "THANKS", "1", "0", " "), listOf("write", "$TODAY", "OWN", "0", "0", "")))
        assertEquals(1, write(b).lines().count { it.startsWith("talk\t") })
    }

    @Test fun `a copy adds what is missing on every day and takes nothing away`() {
        val old = started(MOSQUE5, listOf("tick", "n1", "$TODAY", "1", "0"), listOf("points", "$TODAY", "STUDY", "60"), listOf("write", "$TODAY", "FAMILY", "0", "0", "Helped"), listOf("talk", "$TODAY", "Morning"), listOf("paper", "2026-12-14", "370"), listOf("set", "sister", "0"))
        assertEquals(old, Book().merge(old).first); assertEquals(old, old.merge(old).first)
        val here = Book().doing(listOf("addHabit", "mosque"), listOf("tick", "f1", "2026-12-14", "1"), listOf("startPlanner", "2026-12-14"), listOf("star", "$TODAY", "3", "1", "1"), listOf("points", "$TODAY", "STUDY", "20"), listOf("write", "$TODAY", "FAMILY", "0", "0", "Cooked"), listOf("talk", "$TODAY", "Evening"), ids = Ids("f"))
        val b = here.merge(old).first; val s = b.sheet()
        assertEquals(listOf(LocalDate.of(2026, 12, 14)), b.planners); assertEquals(listOf(2, 1, 60), listOf(s.stars[0], s.stars[10], s.points[Part.STUDY])); assertEquals(listOf("Cooked", "Helped"), s.lines[Part.FAMILY]!!.map { it.text }); assertEquals("Evening\n\nMorning", s.talk)
        val h = b.habits.single(); assertEquals("f1", h.id); assertTrue(h.prayers); assertEquals(Link.MOSQUE, h.link); assertEquals(5, b.count(h, LocalDate.of(2026, 12, 14))); assertEquals(370, b.sheet(LocalDate.of(2026, 12, 14)).sum); b.neverBoth()
        assertEquals(b, b.merge(old).first); assertEquals(b, readBook(write(b)).book)
    }

    @Test fun `what the page gets`() {
        val b = started(MOSQUE5, listOf("star", "$TODAY", "0", "0", "2"), listOf("write", "2026-12-20", "WRONG", "0", "0", "Late nights"), listOf("paper", "2026-12-13", "371"), listOf("talk", "$TODAY", "</script>"))
        val s = plannerState(b, TODAY, NOW); for (x in listOf("\"number\":14", "\"sum\":10", "\"first\":\"2026-12-12\"", "\"total\":381", "\"empty\":12", "\"wrong\":\"Late nights\"", "\"canPaper\":true")) assertTrue("$x in $s", x in s); assertFalse("</script" in s)
        assertTrue("\"first\":null" in plannerState(Book(), TODAY, NOW)); val st = state(b, java.time.YearMonth.from(TODAY), NOW); for (x in listOf("\"planner\":{\"on\":true", "\"link\":\"MOSQUE\"")) assertTrue(x, x in st)
    }
}

/** A mark of a habit that is in the planner is never kept in two places. */
internal fun Book.neverBoth() { for (t in ticks) if (habits.first { it.id == t.habit }.link != null) assertNull("$t", plannerOf(t.day)) }
