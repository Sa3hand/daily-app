package app.daily.notebook

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.webkit.WebView
import android.view.View
import app.daily.notebook.core.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainTest {
    @Before fun start() { Keeper.forget(); files() }
    private fun open(i: Intent = Intent(app, MainActivity::class.java)) = Robolectric.buildActivity(MainActivity::class.java, i).setup().get()
    private fun web(a: MainActivity) = a.window.decorView.all().filterIsInstance<WebView>().single()
    private fun ready(a: MainActivity) = web(a).also { shadowOf(it).webViewClient.onPageFinished(it, "") }
    private fun ask(a: MainActivity, name: String, vararg x: String): Any? { val b = shadowOf(web(a)).getJavascriptInterface("Phone"); return b.javaClass.methods.first { it.name == name }.apply { isAccessible = true }.invoke(b, *x) }

    @Test fun `everything the pages ask for is there`() {
        val a = open(); val used = Regex("""Phone\.(\w+)\(""").findAll(File("src/main/assets/app").listFiles()!!.filter { it.extension == "js" }.joinToString("\n") { it.readText() }).map { it.groupValues[1] }.toSet()
        val there = shadowOf(web(a)).getJavascriptInterface("Phone").javaClass.methods.filter { m -> m.isAnnotationPresent(android.webkit.JavascriptInterface::class.java) }.map { it.name }.toSet()
        assertEquals(there, used); assertEquals("file:///android_asset/app/index.html", shadowOf(web(a)).lastLoadedUrl)
    }

    @Test fun `the page writes, and refusals come back as words`() {
        val a = open(); ready(a); assertEquals("", ask(a, "act", "addHabit", "Read")); assertTrue((ask(a, "act", "addHabit", "read") as String).contains("already"))
        assertTrue((ask(a, "state", "") as String).contains("\"name\":\"Read\"")); assertTrue((ask(a, "about") as String).contains("\"version\":\"0.3.1\""))
        assertFalse("the page draws its own change", (shadowOf(web(a)).lastEvaluatedJavascript ?: "").contains("refresh"))
        Keeper.act(app, "add", listOf("5000 lunch")); settle(); assertEquals("refresh()", shadowOf(web(a)).lastEvaluatedJavascript)
    }

    @Test fun `a tick is felt, and the page knows when the phone has it switched off`() {
        val a = open(); ready(a); val v = shadowOf(web(a)); fun feel(s: String): Int { ask(a, "feel", s); settle(); return v.lastHapticFeedbackPerformed() }
        assertEquals(listOf(HapticFeedbackConstants.CONFIRM, HapticFeedbackConstants.TOGGLE_OFF, HapticFeedbackConstants.SEGMENT_TICK, HapticFeedbackConstants.REJECT), listOf("on", "off", "light", "no").map(::feel))
        val motor = shadowOf(app.getSystemService(VibratorManager::class.java).defaultVibrator); motor.setSupportedPrimitives(listOf(PRIMITIVE_TICK, PRIMITIVE_CLICK, PRIMITIVE_THUD)); feel("day"); assertEquals(listOf(PRIMITIVE_TICK, PRIMITIVE_CLICK), motor.primitiveSegmentsInPrimitiveEffects!!.map { it.id }); feel("end"); assertEquals(3, motor.primitiveSegmentsInPrimitiveEffects!!.size)
        motor.setSupportedPrimitives(emptyList()); feel("light"); assertEquals("a phone without the fine ones", HapticFeedbackConstants.CONFIRM, feel("day"))
        fun said() = Regex("\"feel\":\"(\\w+)\"").find(ask(a, "about") as String)!!.groupValues[1]
        assertEquals("on", said()); Settings.System.putInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0); assertEquals("off", said()); motor.setHasVibrator(false); assertEquals("none", said())
    }

    @Test fun `the page New and the year get their answers`() {
        val a = open(); ready(a); assertEquals("""{"name":"Book 300 pages","bare":"Book","days":20,"much":300,"unit":"pages","finish":true}""", ask(a, "wish", "Book 300 pages 20 days"))
        assertEquals("", ask(a, "act", "start", "${today()}\t30\t\t0\tRead\t0\t-")); settle(); assertEquals("asked for messages after the first one", Manifest.permission.POST_NOTIFICATIONS, shadowOf(a).lastRequestedPermission.requestedPermissions.single())
        val h = Keeper.book(app).habits[0].id; assertTrue((ask(a, "year", h, "${today().year}") as String).contains("\"months\":[[")); assertEquals("", ask(a, "act", "undo", "")); assertTrue("all of it is taken back at once", Keeper.book(app).let { it.habits.isEmpty() && it.trackers.isEmpty() })
    }

    @Test fun `messages are asked for once, after the first habit`() {
        val a = open(); ready(a); assertNull(shadowOf(a).lastRequestedPermission)
        ask(a, "act", "addHabit", "Read"); settle(); assertEquals(Manifest.permission.POST_NOTIFICATIONS, shadowOf(a).lastRequestedPermission.requestedPermissions.single())
        assertNull(shadowOf(open()).lastRequestedPermission)
    }

    @Test fun `a copy is saved and opened with Android's window`() {
        val a = open(); ready(a); val media = files()
        ask(a, "act", "add", "5000 lunch"); ask(a, "save"); settle()
        val s = shadowOf(a).nextStartedActivityForResult; assertEquals(Intent.ACTION_CREATE_DOCUMENT, s.intent.action); assertEquals("Daily entries ${today()}.txt", s.intent.getStringExtra(Intent.EXTRA_TITLE))
        val u = Uri.parse("content://media/x/77"); media.file(u).createNewFile(); shadowOf(a).receiveResult(s.intent, Activity.RESULT_OK, Intent().setData(u))
        assertEquals("""refresh(); say("Copy saved.")""", shadowOf(web(a)).lastEvaluatedJavascript); assertEquals(Keeper.book(app), readBook(media.file(u).readText()).book)
        Keeper.act(app, "delete", listOf(Keeper.book(app).entries[0].id)); ask(a, "open"); settle()
        val o = shadowOf(a).nextStartedActivityForResult; assertEquals(Intent.ACTION_OPEN_DOCUMENT, o.intent.action); shadowOf(a).receiveResult(o.intent, Activity.RESULT_OK, Intent().setData(u))
        assertEquals("""refresh(); say("1 entry brought back.")""", shadowOf(web(a)).lastEvaluatedJavascript); assertEquals(1, Keeper.book(app).entries.size)
    }

    @Test fun `coming back draws again, for example with the box added`() {
        val c = Robolectric.buildActivity(MainActivity::class.java).setup(); ready(c.get()); c.pause().resume(); assertEquals("refresh()", shadowOf(web(c.get())).lastEvaluatedJavascript)
    }

    @Test fun `the box opens the pages at its place, once`() {
        val i = Intent(app, MainActivity::class.java).putExtra(MainActivity.PAGE, "planner"); val a = open(i); ready(a); assertEquals("""go("planner")""", shadowOf(web(a)).lastEvaluatedJavascript)
        val again = Robolectric.buildActivity(MainActivity::class.java, Intent(app, MainActivity::class.java).putExtra(MainActivity.PAGE, "planner").addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).setup().get(); ready(again); assertTrue("from the list of apps it is not asked for again", "go(" !in "${shadowOf(web(again)).lastEvaluatedJavascript}")
        val b = open(Intent(app, MainActivity::class.java).putExtra(MainActivity.PAGE, "step/g1")); ready(b); assertEquals("""stepFor("g1")""", shadowOf(web(b)).lastEvaluatedJavascript)
    }

    @Test fun `a message opens its page`() {
        val a = open(Intent(app, MainActivity::class.java).putExtra(MainActivity.PAGE, "month")); assertEquals(View.INVISIBLE, web(a).visibility); ready(a)
        assertEquals(View.VISIBLE, web(a).visibility); assertEquals("""go("month")""", shadowOf(web(a)).lastEvaluatedJavascript)
    }
}
