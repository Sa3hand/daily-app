package app.daily.notebook

import android.app.PendingIntent
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import app.daily.notebook.core.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoxTest {
    private val day = TODAY
    @Before fun start() { Keeper.forget(); files() }

    /** The test tool records what a tap sends, but does not hand it on. */
    private fun View.tap() { val before = shadowOf(app).broadcastIntents.size; performClick(); settle(); val i = shadowOf(app).broadcastIntents[before]; assertEquals(Box::class.java.name, i.component!!.className); Box().onReceive(app, i); settle() }
    private fun show(r: RemoteViews): View = r.apply(app, FrameLayout(app))
    private fun row(v: View, name: String) = v.all().first { it.id == R.id.row && (it.contentDescription ?: "").startsWith(name) }

    @Test fun `shows what was spent today and the habits`() {
        val v = show(Box.wide(app, example(), day, 4))
        assertEquals(listOf("Today", "12,500", "Add spending", "Read", "Walk", "Water", "Sleep before 12"), v.texts())
        assertEquals("Read, done", row(v, "Read").contentDescription); assertEquals("Water, not done yet", row(v, "Water").contentDescription)
    }

    @Test fun `more habits than rows, and none`() {
        assertEquals(listOf("Read", "Walk", "2 more"), show(Box.wide(app, example(), day, 3)).texts().drop(3))
        
        assertEquals(listOf("Add your habits"), show(Box.wide(app, Book(), day, 4)).texts().drop(3))
        assertEquals(listOf("Today", "0", "Add spending"), show(Box.small(app, Book(), day, 2)).texts())
        val ill = example().doing(listOf("off", "$day", "$day", "1")); assertEquals("what is done anyway counts", "2 of 2 habits", show(Box.small(app, ill, day, 2)).texts()[2]); assertEquals("Day off", show(Box.small(app, ill.copy(ticks = emptySet()), day, 2)).texts()[2]); assertEquals(listOf("Water", "day off"), show(Box.wide(app, ill, day, 4)).texts().drop(5).take(2))
        assertEquals(listOf("Today", "12,500", "2 of 4 habits", "Add spending"), show(Box.small(app, example(), day, 2)).texts())
    }

    @Test fun `a tap saves, and the same tap twice does not undo it`() {
        Keeper.act(app, "addHabit", listOf("Read")); val id = Keeper.book(app).habits[0].id
        val open = show(Box.wide(app, Keeper.book(app), today(), 4)); val r = row(open, "Read")
        r.tap(); assertTrue(Keeper.book(app).done(id, today()))
        r.tap(); assertTrue(Keeper.book(app).done(id, today()))
        Keeper.forget(); assertTrue("it is in the file", Keeper.book(app).done(id, today()))
        row(show(Box.wide(app, Keeper.book(app), today(), 4)), "Read").tap(); assertFalse(Keeper.book(app).done(id, today()))
    }

    @Test fun `a box that still shows yesterday changes nothing`() {
        Keeper.act(app, "addHabit", listOf("Read")); val before = Keeper.book(app)
        row(show(Box.wide(app, before, today().minusDays(1), 4)), "Read").tap()
        assertEquals(before, Keeper.book(app))
    }

    /** A person with everything: two trackers with the same habit, a book, a course and the planner. The words written in the planner are secret. */
    private fun everything() = Ids("x").let { ids -> listOf(listOf("addHabit", "Read", "0", "-", "0"), listOf("addTracker", "December", "2026-12-01", "31", "x1"), listOf("addGoal", "Clean Code", "2026-12-20", "20", "320", "pages"), listOf("addGoal", "Programming course", "2026-12-20", "40", "-", ""),
        listOf("addGoal", "Later", "2027-01-05", "20", "-", ""), listOf("write", "2026-12-25", "FAMILY", "0", "0", "secret line"), listOf("talk", "2026-12-25", "secret talk")).fold(filled()) { b, a -> b.act(a[0], a.drop(1), NOW, ids) } }

    @Test fun `trackers, goals and the planner are in it, each once and in order`() {
        val b = everything(); val v = show(Box.wide(app, b, day, 8))
        assertEquals(listOf("Read", "Mosque", "2 of 5", "Quran, 5 pages", "Clean Code", "22 pages", "Programming course", "Planner", "63 of 200"), v.texts().drop(3))
        assertEquals(listOf("Read, not done yet", "Mosque, 2 of 5", "Quran, 5 pages, not done yet", "Clean Code, 22 pages today", "Programming course, not done yet", "Planner, 63 of 200"), v.all().filter { it.id == R.id.row }.map { it.contentDescription })
        assertEquals(listOf("Read", "Mosque", "2 of 5", "4 more"), show(Box.wide(app, b, day, 3)).texts().drop(3))
        assertEquals("habits only", listOf("Today", "0", "0 of 3 habits", "Add spending"), show(Box.small(app, b, day, 2)).texts())
        val done = listOf(listOf("step", b.goals[0].id, "$day", "22"), listOf("finishGoal", b.goals[1].id, "1"), listOf("set", "planner", "0")).fold(b) { x, a -> x.act(a[0], a.drop(1), NOW, Ids()) }
        assertEquals("done for today, finished, and no planner", listOf("Clean Code"), show(Box.wide(app, done, day, 8)).texts().drop(7)); assertEquals("Clean Code, done for today", row(show(Box.wide(app, done, day, 8)), "Clean Code").contentDescription)
    }

    @Test fun `what was written in the planner is never in the box`() { for (n in 3..8) assertTrue(show(Box.wide(app, everything(), day, n)).all().none { "secret" in "${it.contentDescription} ${(it as? TextView)?.text}" }) }

    @Test fun `a goal without pages is ticked, the others open the app at their place`() {
        Keeper.act(app, "addGoal", listOf("Course", "${today()}", "40", "-", "")); Keeper.act(app, "addGoal", listOf("Book", "${today()}", "20", "320", "pages")); Keeper.act(app, "addHabit", listOf("Mosque", "1")); Keeper.act(app, "startPlanner", listOf("${today()}"))
        fun box() = show(Box.wide(app, Keeper.book(app), today(), 8))
        val course = Keeper.book(app).goals[0].id; val old = row(box(), "Course")
        old.tap(); old.tap(); assertEquals(listOf(Step(course, today(), 1)), Keeper.book(app).steps); row(box(), "Course").tap(); assertTrue(Keeper.book(app).steps.isEmpty())
        val before = Keeper.book(app); while (shadowOf(app).nextStartedActivity != null) Unit
        fun opens(name: String): String? { row(box(), name).performClick(); val i = shadowOf(app).nextStartedActivity; assertEquals(MainActivity::class.java.name, i.component!!.className); return i.getStringExtra(MainActivity.PAGE) }
        assertEquals("today", opens("Mosque")); assertEquals("step/${before.goals[1].id}", opens("Book")); assertEquals("planner", opens("Planner")); assertEquals("each keeps its own place", "today", opens("Mosque")); assertEquals(before, Keeper.book(app))
        val old2 = before.copy(goals = before.goals.map { it.copy(from = today().minusDays(3)) }); assertTrue("not begun yesterday", show(Box.wide(app, before, today().minusDays(1), 8)).texts().none { it == "Course" })
        row(show(Box.wide(app, old2, today().minusDays(1), 8)), "Course").tap(); assertEquals("a box of yesterday changes nothing", before, Keeper.book(app))
    }

    @Test fun `Android takes all sizes in one go`() { val p = android.os.Parcel.obtain(); Box.all(app, example(), day).writeToParcel(p, 0); assertTrue("${p.dataSize()}", p.dataSize() in 1..400_000) }

    private fun many() = Book(habits = listOf("Drink two litres of water before the evening", "خوێندنەوەی کتێب پێش خەوتن", "نووستن", "Walk", "Sleep", "Pray", "Gym", "Tea").mapIndexed { i, n -> Habit("m$i", n, day.minusDays(40), null) },
        ticks = setOf(Tick("m0", day), Tick("m1", day)), entries = listOf(Entry("e", day, 987_654_321, "x", "food", 1)))

    private fun kurdish() = everything().let { b -> b.copy(goals = b.goals.map { if (it.name == "Clean Code") it.copy(name = "کتێبی زمانی ئینگلیزی") else it }.filter { it.from <= day }) }

    @Test fun pictures() {
        fun some(): List<Pair<String, android.graphics.Bitmap>> = listOf(
            "4 x 2" to picture(show(Box.wide(app, example(), day, 4)), 374, 204), "4 x 2, small phone" to picture(show(Box.wide(app, example(), day, 3)), 260, 155), "2 x 2" to picture(show(Box.small(app, example(), day, 2)), 179, 204),
            "long names" to picture(show(Box.wide(app, many(), day, 4)), 374, 204), "narrow" to picture(show(Box.wide(app, many(), day, 4)), 250, 200), "smallest" to picture(show(Box.small(app, many(), day, 1)), 110, 148), "too low" to picture(show(Box.small(app, many(), day, 0)), 110, 126),
            "4 x 3" to picture(show(Box.wide(app, many(), day, 6)), 374, 300), "everything" to picture(show(Box.wide(app, everything(), day, 6)), 374, 300), "everything, narrow" to picture(show(Box.wide(app, everything(), day, 8)), 250, 372), "Kurdish names" to picture(show(Box.wide(app, kurdish(), day, 6)), 374, 300), "nothing yet" to picture(show(Box.wide(app, Book(), day, 4)), 374, 204), "picker" to picture(android.view.LayoutInflater.from(app).inflate(R.layout.box_preview, null), 374, 204))
        sheet("box-light", some()); RuntimeEnvironment.setFontScale(1.5f); sheet("box-large", some())
        RuntimeEnvironment.setFontScale(1f); RuntimeEnvironment.setQualifiers("+night"); sheet("box-dark", some())
    }

    @Test fun `the icon`() {
        val icon = app.getDrawable(R.mipmap.icon) as android.graphics.drawable.AdaptiveIconDrawable; val n = 288
        fun draw(f: (android.graphics.Canvas) -> Unit) = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888).also { f(android.graphics.Canvas(it)) }
        val round = android.graphics.Path().apply { addCircle(n / 2f, n / 2f, n / 2f, android.graphics.Path.Direction.CW) }
        fun android.graphics.drawable.Drawable.over(c: android.graphics.Canvas) { val o = n / 4; setBounds(-o, -o, n + o, n + o); draw(c) }        // the phone cuts the outer part away
        sheet("icon", listOf("icon" to draw { it.clipPath(round); icon.background.over(it); icon.foreground.over(it) }, "in the colours of the phone" to draw { it.clipPath(round); it.drawColor(0xFFCFE6DA.toInt()); icon.monochrome!!.mutate().apply { setTint(0xFF123A34.toInt()) }.over(it) },
            "in the status bar" to draw { app.getDrawable(R.drawable.small)!!.apply { setBounds(100, 100, 188, 188) }.draw(it) }))
    }
}
