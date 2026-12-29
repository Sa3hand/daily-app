package app.daily.notebook.core

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** `note` is told to the person: something was wrong with the file. */
data class Loaded(val book: Book, val note: String?)

/** Keeps the book in one file, and the one before beside it. A file that cannot be read is put aside, never written over. */
class Shelf(private val dir: File) {
    private val file = File(dir, "daily.txt"); private val old = File(dir, "daily.old"); private val new = File(dir, "daily.new")

    @Throws(IOException::class)
    fun save(b: Book) {
        dir.mkdirs()
        FileOutputStream(new).use { it.write(write(b).toByteArray()); it.fd.sync() }
        if (file.exists()) Files.move(file.toPath(), old.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
        Files.move(new.toPath(), file.toPath(), REPLACE_EXISTING, ATOMIC_MOVE)
    }

    fun load(): Loaded {
        val f = found(file); if (f?.complete == true) return Loaded(f.book, null)
        val n = found(new); if (!file.exists() && n?.complete == true) { save(n.book); return Loaded(n.book, null) }      // stopped between the two moves
        val o = found(old)
        if (!file.exists() && !old.exists()) return Loaded(Book(), null)
        val whole = file.exists()
        for (x in listOf(file, old)) if (x.exists() && found(x)?.complete != true) aside(x)
        val b = when { f != null && o != null -> f.book.merge(o.book).first; f != null -> f.book; o != null -> o.book; else -> Book() }
        if (!b.unused) save(b)
        return Loaded(b, if (o != null && !whole) null else if (b.unused) "Your entries could not be read. If you have a copy, bring it back in Settings." else "The last save was damaged. This is what could be read. Please check your newest entries.")
    }

    private fun found(f: File) = if (!f.exists()) null else try { readBook(f.readText()) } catch (e: NotABook) { null } catch (e: IOException) { null }

    private fun aside(f: File) { var n = 1; while (File(dir, "broken-$n.txt").exists()) n++; Files.move(f.toPath(), File(dir, "broken-$n.txt").toPath()) }
}
