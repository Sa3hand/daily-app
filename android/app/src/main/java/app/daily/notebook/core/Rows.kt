package app.daily.notebook.core

import java.time.LocalDate

/** One row of the box on the home screen. `act`: what a tap does at once (tick or step, and of what). Without it only the app can ask which prayer or how many pages: the tap opens `page`. */
data class Row(val name: String, val done: Boolean, val text: String, val said: String, val act: Pair<String, String>?, val page: String)

private const val FULL = 400
private fun half(n: Int) = if (n % 2 == 0) "${n / 2}" else "${n / 2}.5"
private fun units(n: Int, unit: String) = "$n ${if (n == 1) unit.removeSuffix("s") else unit}".trim()

/** Goals that are not finished and have begun, also when their time is over. */
fun Book.goalsNow(day: LocalDate) = goals.filter { it.finished == null && it.from <= day }
fun Book.plannerNow(day: LocalDate) = settings.planner == true && plannerOf(day) != null

/** Everything there is to do on a day, in the order of the page Today: habits, goals, the planner. */
fun Book.rows(day: LocalDate): List<Row> = groups(day).flatMap { it.habits }.map { h ->
    val n = count(h, day)
    if (n < h.parts && isOff(h, day)) Row(h.name, false, "day off", "day off", if (h.parts > 1) null else "tick" to h.id, "today") else if (h.parts > 1) Row(h.name, n == h.parts, "$n of ${h.parts}", "$n of ${h.parts}", null, "today") else Row(h.name, n > 0, "", if (n > 0) "done" else "not done yet", "tick" to h.id, "today")
} + goalsNow(day).map { g ->
    val need = need(g, day); val worked = steps.any { it.goal == g.id && it.day == day }
    if (g.total == null) Row(g.name, worked, "", if (worked) "done" else "not done yet", "step" to g.id, "today")
    else Row(g.name, need == 0, if (need == 0) "" else units(need, g.unit), if (need == 0) "done for today" else "${units(need, g.unit)} today", null, "step/${g.id}")
} + if (plannerNow(day)) listOf(sheet(day).sum.let { "${half(it)} of 200".let { t -> Row("Planner", sheet(day).sum == FULL, t, t, null, "planner") } }) else emptyList()
