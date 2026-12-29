package app.daily.notebook.core

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

private fun notABook(text: String): String { try { readBook(text) } catch (e: NotABook) { return e.message!! }; fail("was read"); return "" }

class FormatTest {
    private val odd = example().let { b -> b.copy(entries = b.entries + Entry("odd", TODAY, 1, "نانی نیوەڕۆ 🍞 \\ \"x\" # end", "own", 7), categories = b.categories + Category("own", "دیاری"),
        words = mapOf("falcon" to "transport", "نانی خۆش" to "food"), settings = Settings(false, LocalTime.of(20, 5), false, YearMonth.of(2026, 11), false)) }

    @Test fun `written and read again it is the same`() { for (b in listOf(Book(), example(), odd)) assertEquals(Found(b, true), readBook(write(b))) }
    @Test fun `also after an editor has changed the line ends`() = assertEquals(Found(odd, true), readBook("\uFEFF" + write(odd).replace("\n", "\r\n")))
    @Test fun `lines of a newer version survive`() {
        val f = readBook(write(example()).replace("\nend\t", "\nloan\tx\t5000\nend\t")); assertEquals(listOf("loan\tx\t5000"), f.book.other); assertTrue("\nloan\tx\t5000\n" in write(f.book))
    }
    @Test fun `a file that was cut off gives what is there`() {
        val text = write(example()); var last = 0
        for (cut in listOf(200, 400, 700, text.length - 5)) { val f = readBook(text.take(cut)); assertFalse(f.complete); assertTrue(f.book.entries.size >= last); last = f.book.entries.size; assertTrue(f.book.entries.all { it in example().entries }) }
        assertEquals(14, last)
    }
    @Test fun `other files are refused`() { notABook(""); notABook("hello"); notABook("{\"a\":1}"); assertTrue("newer version" in notABook("daily\t2\nend\t0")) }
}

class MergeTest {
    private val copy = example()
    @Test fun `everything comes back once`() {
        val (b, n) = Book().merge(copy); assertEquals(14, n); assertEquals(copy, b)
        val (again, zero) = b.merge(copy); assertEquals(0, zero); assertEquals(b, again)
    }
    @Test fun `the same habit made again is one habit`() {
        val fresh = Book().doing(listOf("addHabit", "read"), listOf("addHabit", "Gym"), listOf("tick", "n1", "2026-12-25", "1"), listOf("add", "250 Tea"), ids = Ids())
        val (b, n) = fresh.merge(copy); assertEquals(14, n); assertEquals(15, b.entries.size)
        assertEquals(listOf("read", "Gym", "Walk", "Water", "Sleep before 12"), b.active().map { it.name })
        val read = b.active()[0]; assertEquals("n1", read.id); assertEquals(LocalDate.of(2026, 10, 1), read.from); assertEquals(43, b.ticks.count { it.habit == "n1" })
        assertEquals(12, b.streak(read, TODAY))
    }
    @Test fun `what was changed here stays, what was deleted comes back`() {
        val here = copy.doing(listOf("change", "e12", "6000", "Lunch", "food", "2026-12-25"), listOf("delete", "e13"))
        val (b, n) = here.merge(copy); assertEquals(1, n); assertEquals(6000, b.entries.single { it.id == "e12" }.amount)
    }
    @Test fun `own categories come back, also with another ID`() {
        val old = Book(categories = CATEGORIES + Category("a1", "Gifts"), entries = listOf(Entry("x", TODAY, 5, "Ring", "a1", 1)), words = mapOf("ring" to "a1"))
        assertEquals("a1", Book().merge(old).first.categories.last().id)
        val b = Book(categories = CATEGORIES + Category("b2", "gifts")).merge(old).first; assertEquals("b2", b.entries.single().category); assertEquals("b2", b.guess("ring")); assertEquals(CATEGORIES.size + 1, b.categories.size)
    }
    @Test fun `settings come back only into an unused app`() {
        val old = copy.copy(settings = Settings(remind = false)); assertFalse(Book().merge(old).first.settings.remind)
        assertTrue(Book().doing(listOf("add", "5000 x")).merge(old).first.settings.remind)
    }
}

class ShelfTest {
    @get:Rule val t = TemporaryFolder()
    private val dir get() = t.root
    private fun f(n: String) = File(dir, n)
    private fun aside() = dir.list()!!.count { it.startsWith("broken-") }

    @Test fun `empty at first, then what was saved`() {
        assertEquals(Loaded(Book(), null), Shelf(dir).load())
        Shelf(dir).save(example()); assertEquals(Loaded(example(), null), Shelf(dir).load())
    }
    @Test fun `a broken book is put aside and the one before is used`() {
        val s = Shelf(dir); s.save(example()); s.save(example().doing(listOf("add", "250 Tea")))
        f("daily.txt").writeText("\u0000\u0000\u0000"); val l = s.load()
        assertEquals(example(), l.book); assertNotNull(l.note); assertEquals(1, aside()); assertEquals("and is saved again at once", Loaded(example(), null), s.load())
    }
    @Test fun `a book that was cut off keeps what both have`() {
        val s = Shelf(dir); s.save(example()); val more = example().doing(listOf("add", "250 Tea")); s.save(more)
        f("daily.txt").writeText(write(more).substringBefore("habit\t")); val l = s.load()
        assertEquals(more.entries.toSet(), l.book.entries.toSet()); assertEquals(example().ticks, l.book.ticks); assertNotNull(l.note)
    }
    @Test fun `nothing readable gives an empty book, and both files are kept`() {
        val s = Shelf(dir); s.save(example()); s.save(example()); f("daily.txt").writeText("x"); f("daily.old").writeText("y")
        val l = s.load(); assertEquals(Book(), l.book); assertNotNull(l.note); assertEquals(2, aside())
    }
    @Test fun `stopped while saving`() {
        val s = Shelf(dir); s.save(Book()); s.save(example())
        f("daily.txt").renameTo(f("daily.new")); assertEquals("the new one was already whole", Loaded(example(), null), s.load())
        f("daily.new").delete(); f("daily.txt").delete(); assertEquals(Book(), s.load().book)
    }
}
