package app.daily.notebook

import android.content.Context
import app.daily.notebook.core.Book
import app.daily.notebook.core.Refused
import app.daily.notebook.core.Shelf
import app.daily.notebook.core.act
import app.daily.notebook.core.loose
import app.daily.notebook.core.merge
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.UUID
import java.util.concurrent.CopyOnWriteArraySet

/** Holds the one book for the pages, the box, the entry window and the reminders. Every change is saved before anybody sees it. */
object Keeper {
    private var book: Book? = null
    /** What the person should know about the saved file, until they have read it. */
    var note: String? = null
    /** Called after every change, on any thread. */
    val listeners = CopyOnWriteArraySet<() -> Unit>()

    private fun shelf(c: Context) = Shelf(File(c.filesDir, "book"))

    @Synchronized fun book(c: Context): Book = book ?: shelf(c).load().let { note = it.note; told(it.book) }.also { book = it }

    /** The months before the first use are not news. */
    private fun told(b: Book, always: Boolean = false): Book {
        val before = YearMonth.now().minusMonths(1); val t = b.settings.told
        return if (t == null || always && t < before) b.copy(settings = b.settings.copy(told = before)) else b
    }

    /** The last change, before and after. */
    private var last: Pair<Book, Book>? = null
    /** Takes the last change back, but only while nothing else has changed. */
    fun undo(c: Context) = change(c) { b -> last?.takeIf { it.second === b }?.first ?: throw Refused("Something else was changed since then. This cannot be undone any more.") }

    /** Does what core/Doing.kt lists. Empty when it was saved, otherwise the reason for the person. */
    fun act(c: Context, what: String, args: List<String>): String = if (what == "undo") undo(c) else change(c) { it.act(what, args, LocalDateTime.now()) { UUID.randomUUID().toString().take(13) } }

    fun change(c: Context, f: (Book) -> Book): String {
        synchronized(this) {
            val old = book(c)
            val new = try { f(old) } catch (e: Refused) { return e.message!! }
            if (new == old) return ""
            try { shelf(c).save(new) } catch (e: IOException) { return "It could not be saved. Is the phone full?" }
            book = new; last = old to new
        }
        Box.draw(c); Clock.set(c); Copies.later(c)
        for (l in listeners) l()
        return ""
    }

    /** Puts a copy back. Returns what to tell the person. */
    fun bringBack(c: Context, copy: Book, complete: Boolean): String {
        var entries = 0; val before = book(c)
        val no = change(c) { b -> b.merge(copy).let { (all, n) -> entries = n; told(all, always = true) } }
        if (no.isNotEmpty()) return no
        val now = book(c); val habits = now.habits.size - before.habits.size; val ticks = now.loose().ticks.size - before.loose().ticks.size; val days = now.sheets.size - before.sheets.size; val goals = now.goals.size - before.goals.size
        val back = listOfNotNull(if (entries > 0) many(entries, "entry", "entries") else null, if (habits > 0) many(habits, "habit", "habits") else null, if (habits <= 0 && ticks > 0) many(ticks, "tick", "ticks") else null, if (goals > 0) many(goals, "goal", "goals") else null, if (days > 0) many(days, "planner day", "planner days") else null)
        return (if (back.isEmpty()) (if (now == before) "Everything in this copy is already here." else "What was missing is back.") else "${(back.dropLast(1).joinToString(", ") + (if (back.size > 1) " and " else "") + back.last())} brought back.") + if (complete) "" else " The end of this copy is missing, this is what could be read."
    }

    private fun many(n: Int, one: String, more: String) = "$n ${if (n == 1) one else more}"

    /** For the checks: as if the app was started again. */
    internal fun forget() { book = null; note = null; last = null; listeners.clear() }
}

fun today(): LocalDate = LocalDate.now()
