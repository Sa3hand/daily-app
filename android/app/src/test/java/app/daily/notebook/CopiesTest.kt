package app.daily.notebook

import android.net.Uri
import android.provider.MediaStore
import app.daily.notebook.core.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CopiesTest {
    private lateinit var media: Files
    @Before fun start() { Keeper.forget(); media = files() }
    private fun text(n: Int) = media.file(Uri.parse("content://media/x/$n")).readText()
    private fun add(s: String) { assertEquals("", Keeper.act(app, "add", listOf(s))); settle() }

    @Test fun `every change goes into the same file`() {
        assertEquals("", Copies.last(app)); add("5000 lunch"); add("3000 taxi")
        assertEquals(1, media.made.size); assertEquals("Documents/Daily/", media.made[0].getAsString(MediaStore.MediaColumns.RELATIVE_PATH)); assertEquals("Daily entries.txt", media.made[0].getAsString(MediaStore.MediaColumns.DISPLAY_NAME))
        val f = readBook(text(1)); assertTrue(f.complete); assertEquals(Keeper.book(app), f.book); assertTrue(Copies.last(app).startsWith("today, "))
        Keeper.act(app, "delete", listOf(Keeper.book(app).entries[0].id)); settle(); assertEquals("a shorter copy has no old end", 1, readBook(text(1)).book.entries.size)
    }

    @Test fun `an empty app and a switched off copy write nothing`() {
        Keeper.act(app, "set", listOf("remind", "0")); settle(); assertTrue(media.made.isEmpty())
        Keeper.act(app, "set", listOf("copy", "0")); add("5000 lunch"); assertTrue(media.made.isEmpty())
    }

    @Test fun `the file of a deleted installation is never touched`() {
        add("5000 lunch"); media.foreign += "1"; val old = text(1); add("3000 taxi")
        assertEquals(old, text(1)); assertEquals(2, media.made.size); assertEquals(2, readBook(text(2)).book.entries.size)
    }

    @Test fun `a copy that was deleted by hand comes back`() { add("5000 lunch"); media.file(Uri.parse("x/1")).delete(); Copies.later(app); settle(); assertEquals(1, readBook(text(2)).book.entries.size) }

    @Test fun `no room in the shared folder does not disturb`() { media.full = true; add("5000 lunch"); assertEquals(1, Keeper.book(app).entries.size); media.full = false; Copies.later(app); settle(); assertEquals(1, readBook(text(1)).book.entries.size) }

    @Test fun `deleted, installed again, the same habit made again, then the copy`() {
        Keeper.act(app, "addHabit", listOf("Read")); Keeper.act(app, "tick", listOf(Keeper.book(app).habits[0].id, "${today().minusDays(1)}", "1")); add("5000 lunch")
        val copy = Uri.parse("content://media/x/1"); File(app.filesDir, "book").deleteRecursively(); app.getSharedPreferences("copies", 0).edit().clear().commit(); Keeper.forget()
        Keeper.act(app, "addHabit", listOf("read")); Keeper.act(app, "tick", listOf(Keeper.book(app).habits[0].id, "${today()}", "1")); settle(); assertEquals("the old copy is still whole", 1, readBook(text(1)).book.entries.size)
        assertEquals("1 entry and 1 tick brought back.", Copies.bringBack(app, copy)); val b = Keeper.book(app); assertEquals(1, b.habits.size); assertEquals(2, b.streak(b.habits[0], today()))
        assertEquals("Everything in this copy is already here.", Copies.bringBack(app, copy))
    }

    @Test fun `trackers, goals and the planner come back into an empty app just as they were`() {
        val ids = Ids("x"); val full = filled().let { b -> listOf(listOf("addHabit", "Read", "0", "-", "0"), listOf("addTracker", "January", "2027-01-01", "31", "x1"), listOf("addGoal", "Clean Code", "2026-12-20", "20", "320", "pages"), listOf("talk", "2026-12-24", "one\\two\n\nthree")).fold(b) { x, a -> x.act(a[0], a.drop(1), NOW, ids) } }.let { b -> b.act("step", listOf(b.goals[0].id, "2026-12-24", "18"), NOW, Ids()) }
        Keeper.change(app) { full }; settle(); val copy = Uri.parse("content://media/x/1"); assertEquals(full, readBook(text(1)).book)
        File(app.filesDir, "book").deleteRecursively(); app.getSharedPreferences("copies", 0).edit().clear().commit(); Keeper.forget(); assertTrue(Keeper.book(app).unused)
        val said = Copies.bringBack(app, copy); assertTrue(said, said.endsWith("brought back.") && "planner day" in said && "1 goal" in said); assertEquals(full.copy(settings = Keeper.book(app).settings), Keeper.book(app)); assertEquals(true, Keeper.book(app).settings.planner)
    }

    @Test fun `wrong files are told in words`() {
        val u = Uri.parse("content://media/x/9"); assertEquals("This file could not be opened.", Copies.bringBack(app, u))
        media.file(u).writeText("hello"); assertEquals("This is not a copy of your entries.", Copies.bringBack(app, u))
        media.file(u).writeBytes(ByteArray(5000) { it.toByte() }); assertEquals("This is not a copy of your entries.", Copies.bringBack(app, u))
        val whole = write(example()); media.file(u).writeText(whole.dropLast(whole.length / 3)); assertTrue(Copies.bringBack(app, u).endsWith("The end of this copy is missing, this is what could be read.")); assertTrue(Keeper.book(app).entries.isNotEmpty())
    }

    @Test fun `a damaged file is told in the app`() {
        add("5000 lunch"); add("3000 taxi"); File(app.filesDir, "book/daily.txt").let { it.writeText(it.readText().take(300)) }; Keeper.forget()
        assertTrue(Keeper.book(app).entries.isNotEmpty()); assertTrue(Keeper.note!!.contains("damaged"))
    }
}
