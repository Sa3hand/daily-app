package app.daily.notebook

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.window.OnBackInvokedDispatcher
import app.daily.notebook.core.json
import app.daily.notebook.core.plannerState
import app.daily.notebook.core.state
import app.daily.notebook.core.yearState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/** Shows the pages from assets/app. */
class MainActivity : Activity() {
    private lateinit var web: WebView
    private var ready = false
    private var bars = 0f to 0f
    private var keys = false                            // the keyboard is open
    private var later: String? = null                   // said as soon as the page is there
    @Volatile private var own = false                   // the page itself is changing something, and draws it by itself
    private var tapped = false                          // the person asked for messages with a button

    @SuppressLint("SetJavaScriptEnabled")               // only our own pages, from inside the app; nothing else can be opened in it
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) intent.removeExtra(PAGE)          // Android gives the last tap again: only a new tap opens a place
        window.setDecorFitsSystemWindows(false)
        web = WebView(this).apply {
            setBackgroundColor(getColor(R.color.page))
            visibility = View.INVISIBLE
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.textZoom = settings.textZoom.coerceIn(90, 130)
            isVerticalScrollBarEnabled = false
            addJavascriptInterface(Bridge(), "Phone")
            webViewClient = Client()
        }
        setContentView(FrameLayout(this).apply {
            addView(web, FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            setOnApplyWindowInsetsListener { v, i ->
                val b = i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()); val below = i.getInsets(WindowInsets.Type.ime()).bottom; val d = resources.displayMetrics.density
                v.setPadding(b.left, 0, b.right, below)
                bars = b.top / d to if (below > 0) 0f else b.bottom / d
                keys = below > 0; js("insets(${bars.first}, ${bars.second}, $keys)")
                WindowInsets.CONSUMED
            }
        })
        if (Build.VERSION.SDK_INT >= 33) onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { back() }
        web.loadUrl("file:///android_asset/app/index.html")
    }

    @Deprecated("Only for phones before Android 13") override fun onBackPressed() = back()
    private fun back() { if (ready) web.evaluateJavascript("goBack()") { if (it != "true") moveTaskToBack(true) } else moveTaskToBack(true) }

    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); openPage() }
    private fun openPage() { val page = intent.getStringExtra(PAGE) ?: return; if (!ready) return; intent.removeExtra(PAGE); js(if (page.startsWith("step/")) "stepFor(${json(page.drop(5))})" else "go(${json(page)})") }

    override fun onStart() { super.onStart(); Keeper.listeners += refresh; web.onResume(); Clock.hide(this); Clock.set(this); Copies.later(this) }
    override fun onPause() { js("flush()"); super.onPause() }               // what was just written is saved, also when the app is swept away now
    override fun onStop() { Keeper.listeners -= refresh; web.onPause(); super.onStop() }
    override fun onResume() { super.onResume(); js("refresh()"); askOnce() }
    override fun onDestroy() { web.destroy(); super.onDestroy() }

    private val refresh: () -> Unit = { if (!own) runOnUiThread { js("refresh()") } }
    private fun js(code: String) { if (ready) web.evaluateJavascript(code, null) }
    private fun say(text: String) { if (ready) js("refresh(); say(${json(text)})") else later = text }

    // ---------- messages: asked for once, when there is something to remind of ----------
    private fun allowed() = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    private fun askOnce() {
        val kept = getSharedPreferences("asked", MODE_PRIVATE)
        if (Build.VERSION.SDK_INT < 33 || kept.getBoolean("messages", false) || Keeper.book(this).unused || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        kept.edit().putBoolean("messages", true).apply()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), MESSAGES)
    }
    private fun messages() { if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { tapped = true; requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), MESSAGES) } else messageSettings() }
    private fun messageSettings() = startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))

    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, names, results)
        if (code != MESSAGES) return
        // refused twice: Android does not ask any more, only its settings can change it
        if (tapped && !allowed() && Build.VERSION.SDK_INT >= 33 && !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) messageSettings()
        tapped = false; js("refresh()")
    }

    // ---------- copies by hand, with Android's own window for files ----------
    @Suppress("DEPRECATION")
    private fun files(action: String, code: Int, more: Intent.() -> Unit = {}) = try {
        startActivityForResult(Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("text/plain").putExtra(DocumentsContract.EXTRA_INITIAL_URI, Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments%2FDaily")).apply(more), code)
    } catch (e: ActivityNotFoundException) { say("This phone has no window for files.") }

    @Deprecated("The replacement needs AndroidX")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        val file = data?.data; if (result != RESULT_OK || file == null) return
        if (code == SAVE) say(if (Copies.put(this, file)) "Copy saved." else "The copy could not be saved there. Choose another place.")
        if (code == OPEN) say(Copies.bringBack(this, file))
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest) = true          // there is nowhere to go
        override fun onPageFinished(v: WebView, url: String?) {
            if (ready) return
            ready = true; js("insets(${bars.first}, ${bars.second}, $keys)"); v.visibility = View.VISIBLE
            openPage(); later?.let { say(it) }; later = null
        }
        override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { recreate(); return true }
    }

    /** What the pages can ask for: Phone in app.js. It is called on another thread. */
    private inner class Bridge {
        @JavascriptInterface fun state(month: String) = state(Keeper.book(this@MainActivity), if (month.isEmpty()) YearMonth.now() else YearMonth.parse(month), LocalDateTime.now())
        @JavascriptInterface fun act(what: String, args: String): String {
            own = true
            return try { Keeper.act(this@MainActivity, what, args.split('\t')) } finally { own = false; if (what in listOf("start", "addHabit", "addTracker", "addGoal", "startPlanner")) runOnUiThread { askOnce() } }
        }
        @JavascriptInterface fun planner(day: String) = plannerState(Keeper.book(this@MainActivity), if (day.isEmpty()) today() else LocalDate.parse(day), LocalDateTime.now())
        @JavascriptInterface fun year(habit: String, year: String) = yearState(Keeper.book(this@MainActivity), habit, year.toInt(), LocalDateTime.now())
        @JavascriptInterface fun wish(text: String) = with(app.daily.notebook.core.wish(text)) { json(mapOf("name" to name, "bare" to bare, "days" to days, "much" to much, "unit" to unit, "finish" to finish)) }
        @JavascriptInterface fun feel(what: String) = runOnUiThread { Feel.play(web, what) }
        @JavascriptInterface fun about() = json(mapOf("version" to BuildConfig.VERSION_NAME, "box" to Box.isThere(this@MainActivity), "canPin" to Box.canOffer(this@MainActivity), "messages" to if (allowed()) "on" else "off", "feel" to Feel.state(this@MainActivity), "copied" to Copies.last(this@MainActivity), "note" to Keeper.note))
        @JavascriptInterface fun seen() { Keeper.note = null }
        @JavascriptInterface fun add() = runOnUiThread { startActivity(Intent(this@MainActivity, AddActivity::class.java)) }
        @JavascriptInterface fun pin() = runOnUiThread { Box.offer(this@MainActivity) }
        @JavascriptInterface fun messages() = runOnUiThread { this@MainActivity.messages() }
        @JavascriptInterface fun save() = runOnUiThread { files(Intent.ACTION_CREATE_DOCUMENT, SAVE) { putExtra(Intent.EXTRA_TITLE, "Daily entries ${today()}.txt") } }
        @JavascriptInterface fun open() = runOnUiThread { files(Intent.ACTION_OPEN_DOCUMENT, OPEN) }
    }

    companion object { const val PAGE = "page"; private const val MESSAGES = 1; private const val SAVE = 2; private const val OPEN = 3 }
}
