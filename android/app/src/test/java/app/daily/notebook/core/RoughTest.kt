package app.daily.notebook.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** Many random things in a row, always the same ones. */
class RoughTest {
    @Test fun `wild use of trackers and goals always comes back the same from the file`() {
        val r = Random(11); val names = listOf("Read", "Walk", "مزگەوت", "January", "", "a\tb", "Book"); var b = Book(); val ids = Ids()
        fun day() = TODAY.minusDays(r.nextLong(-20, 60)).toString()
        fun n() = listOf("0", "1", "14", "31", "366", "-3", "x").random(r)
        fun bit() = "${r.nextInt(2)}"
        repeat(2000) {
            val h = b.habits.randomOrNull(r)?.id ?: "x"; val t = b.trackers.randomOrNull(r)?.id ?: "x"; val g = b.goals.randomOrNull(r)?.id ?: "x"; val hs = b.habits.shuffled(r).take(r.nextInt(4)).joinToString(",") { it.id }; val name = names.random(r) + r.nextInt(9)
            val step = listOf(listOf("addHabit", name, bit(), "-", bit()), listOf("setHabit", h, bit(), "-", bit()), listOf("removeHabit", h), listOf("tick", h, day(), bit(), "${r.nextInt(6)}"), listOf("tick", h, day(), "1", "${r.nextInt(6)}"), listOf("addTracker", name, day(), n(), hs), listOf("changeTracker", t, name, day(), n(), hs), listOf("removeTracker", if (b.trackers.size > 4) t else "x"), listOf("renameHabit", h, name), listOf("off", day(), day(), bit()), listOf("off", day(), day(), bit(), h), listOf("start", day(), listOf(n(), "-").random(r), listOf("", name).random(r), bit(), name, bit(), "-", names.random(r), "0", "-"),
                listOf("addGoal", name, day(), n(), n(), "pages"), listOf("changeGoal", g, name, day(), n(), "-", ""), listOf("removeGoal", if (b.goals.size > 4) g else "x"), listOf("step", g, day(), n()), listOf("finishGoal", g, bit())).random(r)
            try { b = b.doing(step, ids = ids) } catch (e: Refused) { }
            if (it % 40 == 0) { val f = readBook(write(b)); assertTrue(f.complete); assertEquals(b, f.book); state(b, java.time.YearMonth.from(TODAY), NOW); reminder(b, TODAY); b.gold(TODAY); b.rows(TODAY); b.habits.forEach { h -> yearState(b, h.id, 2026, NOW) }; assertEquals(b, b.merge(b).first) }
        }
        assertTrue(b.off.size > 5 && b.trackers.any { it.since.isNotEmpty() }); assertTrue(b.habits.size > 5 && b.trackers.size > 2 && b.goals.size > 2 && b.steps.size > 5)
    }

    @Test fun `wild use of the planner never keeps a mark twice and never loses one by linking, moving or merging`() {
        val r = Random(5); var b = Book().doing(listOf("addHabit", "A"), listOf("addHabit", "B", "1"), listOf("addHabit", "C"), ids = Ids("h")); val ids = Ids()
        fun day() = TODAY.minusDays(r.nextLong(-3, 70)).toString()
        fun marks(b: Book) = b.active().flatMap { h -> days(TODAY.minusDays(75), TODAY).filter { b.count(h, it) > 0 }.map { h.id to it } }.toSet()
        fun some(vararg s: String) = s.random(r)
        repeat(1500) {
            val h = b.active().randomOrNull(r)?.id ?: "x"; val p = b.planners.randomOrNull(r)?.toString() ?: day()
            val keeps = listOf(listOf("setHabit", h, some("0", "1"), some("-", "MOSQUE", "FAJR", "LEARN", "READ", "STUDY"), "1"), listOf("startPlanner", day()), listOf("movePlanner", p, day()), listOf("set", "sister", some("0", "0", "1")), listOf("set", "planner", some("0", "1")), listOf("paper", day(), some("-", "370")))
            val step = if (r.nextInt(3) == 0) keeps.random(r) else listOf(listOf("tick", h, day(), some("0", "1"), some("0", "1", "4")), listOf("star", day(), some("0", "2", "4"), some("0", "1", "2"), some("0", "1", "2")), listOf("points", day(), Part.entries.random(r).name, some("0", "10", "60")), listOf("write", day(), some("OWN", "WRONG"), some("0", "3"), some("0", "1"), some("", "a\\b", "ئا")), listOf("talk", day(), some("", "a\nb", "\\n"))).random(r)
            val before = marks(b)
            try { b = b.doing(step, ids = ids) } catch (e: Refused) { }
            b.neverBoth(); if (step in keeps) assertTrue("$it $step", marks(b).containsAll(before))
            if (it % 30 == 0) { val f = readBook(write(b)); assertTrue(f.complete); assertEquals(b, f.book); state(b, java.time.YearMonth.from(TODAY), NOW); plannerState(b, TODAY.minusDays(r.nextLong(0, 60)), NOW); assertEquals("merge $it", b, b.merge(b).first) }
        }
        assertTrue(b.sheets.size > 20 && b.planners.isNotEmpty() && b.ticks.size > 10)
    }

    @Test fun `a copy cut off anywhere is read as far as it goes, and bringing it back never loses anything`() {
        val whole = example(); val text = write(whole); val entries = whole.entries.toSet(); val ticks = whole.ticks
        for (n in 0 until text.length) try {
            val f = readBook(text.take(n)); assertFalse("cut at $n", f.complete); assertTrue("cut at $n", entries.containsAll(f.book.entries) && ticks.containsAll(f.book.ticks))
            if (n % 50 == 0) { val (all, back) = whole.merge(f.book); assertEquals(0, back); assertEquals(entries, all.entries.toSet()); assertEquals(ticks, all.ticks) }
        } catch (e: NotABook) { assertTrue("cut at $n", n < 8) }
    }

    @Test fun `a day of wild use always comes back the same from the file`() {
        val r = Random(7); val signs = "ab 5.,\t\n\"<\\٥هە🙂\u200c\u202e—0123k"; fun text() = (0 until r.nextInt(12)).map { signs[r.nextInt(signs.length)] }.joinToString("")
        var b = Book(); val ids = Ids()
        repeat(6000) {
            val e = b.entries.randomOrNull(r)?.id ?: "x"; val h = b.habits.randomOrNull(r)?.id ?: "x"; val c = b.categories.random(r).id; val day = TODAY.minusDays(r.nextLong(-2, 90)).toString()
            val step = listOf(listOf("add", text()), listOf("add", "${r.nextInt(1, 99999)} ${text()}", c), listOf("change", e, text(), text(), c, day), listOf("delete", e), listOf("tick", h, day, "${r.nextInt(2)}"), listOf("tick", h, day, "1"), listOf("addHabit", text()),
                listOf("renameHabit", h, text()), listOf("moveHabit", h, "${r.nextInt(9)}"), listOf("removeHabit", h), listOf("addCategory", text()), listOf("renameCategory", c, text()), listOf("removeCategory", c), listOf("set", "remind", "${r.nextInt(2)}")).random(r)
            try { b = b.doing(step, ids = ids) } catch (e: Refused) { }
            if (it % 100 == 0) { val f = readBook(write(b)); assertTrue(f.complete); assertEquals(b, f.book); state(b, java.time.YearMonth.from(TODAY), NOW); reminder(b, TODAY); assertEquals(b.entries.size, Book().merge(b).first.entries.size); assertEquals(0, b.merge(b).second) }
        }
        assertTrue(b.entries.size > 100 && b.habits.size > 5)
    }
}
