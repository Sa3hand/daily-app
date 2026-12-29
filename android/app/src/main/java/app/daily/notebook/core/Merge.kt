package app.daily.notebook.core

/** Adds what is missing here. Nothing comes twice and nothing that is here is changed. The number says how many entries came back. */
fun Book.merge(old: Book): Pair<Book, Int> {
    if (unused) return old to old.entries.size
    val copy = old.loose()
    // the same habit or category can have another ID: it was made again after installing again
    val sameHabit = copy.habits.associate { old -> old.id to (habits.firstOrNull { it.id == old.id } ?: habits.firstOrNull { key(it.name) == key(old.name) })?.id }
    val sameCategory = copy.categories.associate { old -> old.id to (categories.firstOrNull { it.id == old.id } ?: categories.firstOrNull { key(it.name) == key(old.name) })?.id }
    val here = entries.mapTo(HashSet()) { it.id }
    val back = copy.entries.filter { it.id !in here }.map { it.copy(category = sameCategory[it.category] ?: it.category) }
    val earlier = copy.habits.groupBy { sameHabit[it.id] }; val was = copy.habits.associate { it.id to it.prayers }; val five = habits.associate { h -> h.id to (h.prayers || h.link == null && earlier[h.id].orEmpty().any { it.prayers }) }       // five prayers say more than once a day
    val sameGoal = copy.goals.associate { old -> old.id to (goals.firstOrNull { it.id == old.id } ?: goals.firstOrNull { key(it.name) == key(old.name) && it.from == old.from && it.days == old.days })?.id }
    val steps = (steps + copy.steps.map { it.copy(goal = sameGoal[it.goal] ?: it.goal) }).distinctBy { it.goal to it.day }
    return copy(
        entries = (entries + back).sortedWith(compareBy({ it.day }, { it.at })),
        habits = habits.map { h -> h.copy(from = minOf(h.from, earlier[h.id]?.minOf { it.from } ?: h.from), prayers = five.getValue(h.id), link = h.link ?: earlier[h.id].orEmpty().firstNotNullOfOrNull { it.link }?.takeIf { l -> (l == Link.MOSQUE) == five.getValue(h.id) && !(l == Link.MOSQUE && settings.sister) && active().none { it.link == l } }) } + copy.habits.filter { sameHabit[it.id] == null },
        ticks = loose().ticks.flatMap { t -> val h = habits.firstOrNull { it.id == t.habit }; t.fit(h?.prayers ?: false, five[t.habit] ?: false) }.toSet() + copy.ticks.flatMap { t -> val id = sameHabit[t.habit] ?: t.habit; t.copy(habit = id).fit(was[t.habit] ?: false, five[id] ?: was[t.habit] ?: false) },
        planners = (planners + copy.planners.filter { p -> planners.none { kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(it, p)) < LENGTH } }).sorted(),
        sheets = (sheets.keys + copy.sheets.keys).associateWith { d -> sheet(d).merge(copy.sheet(d)) },
        settings = if (settings.planner == null) settings.copy(planner = copy.settings.planner, sister = copy.settings.sister) else settings,
        trackers = trackers + copy.trackers.filter { old -> trackers.none { it.id == old.id || key(it.name) == key(old.name) && it.from == old.from && it.days == old.days } }.map { t -> t.copy(habits = t.habits.map { sameHabit[it] ?: it }.distinct(), since = t.since.mapKeys { sameHabit[it.key] ?: it.key }) },
        off = off + copy.off.map { it.copy(habit = sameHabit[it.habit] ?: it.habit) },
        goals = goals.map { g -> g.copy(finished = g.finished ?: copy.goals.firstOrNull { sameGoal[it.id] == g.id }?.finished) } + copy.goals.filter { sameGoal[it.id] == null },
        steps = steps,
        categories = categories + copy.categories.filter { sameCategory[it.id] == null },
        words = copy.words.mapValues { sameCategory[it.value] ?: it.value } + words,
        other = (other + copy.other).distinct(),
    ).join().whole() to back.size
}
