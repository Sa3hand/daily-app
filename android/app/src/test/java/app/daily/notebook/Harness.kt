package app.daily.notebook

import app.daily.notebook.core.*
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.Executors

/** The pages with the real counting behind them, for a browser on this computer: http://127.0.0.1:PORT/NAME/BOOK/index.html. Every NAME has a book of its own. Books: example, empty, long. */
fun main(args: Array<String>) {
    val assets = File(args[1]); val today = LocalDate.of(2026, 12, 25); val now = today.atTime(9, 41)
    val books = java.util.concurrent.ConcurrentHashMap<String, Book>(); val before = java.util.concurrent.ConcurrentHashMap<String, Book>(); var n = 0
    /** Every book has its own today. */
    fun at(kind: String) = when (kind) { "january", "old" -> LocalDate.of(2027, 1, 15).atTime(9, 41); "over" -> LocalDate.of(2027, 2, 3).atTime(9, 41); "paper" -> LocalDate.of(2027, 1, 10).atTime(9, 41); "ended" -> LocalDate.of(2027, 1, 13).atTime(9, 41); else -> now }
    fun start(kind: String): Book = when (kind) {
        "empty" -> Book()
        "long" -> example().let { b ->
            val names = listOf("Drink two litres of water before the evening prayer", "خوێندنەوەی کتێب پێش خەوتن بۆ ماوەی بیست خولەک", "Supercalifragilisticexpialidocious", "Walk", "Sleep before 12", "نووستن")
            b.copy(entries = b.entries + (1..40).map { Entry("l$it", today.minusDays(it % 9L), 999_999_999L / it, if (it % 2 == 0) "نانی نیوەڕۆ لەگەڵ هاوڕێکانم لە چێشتخانەیەکی نوێی ناو بازاڕ" else "Birthday present for a friend, with wrapping paper and a card", if (it % 5 == 0) "own" else "food", it.toLong()) },
                categories = b.categories + Category("own", "Presents for the whole family and friends"), habits = names.mapIndexed { i, s -> Habit("h$i", s, if (i == 5) today.minusDays(3) else LocalDate.of(2026, 10, 1), null) })
        }
        "paper" -> Book().act("startPlanner", listOf("2026-12-12"), at(kind)) { "x" }
        "planner", "ended" -> filled()
        "fresh" -> filled().let { b -> b.copy(settings = Settings(), planners = emptyList(), sheets = emptyMap(), habits = listOf(Habit("m", "Going to mosque", today.minusDays(9), null), Habit("q", "Quran", today.minusDays(9), null), Habit("w", "Walk", today.minusDays(9), null)), ticks = (1L..5).map { Tick("m", today.minusDays(it)) }.toSet()) }
        "january" -> neutral(at(kind).toLocalDate(), true)
        "over" -> neutral(LocalDate.of(2027, 1, 15), true)
        "old" -> neutral(LocalDate.of(2027, 1, 15), true).let { b -> b.copy(settings = b.settings.copy(planner = null), planners = emptyList(), sheets = emptyMap()) }
        else -> example().copy(settings = Settings(planner = false))
    }
    val phone = """window.said=[];window.felt=[];(()=>{const ask=(p,b)=>{const r=new XMLHttpRequest();r.open(b===undefined?'GET':'POST',p,false);r.send(b);return r.responseText};const say=x=>()=>{said.push(x)};
        window.PHONE={version:'0.3.1',box:false,canPin:true,messages:'on',feel:'on',copied:'today, 09:30',note:null};
        window.Phone={state:m=>ask('state?'+m),act:(n,a)=>ask('act?'+n,a),planner:d=>ask('planner?'+d),year:(h,y)=>ask('year?'+h+'/'+y),wish:t=>ask('wish',t),feel:x=>{felt.push(x)},about:()=>JSON.stringify(PHONE),add:say('add'),pin:say('pin'),save:say('save'),open:say('open'),messages:say('messages'),seen:()=>{PHONE.note=null}};})();"""
    val pool = Executors.newFixedThreadPool(8); val door = ServerSocket(args[0].toInt(), 50, InetAddress.getByName("127.0.0.1"))
    println("ready")
    while (true) { val s = door.accept(); pool.execute { s.use { try { serve(it) { path, q, body ->
        val (name, kind, file) = path.trim('/').split('/').let { Triple(it.getOrElse(0) { "" }, it.getOrElse(1) { "" }, it.getOrElse(2) { "" }) }
        when (file) {
            "state" -> "text/plain" to state(books.getOrPut("$name/$kind") { start(kind) }, if (q.isEmpty()) YearMonth.from(at(kind)) else YearMonth.parse(q), at(kind))
            "act" -> "text/plain" to try { synchronized(books) { val k = "$name/$kind"; val old = books.getValue(k); books[k] = if (q == "undo") before.getValue(k) else old.act(q, body.split('\t'), at(kind)) { "new${++n}" }; before[k] = old }; "" } catch (e: Refused) { e.message!! }
            "planner" -> "text/plain" to plannerState(books.getOrPut("$name/$kind") { start(kind) }, if (q.isEmpty()) at(kind).toLocalDate() else LocalDate.parse(q), at(kind))
            "year" -> "text/plain" to q.split('/').let { (h, y) -> yearState(books.getValue("$name/$kind"), h, y.toInt(), at(kind)) }
            "wish" -> "text/plain" to with(wish(body)) { json(mapOf("name" to this.name, "bare" to bare, "days" to days, "much" to much, "unit" to unit, "finish" to finish)) }
            "phone.js" -> "text/javascript" to phone
            "index.html" -> { books["$name/$kind"] = start(kind); "text/html" to File(assets, file).readText().replace("<script src=\"patterns.js\">", "<script src=\"phone.js\"></script><script src=\"patterns.js\">") }
            "app.css" -> "text/css" to File(assets, file).readText() + FONTS
            "arabic.ttf" -> "font/ttf" to File(assets, file).readBytes()
            in FONT -> "font/ttf" to File(args[2], file).readBytes()
            else -> (if (file.endsWith("css")) "text/css" else "text/javascript") to File(assets, File(file).name).let { if (it.isFile) it.readText() else "" }
        }
    } } catch (e: Exception) { e.printStackTrace() } } } }
}

/** The book of the drawings of 0.2: January and Exam weeks, a book, a course, the planner from 12 December. */
fun neutral(day: LocalDate, planner: Boolean): Book {
    val ids = Ids(); var b = Book(settings = Settings(planner = planner)); fun doing(vararg s: List<String>) { b = s.fold(b) { x, a -> x.act(a[0], a.drop(1), day.atTime(9, 41), ids) } }
    if (planner) doing(listOf("startPlanner", "2026-12-12"), listOf("startPlanner", "2027-01-11"))
    doing(listOf("addHabit", "Mosque", "1", if (planner) "MOSQUE" else "-", "0"), listOf("addHabit", "Quran, 5 pages", "0", if (planner) "READ" else "-", "0"), listOf("addHabit", "Read a book", "0", "-", "0"), listOf("addHabit", "Sleep early", "0", "-", "0"), listOf("addHabit", "Walk", "0", "-", "1"))
    val h = b.habits.map { it.id }
    doing(listOf("addTracker", "December", "2026-12-01", "31", "${h[0]},${h[2]}"), listOf("addTracker", "January", "2027-01-01", "31", "${h[0]},${h[1]},${h[2]}"), listOf("addTracker", "Exam weeks", "2027-01-13", "14", "${h[0]},${h[3]}"),
        listOf("addGoal", "Book", "2027-01-07", "20", "300", "pages"), listOf("addGoal", "Programming course", "2027-01-12", "40", "-", "")); doing(listOf("closeTracker", b.trackers[0].id))
    for (i in 0L..14) { val d = day.minusDays(14 - i); for (p in 0..4) if (i < 13 && (i * 3 + p) % 8 != 0L || i == 13L && p < 4 || i == 14L && p < 2) doing(listOf("tick", h[0], "$d", "1", "$p")); if (i != 3L && i != 9L) doing(listOf("tick", h[1], "$d", "1")); if (i % 5 != 1L && i % 7 != 5L && i < 13) doing(listOf("tick", h[2], "$d", "1")); if (i % 2 == 0L) doing(listOf("tick", h[4], "$d", "1")) }
    doing(listOf("tick", h[3], "2027-01-13", "1"), listOf("step", b.goals[0].id, "2027-01-10", "80"), listOf("step", b.goals[0].id, "2027-01-14", "40")); for (d in 12..14) doing(listOf("step", b.goals[1].id, "2027-01-$d", "1"))
    if (planner) for (i in 0L..33) { val d = "${LocalDate.of(2026, 12, 12).plusDays(i)}"; for (p in 0..4) for (s in 1..2) doing(listOf("star", d, "$p", "$s", if ((i + p + s) % 6 == 0L) "1" else "2")); for ((p, n) in listOf("STUDY" to 60, "LEARN" to 10, "FAMILY" to 30, "PEOPLE" to 30, "WRONG" to 40, "OWN" to 30, "THANKS" to 10)) if ((i + n) % 7 != 0L) doing(listOf("points", d, p, "$n")) }
    if (planner) doing(listOf("write", "2027-01-14", "WRONG", "0", "0", "درەنگ نووستن"), listOf("write", "$day", "OWN", "0", "1", "پێداچوونەوەی وانەکان"), listOf("write", "$day", "OWN", "1", "0", "ڕێکخستنی ژوورەکەم"), listOf("write", "$day", "FAMILY", "0", "0", "یارمەتیدانی دایکم"), listOf("star", "$day", "0", "1", "2"), listOf("star", "$day", "0", "2", "1"), listOf("points", "$day", "STUDY", "60"))
    return b.copy(entries = listOf(Entry("e1", day.minusDays(3), 174750, "Market", "groceries", 1), Entry("e2", day, 5000, "Lunch", "food", 2), Entry("e3", day, 7500, "Taxi", "transport", 3)))
}

/** The planner on 25 December, day 14: days 3 and 13 are still empty, today is half done. */
fun filled(): Book {
    val ids = Ids(); val now = LocalDate.of(2026, 12, 25).atTime(9, 41); var b = Book(settings = Settings(planner = true)); fun doing(vararg a: String) { b = b.act(a[0], a.drop(1), now, ids) }
    doing("startPlanner", "2026-12-12"); doing("addHabit", "Mosque", "1", "MOSQUE", "1"); doing("addHabit", "Quran, 5 pages", "0", "READ", "1")
    for (i in 0..13) { if (i == 2 || i == 12) continue; val d = "2026-12-${12 + i}"
        for (p in 0..(if (i == 13) 1 else 4)) for (s in 0..2) doing("star", d, "$p", "$s", if ((i + p + s) % 6 == 0) "1" else "2")
        for ((p, n) in listOf("STUDY" to 60, "LEARN" to 10, "READ" to 10, "FAMILY" to 30, "PEOPLE" to 30, "WRONG" to 40, "OWN" to 30, "THANKS" to 10)) if (i < 13 && (i + n) % 7 != 0) doing("points", d, p, "$n") }
    val t = "2026-12-25"; doing("points", t, "STUDY", "60"); doing("points", t, "READ", "6"); doing("write", "2026-12-23", "WRONG", "0", "0", "درەنگ نووستن"); doing("write", t, "FAMILY", "0", "0", "یارمەتیدانی دایکم"); doing("write", t, "OWN", "0", "1", "پێداچوونەوەی وانەکان"); doing("write", t, "OWN", "1", "0", "ڕێکخستنی ژوورەکەم"); doing("talk", t, "خودایە، سوپاس بۆ ئەمڕۆ.\nیارمەتیم بدە.")
    return b
}

/** The phone's own letters, from the test tool: otherwise this computer would show others. */
private val FONT = mapOf("Roboto-Regular.ttf" to ("Roboto" to "400"), "Roboto-Medium.ttf" to ("Roboto" to "500"), "Roboto-Bold.ttf" to ("Roboto" to "700"), "RobotoCondensed-Bold.ttf" to ("sans-serif-condensed" to "700 900"),
    "NotoNaskhArabicUI-Regular.ttf" to ("sans-serif" to "400"), "NotoNaskhArabicUI-Bold.ttf" to ("sans-serif" to "700"))
private val FONTS = FONT.map { (f, n) -> "\n@font-face { font-family: '${n.first}'; font-weight: ${n.second}; src: url($f); }" }.joinToString("")

/** Just enough of a web server for one browser on this computer. */
private fun serve(s: Socket, answer: (String, String, String) -> Pair<String, Any>) {
    val i = s.getInputStream().buffered(); fun line(): String { val b = java.io.ByteArrayOutputStream(); while (true) { val c = i.read(); if (c < 0 || c == 10) break; if (c != 13) b.write(c) }; return b.toString("UTF-8") }
    val first = line().split(' '); if (first.size < 2) return; var length = 0
    while (true) { val h = line(); if (h.isEmpty()) break; if (h.startsWith("content-length:", true)) length = h.substringAfter(':').trim().toInt() }
    val body = i.readNBytes(length).decodeToString(); val u = java.net.URI(first[1])
    val (type, text) = answer(u.path, u.query.orEmpty(), body); val out = text as? ByteArray ?: (text as String).toByteArray()
    s.getOutputStream().apply { write("HTTP/1.1 200 OK\r\nContent-Type: $type; charset=utf-8\r\nContent-Length: ${out.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n".toByteArray()); write(out); flush() }
}
