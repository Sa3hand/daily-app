package app.daily.notebook

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

val app: Application get() = RuntimeEnvironment.getApplication()
fun dp(n: Int) = (n * app.resources.displayMetrics.density).toInt()

/** Waits until everything in the background is done. */
fun settle() { repeat(2) { val l = CountDownLatch(1); Copies.then { l.countDown() }; check(l.await(20, TimeUnit.SECONDS)); shadowOf(Looper.getMainLooper()).idle() } }

fun View.all(): List<View> = listOf(this) + if (this is ViewGroup) (0 until childCount).flatMap { getChildAt(it).all() } else emptyList()
fun View.texts() = all().filterIsInstance<TextView>().filter { it.visibility == View.VISIBLE }.map { it.text.toString() }.filter { it.isNotEmpty() }

/** Lays a view out at a size in dp and draws it. `high` 0: as high as it wants to be. */
fun picture(v: View, wide: Int, high: Int = 0): Bitmap {
    v.measure(MeasureSpec.makeMeasureSpec(dp(wide), MeasureSpec.EXACTLY), if (high == 0) MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED) else MeasureSpec.makeMeasureSpec(dp(high), MeasureSpec.EXACTLY))
    v.layout(0, 0, v.measuredWidth, v.measuredHeight); shadowOf(Looper.getMainLooper()).idle()
    val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); val c = Canvas(b)
    if (v.clipToOutline) { val o = android.graphics.Outline(); v.outlineProvider.getOutline(v, o); val r = android.graphics.Rect(); if (o.getRect(r)) c.clipPath(android.graphics.Path().apply { addRoundRect(android.graphics.RectF(r), o.radius, o.radius, android.graphics.Path.Direction.CW) }) }
    v.draw(c); return b
}

/** Draws a view as it stands in its window. */
fun picture(v: View): Bitmap = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888).also { v.draw(Canvas(it)) }

/** Pictures under each other in columns, on something like a home screen, in tools/pictures. */
fun sheet(name: String, pictures: List<Pair<String, Bitmap>>, columns: Int = 3) {
    val gap = 24; val label = 36; val rows = pictures.chunked(columns); val w = rows.maxOf { r -> r.sumOf { it.second.width + gap } + gap }; val h = rows.sumOf { r -> r.maxOf { it.second.height } + gap + label } + gap
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b); c.drawColor(Color.rgb(60, 88, 104)); var y = gap
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 24f }
    for (r in rows) { var x = gap; for ((t, p) in r) { c.drawText(t, x.toFloat(), y + 24f, ink); c.drawBitmap(p, x.toFloat(), (y + label).toFloat(), null); x += p.width + gap }; y += r.maxOf { it.second.height } + gap + label }
    File(System.getProperty("daily.pictures")!!, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
}

/** Stands for Android's list of files: remembers what the app asked for, and keeps the files. */
class Files : ContentProvider() {
    val made = ArrayList<ContentValues>(); val foreign = HashSet<String>(); var full = false
    fun file(u: Uri) = File(System.getProperty("java.io.tmpdir")!!, "media-${System.identityHashCode(this)}-${u.lastPathSegment}")
    override fun onCreate() = true
    override fun insert(u: Uri, v: ContentValues?): Uri? { if (full) return null; made += v!!; return Uri.withAppendedPath(u, "${made.size}").also { file(it).createNewFile() } }
    override fun openFile(u: Uri, mode: String): ParcelFileDescriptor {
        if (u.lastPathSegment in foreign) throw SecurityException("not yours")
        if (!file(u).exists()) throw java.io.FileNotFoundException()
        return ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.parseMode(mode))
    }
    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun getType(u: Uri) = "text/plain"
    override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
fun files(): Files = Robolectric.buildContentProvider(Files::class.java).create("media").get()
