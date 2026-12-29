package app.daily.notebook

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import app.daily.notebook.core.Book
import app.daily.notebook.core.groups
import app.daily.notebook.core.isOff
import app.daily.notebook.core.money
import app.daily.notebook.core.rows
import app.daily.notebook.core.spent
import java.time.LocalDate

/** The box on the home screen. */
class Box : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { draw(c); Clock.set(c) }

    override fun onReceive(c: Context, i: Intent) {
        if (i.action != TICK) return super.onReceive(c, i)
        val (of, day, on) = i.data!!.pathSegments; val what = i.data!!.authority!!
        val wait = goAsync()
        // a box that still shows yesterday is only drawn anew: nobody can know which day was meant
        if (day == today().toString()) Keeper.act(c, what, listOf(of, day, on)) else draw(c)
        Copies.then { wait?.finish() }
    }

    companion object {
        private const val TICK = "tick"
        private const val ROW = 44
        private fun name(c: Context) = ComponentName(c, Box::class.java)

        fun isThere(c: Context) = AppWidgetManager.getInstance(c).getAppWidgetIds(name(c)).isNotEmpty()
        fun canOffer(c: Context) = AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported
        fun offer(c: Context) { if (canOffer(c)) AppWidgetManager.getInstance(c).requestPinAppWidget(name(c), null, null) }

        fun draw(c: Context) {
            val m = AppWidgetManager.getInstance(c); val ids = m.getAppWidgetIds(name(c))
            if (ids.isNotEmpty()) m.updateAppWidget(ids, all(c, Keeper.book(c), today()))
        }

        /** One picture for every size that the box can be pulled to. Android takes the largest that fits. */
        fun all(c: Context, b: Book, today: LocalDate) = RemoteViews(
            listOf(90f, 148f, 170f).mapIndexed { i, high -> SizeF(100f, high) to small(c, b, today, i) }.toMap() + (3..8).associate { n -> SizeF(240f, n * ROW + 20f) to wide(c, b, today, n) })

        fun wide(c: Context, b: Book, today: LocalDate, rows: Int) = base(c, b, today, R.layout.box_wide).apply {
            val all = b.rows(today); val fit = if (all.size <= rows) rows else rows - 1
            removeAllViews(R.id.rows)
            for (h in all.take(fit)) addView(R.id.rows, RemoteViews(c.packageName, R.layout.box_row).apply {
                setImageViewResource(R.id.seal, if (h.done) R.drawable.seal_done else R.drawable.seal_open)
                setTextViewText(R.id.name, h.name)
                setTextViewText(R.id.state, h.text); setViewVisibility(R.id.state, if (h.text.isEmpty()) View.GONE else View.VISIBLE); size(c, R.id.state, 13f, 15f)
                // Kurdish and Arabic letters need higher lines: a long name gets two small ones, a short one stays on one
                val high = h.name.any { it in '\u0600'..'\u06FF' }; val long = high && h.name.length > 15; val two = h.text.isNotEmpty()
                if (long || high && two) size(c, R.id.name, 13f, 13f) else size(c, R.id.name, 15f, 18f)
                if (high && !long || two) setInt(R.id.name, "setMaxLines", 1)
                setContentDescription(R.id.row, "${h.name}, ${h.said}")
                setOnClickPendingIntent(R.id.row, h.act?.let { (what, of) -> tick(c, what, of, today, !h.done) } ?: open(c, h.page))
            })
            val more = if (all.isEmpty()) "Add your habits" else if (all.size > fit) "${all.size - fit} more" else null
            if (more != null) addView(R.id.rows, RemoteViews(c.packageName, R.layout.box_more).apply { setTextViewText(R.id.more, more); size(c, R.id.more, 15f, 18f); setOnClickPendingIntent(R.id.more, open(c)) })
        }

        fun small(c: Context, b: Book, today: LocalDate, lines: Int) = base(c, b, today, R.layout.box_small).apply {
            val habits = b.groups(today).flatMap { it.habits }; val count = habits.filter { b.full(it, today) || !b.isOff(it, today) }
            setTextViewText(R.id.count, if (count.isEmpty()) "Day off" else "${count.count { b.full(it, today) }} of ${count.size} ${if (count.size == 1) "habit" else "habits"}"); size(c, R.id.count, 15f, 18f)
            setViewVisibility(R.id.count, if (habits.isEmpty() || lines < 2) View.GONE else View.VISIBLE); setViewVisibility(R.id.label, if (lines < 1) View.GONE else View.VISIBLE)
        }

        private fun base(c: Context, b: Book, today: LocalDate, layout: Int) = RemoteViews(c.packageName, layout).apply {
            setTextViewText(R.id.number, money(b.spent(today)))
            size(c, R.id.label, 15f, 18f)
            setContentDescription(R.id.number, "Spent today: ${money(b.spent(today))} dinar")
            setOnClickPendingIntent(R.id.open, open(c))
            setOnClickPendingIntent(R.id.add, PendingIntent.getActivity(c, 1, Intent(c, AddActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
        }

        /** Follows the text size of the phone as far as there is room. */
        private fun RemoteViews.size(c: Context, id: Int, normal: Float, most: Float) = setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, (normal * c.resources.configuration.fontScale).coerceAtMost(most))

        /** Opens the app, at a place when one is named. The address is only there so that Android keeps the places apart. */
        private fun open(c: Context, page: String? = null) = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java).apply { if (page != null) setData(Uri.Builder().scheme("daily").authority("page").appendPath(page).build()).putExtra(MainActivity.PAGE, page) }, PendingIntent.FLAG_IMMUTABLE)
        /** Carries what is wanted, not "the opposite": two quick taps do the same thing twice. */
        private fun tick(c: Context, what: String, of: String, day: LocalDate, on: Boolean) = PendingIntent.getBroadcast(c, 3,
            Intent(c, Box::class.java).setAction(TICK).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).setData(Uri.Builder().scheme("daily").authority(what).appendPath(of).appendPath("$day").appendPath(if (on) "1" else "0").build()), PendingIntent.FLAG_IMMUTABLE)
    }
}
