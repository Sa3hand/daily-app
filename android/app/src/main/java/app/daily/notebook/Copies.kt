package app.daily.notebook

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import app.daily.notebook.core.NotABook
import app.daily.notebook.core.readBook
import app.daily.notebook.core.write
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

/** The copy in Documents/Daily that stays when the app is deleted, and copies that the person saves or opens by hand. */
object Copies {
    private const val FOLDER = "Documents/Daily/"
    private const val LARGEST = 30_000_000
    private val line = Executors.newSingleThreadExecutor()
    private fun kept(c: Context) = c.getSharedPreferences("copies", Context.MODE_PRIVATE)          // not in Android's backup: the file belongs to this installation

    /** Writes the copy soon, if it is wanted and something is new. */
    fun later(c: Context) { val app = c.applicationContext; line.execute { now(app) } }
    /** After everything that is waiting. */
    fun then(f: () -> Unit) = line.execute(f)

    internal fun now(c: Context): Boolean {
        val b = Keeper.book(c)
        if (!b.settings.copy || b.unused) return false                       // an empty app never writes: there may be an older copy
        val text = write(b); val hash = text.hashCode(); val k = kept(c); val old = k.getString("file", null)?.let(Uri::parse)
        if (old != null && k.getInt("hash", 0) == hash && isThere(c, old)) return true
        val file = if (old != null && put(c, old, text)) old else new(c)?.takeIf { put(c, it, text) } ?: return false
        k.edit().putString("file", "$file").putInt("hash", hash).putString("at", LocalDateTime.now().toString()).commit()
        return true
    }

    /** When the last copy was written, in words. */
    fun last(c: Context): String {
        val at = kept(c).getString("at", null)?.let(LocalDateTime::parse) ?: return ""
        val day = if (at.toLocalDate() == today()) "today" else at.format(DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH))
        return "$day, ${at.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    }

    private fun new(c: Context): Uri? = try {
        c.contentResolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "Daily entries.txt"); put(MediaStore.MediaColumns.MIME_TYPE, "text/plain"); put(MediaStore.MediaColumns.RELATIVE_PATH, FOLDER)
        })
    } catch (e: Exception) { null }                                           // storage not ready, or a file of an app that was deleted is in the way

    private fun isThere(c: Context, u: Uri) = try { c.contentResolver.openFileDescriptor(u, "r")?.use { true } ?: false } catch (e: Exception) { false }

    /** False: the file is gone, or belongs to an installation that was deleted. */
    fun put(c: Context, u: Uri, text: String = write(Keeper.book(c))) = try { c.contentResolver.openOutputStream(u, "wt")?.use { it.write(text.toByteArray()); true } ?: false } catch (e: Exception) { false }

    /** Reads a copy that the person chose and puts back what is missing. Returns what to tell them. */
    fun bringBack(c: Context, u: Uri): String = try {
        val bytes = c.contentResolver.openInputStream(u)?.use { it.readNBytes(LARGEST + 1) } ?: throw IOException()
        if (bytes.size > LARGEST) throw NotABook("This is not a copy of your entries.")
        readBook(bytes.decodeToString()).let { Keeper.bringBack(c, it.book, it.complete) }
    } catch (e: NotABook) { e.message!! } catch (e: Exception) { "This file could not be opened." }
}
