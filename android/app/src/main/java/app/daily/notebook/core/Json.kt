package app.daily.notebook.core

/** Maps, lists, texts, numbers and yes or no, as JSON for the pages. */
fun json(v: Any?): String = when (v) {
    null -> "null"
    is Map<*, *> -> v.entries.joinToString(",", "{", "}") { json(it.key.toString()) + ":" + json(it.value) }
    is Iterable<*> -> v.joinToString(",", "[", "]") { json(it) }
    is Boolean, is Number -> v.toString()
    else -> buildString { append('"'); for (c in v.toString()) when { c == '"' || c == '\\' -> append('\\').append(c); c < ' ' || c == '\u2028' || c == '\u2029' || c == '<' -> append("\\u%04x".format(c.code)); else -> append(c) }; append('"') }
}
