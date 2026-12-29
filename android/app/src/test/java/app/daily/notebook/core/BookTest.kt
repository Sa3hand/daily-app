package app.daily.notebook.core

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

internal val TODAY: LocalDate = LocalDate.of(2026, 12, 25)
internal val NOW: LocalDateTime = TODAY.atTime(9, 41)
internal class Ids(private val name: String = "n") : () -> String { var n = 0; override fun invoke() = "$name${++n}" }
internal fun Book.doing(vararg steps: List<String>, now: LocalDateTime = NOW, ids: () -> String = Ids()) = steps.fold(this) { b, s -> b.act(s[0], s.drop(1), now, ids) }
private fun refused(b: Book, vararg s: String): String { try { b.doing(s.toList()) } catch (e: Refused) { return e.message!! }; fail("not refused"); return "" }

class BookTest {
    @Test fun `a word finds its category`() {
        val b = Book()
        mapOf("Lunch" to "food", "Taxi" to "transport", "تاکسی" to "transport", "تاكسي" to "transport", "taxi to work" to "transport", "Bread and fruit" to "groceries", "shoes" to "clothes",
            "نانی نیوەڕۆ" to "food", "کرێی خانوو" to "home", "eggs" to "groceries", "doctor" to "health", "xyz" to "other", "" to "other").forEach { (w, c) -> assertEquals(w, c, b.guess(w)) }
    }

    @Test fun `a corrected word is remembered`() {
        var b = Book().doing(listOf("add", "5000 Falcon"))
        assertEquals("other", b.entries.single().category)
        b = b.doing(listOf("change", b.entries[0].id, "5000", "Falcon", "transport", "2026-12-25"))
        assertEquals("transport", b.guess("falcon")); assertEquals("transport", b.guess("FALCON")); assertEquals("transport", b.guess("falcon home"))
        assertEquals("food", b.guess("lunch"))
    }

    @Test fun `add, change, delete and bring back`() {
        var b = Book().doing(listOf("add", "5000 Lunch"), listOf("add", "3500 Taxi", "home"))
        assertEquals(listOf("food", "home"), b.entries.map { it.category }); assertEquals("home", b.guess("taxi"))
        val e = b.entries[0]
        b = b.doing(listOf("change", e.id, "6,000", "Dinner", "food", "2026-12-24"))
        assertEquals(e.copy(amount = 6000, word = "Dinner", day = TODAY.minusDays(1)), b.entries[0])
        val gone = b.entries[0]
        b = b.doing(listOf("delete", e.id)); assertEquals(1, b.entries.size)
        b = b.doing(listOf("restore", gone.id, "2026-12-24", "6000", "Dinner", "food", gone.at.toString()))
        assertTrue(gone in b.entries); assertEquals(b, b.doing(listOf("restore", gone.id, "2026-12-24", "6000", "Dinner", "food", gone.at.toString())))
    }

    @Test fun `what cannot be saved says why`() {
        val b = Book().doing(listOf("add", "5000 Lunch"), listOf("addHabit", "Read"))
        assertTrue("amount" in refused(b, "add", "lunch")); assertTrue("amount" in refused(b, "change", b.entries[0].id, "", "Lunch", "food", "2026-12-25"))
        assertTrue("earlier day" in refused(b, "change", b.entries[0].id, "5", "Lunch", "food", "2026-12-26"))
        assertTrue("name" in refused(b, "addHabit", "  ")); assertTrue("already" in refused(b, "addHabit", "read "))
        assertTrue("already" in refused(b, "addCategory", "FOOD"))
    }

    @Test fun `a tick carries what is wanted`() {
        var b = Book().doing(listOf("addHabit", "Read")); val h = b.habits[0].id
        b = b.doing(listOf("tick", h, "2026-12-25", "1"), listOf("tick", h, "2026-12-25", "1")); assertEquals(setOf(Tick(h, TODAY)), b.ticks)
        b = b.doing(listOf("tick", h, "2026-12-25", "0"), listOf("tick", h, "2026-12-25", "0")); assertEquals(emptySet<Tick>(), b.ticks)
        assertEquals("not in the future, not for a habit that is gone", b, b.doing(listOf("tick", h, "2026-12-26", "1"), listOf("tick", "nobody", "2026-12-25", "1")))
    }

    @Test fun `habits are renamed, moved, removed and brought back`() {
        var b = Book().doing(listOf("addHabit", "Read"), listOf("addHabit", "Walk"), listOf("addHabit", "Water"))
        val (r, w, a) = b.habits.map { it.id }
        b = b.doing(listOf("moveHabit", a, "0"), listOf("renameHabit", w, "Run")); assertEquals(listOf("Water", "Read", "Run"), b.active().map { it.name })
        b = b.doing(listOf("tick", r, "2026-12-25", "1"), listOf("removeHabit", r)); assertEquals(listOf("Water", "Run"), b.active().map { it.name })
        b = b.doing(listOf("moveHabit", w, "0")); assertEquals(listOf("Run", "Water"), b.active().map { it.name })
        b = b.doing(listOf("addHabit", "read")); assertEquals(3, b.habits.size); assertTrue(Tick(r, TODAY) in b.ticks); assertEquals("read", b.active().single { it.id == r }.name)
    }

    @Test fun `categories`() {
        var b = Book().doing(listOf("add", "5000 Lunch"), listOf("addCategory", "Gifts"))
        val g = b.categories.last(); assertEquals("Gifts", g.name)
        b = b.doing(listOf("renameCategory", g.id, "Presents"), listOf("removeCategory", "phone")); assertEquals("Presents", b.categories.last().name); assertFalse(b.categories.any { it.id == "phone" })
        assertTrue("still has" in refused(b, "removeCategory", "food")); assertTrue("stays" in refused(b, "removeCategory", "other"))
        assertEquals("a word of a category that is gone", "other", b.guess("sim"))
    }

    @Test fun `settings`() {
        val b = Book().doing(listOf("set", "remind", "0"), listOf("set", "remindAt", "20:30"), listOf("set", "tellMonth", "0"), listOf("set", "copy", "0"))
        assertEquals(Settings(false, LocalTime.of(20, 30), false, null, false), b.settings)
    }
}

/** The book of the drawings: 12,500 today, 412,000 in December, 486,250 in November. */
fun example(): Book {
    var n = 0
    fun e(day: String, amount: Long, category: String, word: String) = Entry("e${++n}", LocalDate.parse(day), amount, word, category, n.toLong())
    val h = listOf("Read", "Walk", "Water", "Sleep before 12").mapIndexed { i, name -> Habit("h$i", name, LocalDate.of(2026, 10, 1), null) }
    val runs = listOf("101101101101110110111111111111", "101110110110110011011011000111", "111111111111111111010111111110", "011011001001101100100100110100")
    val ticks = runs.flatMapIndexed { i, r -> r.mapIndexedNotNull { d, c -> if (c == '1') Tick("h$i", TODAY.minusDays(29L - d)) else null } }
    val november = listOf(19, 13, 23, 8).flatMapIndexed { i, count -> (1..count).map { Tick("h$i", LocalDate.of(2026, 11, it)) } }
    return Book(entries = listOf(e("2026-11-03", 171000, "food", "Restaurant"), e("2026-11-05", 118500, "groceries", "Market"), e("2026-11-09", 82250, "transport", "Taxi"), e("2026-11-10", 64000, "home", "Generator"),
        e("2026-11-20", 50500, "other", "Gift"), e("2026-12-02", 143000, "food", "Restaurant"), e("2026-12-04", 92000, "groceries", "Market"), e("2026-12-08", 68000, "transport", "Fuel"), e("2026-12-11", 45000, "clothes", "Shoes"),
        e("2026-12-15", 35000, "phone", "Recharge"), e("2026-12-20", 16500, "other", "Gift"), e("2026-12-25", 5000, "food", "Lunch"), e("2026-12-25", 3500, "transport", "Taxi"), e("2026-12-25", 4000, "groceries", "Bread and fruit")),
        habits = h, ticks = (ticks + november).toSet())
}

class SumsTest {
    private val b = example(); private val dec = YearMonth.of(2026, 12); private val nov = YearMonth.of(2026, 11)

    @Test fun `the sums of the drawings`() {
        assertEquals(12_500, b.spent(TODAY)); assertEquals(412_000, b.spent(dec)); assertEquals(486_250, b.spent(nov))
        assertEquals(listOf("food" to 148_000L, "groceries" to 96_000L, "transport" to 71_500L, "clothes" to 45_000L, "phone" to 35_000L, "other" to 16_500L), b.byCategory(dec).map { it.first.id to it.second })
    }

    @Test fun `days in a row`() {
        val (r, w, a, s) = b.habits
        assertEquals(12, b.streak(r, TODAY)); assertEquals(3, b.streak(w, TODAY)); assertEquals("today is still open", 8, b.streak(a, TODAY)); assertEquals(0, b.streak(s, TODAY))
        assertEquals(listOf(24, 19, 27, 14), b.habits.map { b.last30(it, TODAY).count { d -> d == 1 } })
    }

    @Test fun `a new habit is not judged by days before it`() {
        val c = Book(habits = listOf(Habit("x", "New", TODAY.minusDays(2), null)), ticks = setOf(Tick("x", TODAY)))
        assertEquals(List(27) { -1 } + listOf(0, 0, 1), c.last30(c.habits[0], TODAY)); assertEquals(Score(1, 3), c.monthOf(c.habits[0], dec, TODAY)); assertNull(c.monthOf(c.habits[0], nov, TODAY))
        val d = c.copy(ticks = c.ticks + Tick("x", TODAY.minusDays(4))); assertEquals("a day ticked later counts", Score(2, 5), d.monthOf(d.habits[0], dec, TODAY))
    }

    @Test fun `a month counts to today, a finished one to its end, a removed habit stays in finished ones`() {
        assertEquals(25, b.monthOf(b.habits[0], dec, TODAY)!!.of); assertEquals(30, b.monthOf(b.habits[0], nov, TODAY)!!.of)
        val gone = b.habits[0].copy(to = TODAY); assertNull(b.monthOf(gone, dec, TODAY)); assertNotNull(b.monthOf(gone, nov, TODAY))
    }
}
