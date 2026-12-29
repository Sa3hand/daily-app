package app.daily.notebook.core

import java.math.BigDecimal

/** What stands in one line that the person wrote: "5000 lunch". */
data class Line(val amount: Long?, val word: String)

const val LARGEST = 999_999_999L
private const val LONGEST = 80

private const val THOUSAND = "k|hezar|hazar|هەزار|هزار|الف|ألف"
private const val MILLION = "million|milion|ملیۆن|ملیون|مليون"
private const val DINAR = "iqd|dinars?|دینار|دينار"
private val PHONE = Regex("""(?<!\d)(?:(?:\+|00)964[ -]?|0)\d{3}[ -]?\d{3}[ -]?\d{4}(?!\d)""")
private val NUMBER = Regex("""(?<![\d.,])(?:(\d{1,3}(?:[ ,.]\d{3})+)|(\d+(?:[.,]\d{1,2})?))(?!\d)(?:\s*($THOUSAND|$MILLION)(?!\p{L}))?(?:\s*(?:$DINAR)(?!\p{L}))?""", RegexOption.IGNORE_CASE)

/** Digits of Kurdish and Arabic keyboards become 0 to 9, everything on one line. */
fun plain(text: String) = buildString {
    for (c in text) append(when (c) {
        in '٠'..'٩' -> '0' + (c - '٠'); in '۰'..'۹' -> '0' + (c - '۰')
        '٬' -> ','; '٫' -> '.'; else -> if (c.isWhitespace() || c == '\u00A0' || c.isISOControl()) ' ' else c
    })
}.replace(Regex(" +"), " ").trim()

/** The largest number is the price: "2 pizza 10000". Numbers inside a word ("a4") only count when there is no other, a phone number never. */
fun read(text: String): Line {
    val t = plain(text)
    val phones = PHONE.findAll(t).map { it.range }.toList()
    val found = NUMBER.findAll(t).filter { m -> phones.none { m.range.first in it } }.mapNotNull { m -> value(m)?.let { m to it } }.toList()
    val free = found.filter { (m, _) -> m.range.first == 0 || !t[m.range.first - 1].isLetter() }
    val best = free.ifEmpty { found }.maxByOrNull { it.second }
    val rest = if (best == null) t else t.removeRange(best.first.range).let { r -> val at = best.first.range.first; r.substring(0, at) + " " + r.substring(at) }
    return Line(best?.second, word(rest))
}

private fun value(m: MatchResult): Long? {
    val (whole, part, unit) = m.destructured
    val n = if (whole.isNotEmpty()) BigDecimal(whole.filter { it.isDigit() }) else BigDecimal(part.replace(',', '.'))
    val times = when { unit.isEmpty() -> if (n.stripTrailingZeros().scale() > 0) 1000L else 1L          // there are no parts of a dinar: 2.5 means 2,500
        Regex(MILLION, RegexOption.IGNORE_CASE).matches(unit) -> 1_000_000L; else -> 1000L }
    return n.multiply(BigDecimal(times)).takeIf { it >= BigDecimal.ONE && it <= BigDecimal(LARGEST) }?.toLong()
}

/** A word as it is kept: one line, no loose signs at the ends, not endless. */
fun word(text: String): String {
    val w = plain(text).trim { it in " -–—:،,.;=+" }
    return if (w.codePointCount(0, w.length) <= LONGEST) w else w.substring(0, w.offsetByCodePoints(0, LONGEST)).trim()
}

/** The smallest note is 250 dinar, so 5 most likely means 5,000. */
fun thousands(amount: Long): Long? = if (amount in 1..249) amount * 1000 else null

fun money(amount: Long) = "%,d".format(java.util.Locale.US, amount)

/** One line of the page New: "Book 300 pages 20 days". `name` is without the days, `bare` also without the number. `finish`: clearly something to finish, not something for every day. */
data class Wish(val name: String, val bare: String, val days: Int?, val much: Int?, val unit: String, val finish: Boolean)

private const val COUNT = """(?<![\p{L}\d.,])(\d{1,3}(?:,\d{3})+|\d{1,5})[ \-]*"""
private const val END = """(?!\p{L})"""
private const val EACH = """(?! *(?:(?:a|an|per|each|every|in a|/|لە) *(?:day|week|month|ڕۆژ|هەفتە|مانگ)|daily|weekly|ڕۆژانە))"""
private const val LAST = """(?:(?:(?<!\p{L})(?:in|for|within|over|during|the|next)|بۆ|لە|ماوەی|لەماوەی) +)*(?<!every )(?<!هەموو )"""
private val LENGTH_OF = Regex("""$LAST$COUNT(?:(days?|[ڕر]ۆژ|يوم|یوم|[اأ]يام)|(weeks?|هەفتە|[اأ]سبوع|[اأ]سابيع)|(months?|مانگ|شهر))(?:دا|ی|ێک)?$END$EACH""", RegexOption.IGNORE_CASE)
private val AMOUNT_OF = Regex("""$COUNT(?:(pages?|لاپە[ڕر]ە|پە[ڕر]ە|صفحة|صفحات)|(lessons?|وانە|دەرس|درس|دروس))(?:ی|یی)?$END$EACH""", RegexOption.IGNORE_CASE)
private fun String.without(m: MatchResult) = (take(m.range.first).trimEnd(' ', ',', '،', ';', '-') + " " + drop(m.range.last + 1).trimStart(' ', ',', '،', ';', '-')).trim()

/** The phone understands the line by itself, without the internet. What is not clear stays in the name. */
fun wish(text: String): Wish {
    val t = plain(text); fun n(m: MatchResult) = m.groupValues[1].replace(",", "").toInt()
    val d = LENGTH_OF.find(t); val days = d?.let { n(it) * if (it.groupValues[2].isNotEmpty()) 1 else if (it.groupValues[3].isNotEmpty()) 7 else 30 }?.takeIf { it in 1..366 }
    val name = if (days == null) t else t.without(d); val m = AMOUNT_OF.find(name); val much = m?.let(::n)?.takeIf { it > 0 }; val pages = m != null && m.groupValues[2].isNotEmpty()
    return Wish(word(name), word(if (much == null) name else name.without(m)), days, much, if (much == null) "" else if (pages) "pages" else "lessons", much != null && much >= if (pages) 60 else 10)
}
