'use strict';
// Habits, trackers and goals. A habit is there once: one tick counts in every tracker, and in the planner when it is linked to it.
const PRAYERS = ['Fajr', 'Dhuhr', 'Asr', 'Maghrib', 'Isha'], LENGTHS = [7, 14, 20, 30, 40, 60], MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const LINKS = { MOSQUE: 'First star, the mosque', FAJR: 'Second star of Fajr, on time', LEARN: '2 lines of Quran by heart', READ: '5 pages of Quran', STUDY: 'Study of the lessons' };
const habit = id => S.habits.find(h => h.id === id), tracker = id => S.trackers.find(t => t.id === id), goal = id => S.goals.find(g => g.id === id);
const bits = n => n > 0 ? [1, 2, 4, 8, 16].filter(b => n & b).length : 0;
const plus = (d, n) => new Date(Date.parse(d) + n * 864e5).toISOString().slice(0, 10), between = (a, b) => (Date.parse(b) - Date.parse(a)) / 864e5;
/** From the box: the book is asked for at once, without looking for it on the page. */
function stepFor(id) { go('today'); const g = goal(id); if (g && !g.finished) DO.step(id); }
const many = (n, one) => `${n} ${one}${n === 1 ? '' : 's'}`, unit = (n, u) => `${n} ${n === 1 ? u.replace(/s$/, '') : u}`;
const until = d => long(d) + (d.slice(0, 4) === S.today.slice(0, 4) ? '' : ' ' + d.slice(0, 4));

// ---------- on Today ----------
const also = a => a && html`<span class="soft small">, also in ${a}</span>`;
/** Under a habit that runs alone: how far it is. Under one that does not count today: that. */
const below = (h, t) => (t || h.off && !S.off && !h.done) && html`<span class="soft small below">${[t && `day ${t.number} of ${t.days}`, h.off && !S.off && !h.done && 'does not count today'].filter(Boolean).join(', ')}</span>`;
const once = (h, a, t) => html`<button class="habit ${h.done && 'on'} ${stamped === h.id && 'stamp'}" role="checkbox" aria-checked="${yes(h.done)}" data-tick="${h.id}">${seal}<span class="words"><bdi>${h.name}</bdi>${also(a)}${below(h, t)}</span></button>`;
const five = (h, a, t) => html`<div class="five"><div class="row"><span class="grow words"><bdi>${h.name}</bdi>${also(a)}${below(h, t)}</span><b class="num">${h.count} of 5</b></div>
  <div class="parts" role="group" aria-label="${h.name}">${PRAYERS.map((n, i) => html`<button class="${h.marks[i] && 'on'} ${stamped === h.id + ':' + i && 'stamp'}" role="checkbox" aria-checked="${yes(h.marks[i])}" data-tick="${h.id}:${i}">${seal}${n}</button>`)}</div></div>`;
/** The trackers, and then together what runs alone or every day. */
const groups = () => { const list = g => g.habits.map(x => [habit(x.id), x.also, g.solo && g]), trackers = S.groups.filter(g => g.tracker && !g.solo), alone = S.groups.filter(g => g.solo || !g.tracker).flatMap(list); return [...trackers.map(g => [g, list(g)]), ...(alone.length ? [[null, alone]] : [])].map(([g, all]) => { const single = all.filter(([h]) => h.parts === 1); return html`
  <div class="where"><h2>${g ? html`<button class="words" data-go="tracker/${g.tracker}"><bdi>${g.name}</bdi></button>` : 'Every day'}</h2>${g && html`<span class="soft">day ${g.number} of ${g.days}</span>`}</div>
  ${all.filter(([h]) => h.parts > 1).map(x => five(...x))}${single.length > 0 && html`<div class="seals">${single.map(x => once(...x))}</div>`}`; }); };
const overCards = () => S.trackers.filter(t => t.is === 'over' && !t.closed).map(t => html`<div class="tell"><b class="words"><bdi>${t.name}</bdi> is over</b>
  ${t.habits.map(h => html`<div class="row"><span class="grow words" dir="auto">${t.solo ? 'Done' : h.name}</span><b class="num">${h.done} of ${h.of}</b></div>`)}
  <div class="row"><button class="other" data-do="again:${t.id}">Start the next one</button><button class="link" data-do="closeTracker:${t.id}">Not now</button></div></div>`);
const goalNews = g => g.finished ? 'Finished' : g.over ? `${many(g.over, 'day')} over` : g.need ? `${unit(g.need, g.unit)} today` : 'Done for today';
const goalSteps = g => html`<div class="row links"><button class="link" data-do="moreDays:${g.id}">More days</button><button class="link" data-do="finish:${g.id}">Finish it</button></div>`;
const goalsToday = () => { const all = S.goals.filter(g => g.is === 'now' || g.finished === S.today); return all.length > 0 && html`<h2>To finish</h2>${all.map(g => html`${g.total
  ? html`<button class="goal" ${g.finished ? html`data-go="goal/${g.id}"` : html`data-do="step:${g.id}"`}><span class="row"><b class="grow name words" dir="auto">${g.name}</b><b class="do">${goalNews(g)}</b></span><span class="bar"><i style="width:${Math.min(100, 100 * g.read / g.total)}%"></i></span><span class="soft small">${g.read} of ${unit(g.total, g.unit)}${!g.over && `, day ${g.number} of ${g.days}`}</span></button>`
  : g.finished ? html`<button class="goal" data-go="goal/${g.id}"><span class="row"><b class="grow name words" dir="auto">${g.name}</b><b class="do">Finished</b></span></button>`
  : html`<button class="habit wide ${g.today && 'on'} ${stamped === g.id && 'stamp'}" role="checkbox" aria-checked="${yes(g.today)}" data-do="worked:${g.id}">${seal}<span class="words"><bdi>${g.name}</bdi><span class="soft small below">${g.over ? `${many(g.over, 'day')} over` : `day ${g.number} of ${g.days}, ${g.today ? 'worked on it today' : 'tap when you worked on it'}`}</span></span></button>`}
  ${g.over > 0 && !g.finished && goalSteps(g)}`)}`; };

// ---------- pictures of days ----------
/** 32 in the marks: the day does not count. */
const isOff = m => m > 0 && !!(m & 32);
const dot = (m, parts) => { const n = bits(m); return isOff(m) && !n ? html`<i class="o"></i>` : m < 0 ? html`<i></i>` : n >= parts ? html`<i class="y"></i>` : n ? html`<i class="h" style="--p:${100 * n / parts}%"></i>` : html`<i class="n"></i>`; };
const scoreLine = (h, days, alone) => html`<span class="line">${!alone && html`<span class="row"><span class="grow words" dir="auto">${h.name}</span><b class="num">${h.done} of ${h.of}</b></span>`}${days <= 40 ? html`<span class="strip" aria-hidden="true">${h.marks.map(m => dot(m, h.parts))}</span>` : html`<span class="bar done"><i style="width:${h.of ? 100 * h.done / h.of : 0}%"></i></span>`}</span>`;
const cardDays = t => html`<span class="soft">${t.is === 'now' ? `day ${t.number} of ${t.days}` : `from ${t.fromText}`}</span>`;
const card = t => html`<button class="card" data-go="tracker/${t.id}"><span class="row"><span class="grow title words" dir="auto">${t.name}</span>${t.solo && t.is === 'now' ? html`<b class="num">${t.habits[0].done} of ${t.habits[0].of}</b>` : cardDays(t)}</span>${t.solo && t.is === 'now' && html`<span class="small">${cardDays(t)}</span>`}${t.habits.map(h => scoreLine(h, t.days, t.solo))}</button>`;
/** What a tap on a day means. */
const tapMeans = () => html`<p class="soft" style="margin-top:14px">A tap on a day marks it as</p><div class="chips" style="margin-top:8px"><button class="chip" aria-pressed="${yes(tapping === 'done')}" data-do="tapping:done">Done</button><button class="chip" aria-pressed="${yes(tapping === 'off')}" data-do="tapping:off">Does not count</button></div>`;
/** Days to tap. `days`: day, is (which parts, 32 does not count, -1 not there), text. */
const grid = (days, parts, of, off) => html`<div class="days" data-of="${of}">${[0, 1, 2, 3, 4, 5, 6].map(n => html`<span aria-hidden="true">${weekday(plus(days[0].day, n))}</span>`)}${days.map((d, i) => { const n = bits(d.is), all = n >= parts, no = isOff(d.is) && !n; return html`<button class="${all && 'on'} ${no && 'off'} ${stamped === d.day && 'stamp'}" ${off || d.day > S.today && tapping !== 'off' ? 'disabled' : ''} role="checkbox" aria-checked="${all ? 'true' : n ? 'mixed' : 'false'}" aria-label="${d.text || long(d.day)}${parts > 1 && `, ${n} of ${parts}`}${isOff(d.is) && ', does not count'}" data-day="${d.day}" data-bits="${Math.max(0, d.is)}">${n && !all ? html`<span class="pie" style="--p:${100 * n / parts}%"></span>` : seal}${+d.day.slice(8) === 1 || !i ? short(d.day) : +d.day.slice(8)}</button>`; })}</div>`;

// ---------- the pages ----------
Object.assign(PAGES, {
  habits: () => { const now = S.trackers.filter(t => t.is === 'now'), later = S.trackers.filter(t => t.is === 'later'), over = S.trackers.filter(t => t.is === 'over').reverse(), daily = S.habits.filter(h => h.always), open = S.goals.filter(g => !g.finished), done = S.goals.filter(g => g.finished).reverse();
    const idle = S.habits.filter(h => !h.always && ![...now, ...later].some(t => t.habits.some(x => x.id === h.id)));
    return html`<header class="row head"><h1 class="grow">Habits</h1>${S.habits.length > 0 && html`<button class="link" data-go="edit">Edit</button>`}<button class="link" data-do="new">New</button></header>
    ${!S.habits.length && !S.trackers.length && !S.goals.length && html`<p>Write what you want to do and choose how long: a habit for 30 days, some habits for a month, or a book to finish.</p><p style="margin-top:16px"><button class="main" data-do="new">New</button></p>`}
    ${now.map(card)}
    ${daily.length > 0 && html`<h2>Every day</h2><p class="soft">The last 30 days. Tap a habit to see its year.</p>${daily.map(h => html`<button class="month" data-go="days/${h.id}"><span class="row"><span class="grow name words" dir="auto">${h.name}</span><span class="num">${h.full} of ${h.of}</span></span><span class="small">${row(h)}</span><span class="dots" aria-hidden="true">${h.days.map(d => dot(d.is, h.parts))}</span></button>`)}`}
    ${open.length > 0 && html`<h2>To finish</h2>${open.map(g => html`<button class="goal" data-go="goal/${g.id}"><span class="row"><b class="grow name words" dir="auto">${g.name}</b><span class="num">${g.total ? `${g.read} of ${unit(g.total, g.unit)}` : g.is === 'later' ? '' : g.over ? `${many(g.over, 'day')} over` : `day ${g.number} of ${g.days}`}</span></span><span class="bar"><i style="width:${Math.max(0, Math.min(100, g.total ? 100 * g.read / g.total : 100 * g.number / g.days))}%"></i></span><span class="soft small">${goalText(g)}</span></button>`)}`}
    ${later.length > 0 && html`<h2>Starts later</h2>${later.map(card)}`}
    ${idle.length > 0 && html`<h2>In no tracker now</h2><div class="list">${idle.map(h => html`<button class="row" data-go="days/${h.id}"><span class="grow words" dir="auto">${h.name}</span></button>`)}</div>`}
    ${over.length + done.length > 0 && html`<h2>Over</h2><div class="list">${over.map(t => html`<button class="row" data-go="tracker/${t.id}"><b class="grow words" dir="auto">${t.name}</b><span class="soft">${many(t.days, 'day')}, until ${t.toText}</span></button>`)}${done.map(g => html`<button class="row" data-go="goal/${g.id}"><b class="grow words" dir="auto">${g.name}</b><span class="soft">finished</span></button>`)}</div>`}`; },

  tracker: () => { const t = tracker(what); if (!t) return go('habits'); const h = t.habits.find(h => h.id === chosen) || t.habits[0]; return html`${back(t.name)}
    <p>${t.is === 'now' ? `Day ${t.number} of ${t.days}. ` : t.is === 'over' ? 'Over. ' : ''}${long(t.from)} until ${until(t.to)}, ${many(t.days, 'day')}.</p>
    ${h ? html`${!t.solo && html`<div class="chips" style="margin-top:14px">${t.habits.map(x => html`<button class="chip" aria-pressed="${yes(x === h)}" data-do="choose:${x.id}"><bdi>${x.name}</bdi></button>`)}</div>`}
      <p style="margin-top:14px"><b>${h.done} of ${h.of}</b> ${h.parts > 1 ? 'prayers' : 'days'}</p>${h.here && tapMeans()}${grid(h.marks.map((is, i) => ({ day: plus(t.from, i), is })), h.parts, h.id, !h.here)}${h.here && html`<p style="margin-top:10px"><button class="link" data-go="days/${h.id}">The whole year</button></p>`}` : html`<p style="margin-top:14px">There is no habit in it any more. Tap Change to choose some.</p>`}
    <div class="stack" style="margin-top:24px">${t.is === 'over' && html`<button class="main" data-do="again:${t.id}">Start the next one</button>`}<div class="row"><button class="other" data-go="trackerForm/${t.id}">Change</button><button class="other red" data-do="removeTracker:${t.id}">Remove</button></div></div>`; },

  days: () => { const h = habit(what); if (!h) return go('habits'); year ||= S.today.slice(0, 4); const y = JSON.parse(Phone.year(h.id, year)), now = S.today.slice(0, 7), m = shown || (shown = year === now.slice(0, 4) ? now : year + '-12'), at = +m.slice(5) - 1, other = n => { const x = year * 12 + at + n, k = `${Math.floor(x / 12)}-${String(x % 12 + 1).padStart(2, '0')}`; return n < 0 ? at > 0 || y.older ? k : '' : k <= now || tapping === 'off' && k <= plus(S.today, 330).slice(0, 7) ? k : ''; }, title = (k, before) => date(k + '-01').toLocaleDateString('en', { month: 'long', ...(before && k.slice(0, 4) !== now.slice(0, 4) && { year: 'numeric' }) });
    return html`${back(h.name)}<div class="row"><b class="grow num yearsum">${y.done} of ${y.of} ${h.parts > 1 ? 'prayers' : 'days'}</b>${(y.older || y.newer) && html`<button class="icon" data-do="year:${y.older || ''}" ${!y.older && 'disabled'} aria-label="Year before">${icon('M15 5l-7 7 7 7')}</button>`}<b class="num">${year}</b>${(y.older || y.newer) && html`<button class="icon right" data-do="year:${y.newer || ''}" ${!y.newer && 'disabled'} aria-label="Next year">${icon('M9 5l7 7-7 7')}</button>`}</div>
    <p>${row(h)}</p><div class="year" aria-hidden="true">${y.months.map((d, i) => html`<div class="${i === at && 'at'}" data-m="${year}-${String(i + 1).padStart(2, '0')}"><span>${MONTHS[i]}</span>${d.map(x => dot(x, h.parts))}</div>`)}</div>
    <div class="legend" aria-hidden="true"><span><i class="y"></i>done</span><span><i class="n"></i>not done</span><span><i class="o"></i>does not count</span></div>
    <div class="row monthrow"><h2 class="grow">${title(m, true)}</h2><button class="icon" data-do="show:${other(-1)}" ${!other(-1) && 'disabled'} aria-label="Month before">${icon('M15 5l-7 7 7 7')}</button><button class="icon right" data-do="show:${other(1)}" ${!other(1) && 'disabled'} aria-label="Next month">${icon('M9 5l7 7-7 7')}</button></div>
    ${tapMeans()}${grid(y.months[at].map((is, i) => ({ day: `${m}-${String(i + 1).padStart(2, '0')}`, is })), h.parts, h.id)}
    <p style="margin-top:22px"><button class="other" data-go="habitForm/${h.id}">Change this habit</button></p>`; },

  edit: () => html`${back('Edit habits')}${editor(S.habits, 'Habit', () => true)}
    <p style="margin-top:20px"><button class="main" data-do="new">New habit</button></p>
    ${S.habits.length > 0 && html`<p class="soft" style="margin-top:16px">Tap a name to change the habit. Drag the lines to move it.</p>`}`,

  goal: () => { const g = goal(what); if (!g) return go('habits'); return html`${back(g.name)}
    ${g.total > 0 && html`<div class="row"><b class="grow num">${g.read} of ${unit(g.total, g.unit)}</b><span class="soft">${g.finished ? '' : g.over ? `${many(g.over, 'day')} over` : g.is === 'later' ? '' : `day ${g.number} of ${g.days}`}</span></div><div class="bar"><i style="width:${Math.min(100, 100 * g.read / g.total)}%"></i></div>`}
    <p style="margin-top:8px">${goalText(g)}</p>
    ${!g.finished && html`<div class="stack" style="margin-top:14px">${g.total > 0 && g.is === 'now' && html`<button class="main" data-do="step:${g.id}">${g.today ? `Today: ${unit(g.today, g.unit)}. Change` : `Write today’s ${g.unit}`}</button>`}${g.over > 0 && html`<button class="other" data-do="moreDays:${g.id}">Give it more days</button>`}<button class="other" data-do="finish:${g.id}">It is finished</button></div>`}
    ${g.is !== 'later' && (g.total ? html`<h2>Every day</h2><div class="list">${g.steps.slice().reverse().map(s => html`<button class="row" data-do="step:${g.id}:${s.day}"><span class="grow">${s.text}</span><b class="num">${s.amount || ''}</b></button>`)}</div>` : html`<h2>Days you worked on it</h2>${grid(g.steps.map(s => ({ ...s, is: s.amount ? 1 : 0 })), 1, 'goal:' + g.id)}`)}
    <div class="row" style="margin-top:24px">${g.finished ? html`<button class="other" data-do="reopen:${g.id}">Open it again</button>` : html`<button class="other" data-go="goalForm/${g.id}">Change</button>`}<button class="other red" data-do="removeGoal:${g.id}">Remove</button></div>`; },

  trackerForm: () => { const f = form; return html`${back(f.id ? 'Change tracker' : 'New habit tracker')}${field('Name', 'name', 'January')}
    ${firstDay()}${lengths()}
    <h2>Which habits?</h2>${S.habits.map(h => html`<button class="pick ${f.habits.includes(h.id) && 'on'}" role="checkbox" aria-checked="${yes(f.habits.includes(h.id))}" data-do="pick:${h.id}">${seal}<span class="words"><bdi>${h.name}</bdi>${(h.parts > 1 || h.link) && html`<span class="soft small below">${[h.parts > 1 && '5 times a day', h.link && 'the same as in your planner'].filter(Boolean).join(', ')}</span>`}</span></button>`)}
    <button class="link" data-go="habitForm">New habit</button><p style="margin-top:10px"><button class="main" data-do="saveTracker">${f.id ? 'Save' : 'Start'}</button></p>`; },

  goalForm: () => { const f = form; return html`${back('Change goal')}${field('What do you want to finish?', 'name', 'A book, a course')}
    <h2>How much is it?</h2><div class="chips">${[['pages', 'Pages'], ['lessons', 'Lessons'], ['', 'Without a number']].map(([k, n]) => html`<button class="chip" aria-pressed="${yes(f.unit === k)}" data-do="unit:${k}">${n}</button>`)}</div>
    ${f.unit ? html`<div style="margin-top:12px">${field(`How many ${f.unit}?`, 'total', '300', true)}</div>` : html`<p class="soft" style="margin-top:10px">Then you tick the days on which you worked on it.</p>`}
    ${lengths()}${firstDay()}<p style="margin-top:26px"><button class="main" data-do="saveGoal">Save</button></p>`; },

  habitForm: () => { const f = form, links = Object.keys(LINKS).filter(l => (l === 'MOSQUE') === f.five && (S.planner.links.includes(l) || habit(f.id)?.link === l)); return html`${back(f.id ? 'Change habit' : 'New habit')}${field('Name', 'name', 'Read, walk, mosque')}
    <h2>How often?</h2><div class="chips"><button class="chip" aria-pressed="${yes(!f.five)}" data-do="often:">Once a day</button><button class="chip" aria-pressed="${yes(f.five)}" data-do="often:5">The five prayers</button></div>
    ${f.id && f.five !== habit(f.id).parts > 1 && html`<p class="soft" style="margin-top:10px">${f.five ? 'A day that is ticked already gets all five.' : 'A day with one or more prayers stays ticked.'}</p>`}
    ${S.planner.on && (links.length > 0 || f.link) && html`<h2>The same as in your planner?</h2><div class="chips"><button class="chip" aria-pressed="${yes(!f.link)}" data-do="link:">No</button>${links.map(l => html`<button class="chip" aria-pressed="${yes(f.link === l)}" data-do="link:${l}">${LINKS[l]}</button>`)}</div><p class="soft" style="margin-top:10px">Then one tick is enough, here or in the planner.</p>`}
    ${f.id && html`<h2>When is it there?</h2><div class="chips"><button class="chip" aria-pressed="${yes(f.always)}" data-do="always:1">Every day</button><button class="chip" aria-pressed="${yes(!f.always)}" data-do="always:">Only in trackers</button></div>`}
    <p style="margin-top:26px"><button class="main" data-do="saveHabit">Save</button></p>`; },
});
const goalText = g => g.finished ? `Finished ${/^(To|Yester)day/.test(g.finishedText) ? g.finishedText.toLowerCase() : 'on ' + g.finishedText}.` : g.is === 'later' ? `Starts on ${until(g.from)}, ${many(g.days, 'day')}.` : !g.total ? `Worked on it on ${g.worked} of ${many(g.number, 'day')}. ${g.over ? 'The time is over.' : `Ends on ${until(g.to)}.`}` : g.over ? `The time is over, ${unit(g.total - g.read, g.unit)} left.` : g.need ? `${unit(g.need, g.unit)} today, then you finish on time, on ${until(g.to)}.` : `Done for today. Ends on ${until(g.to)}.`;

// ---------- forms ----------
const field = (label, key, hint, number) => html`<label class="field"><span class="soft small">${label}</span><input class="box" id="${key}" data-f="${key}" ${number ? html`inputmode="numeric"` : html`dir="auto"`} autocomplete="off" maxlength="80" placeholder="${hint}" value="${form[key] ?? ''}"></label>`;
const lastDay = d => { const [y, m] = d.split('-').map(Number); return d.slice(0, 8) + new Date(Date.UTC(y, m, 0)).getUTCDate(); }, rest = d => between(d, lastDay(d)) + 1;
const firstDay = own => { const f = form, t = S.today, next = +t.slice(8) <= 15 ? t.slice(0, 8) + '01' : plus(lastDay(t), 1), days = own || [[t, 'Today'], [plus(t, 1), 'Tomorrow'], ...(next > t || next < t ? [[next, long(next)]] : [])]; const all = days.filter(([d], i, a) => a.findIndex(x => x[0] === d) === i), other = !days.some(([d]) => d === f.from); return html`
  <h2>First day</h2><div class="chips">${all.map(([d, n]) => html`<button class="chip" aria-pressed="${yes(f.from === d)}" data-do="from:${d}">${n}</button>`)}<label class="chip date" aria-pressed="${yes(other)}">${other ? until(f.from) : 'Another day'}<input type="date" id="from" aria-label="Another day" value="${f.from}"></label></div>`; };
const lengths = () => { const f = form, w = rest(f.from), preset = !f.whole && !f.other; return html`
  <h2>How many days?</h2><div class="chips">${f.habits && html`<button class="chip" aria-pressed="${yes(f.whole)}" data-do="whole">${f.from.endsWith('-01') ? 'Whole month' : `Until ${long(lastDay(f.from))}`}</button>`}${LENGTHS.map(n => html`<button class="chip" aria-pressed="${yes(preset && +f.days === n)}" data-do="length:${n}">${n}</button>`)}<button class="chip" aria-pressed="${yes(f.other)}" data-do="length:">Other number</button></div>
  ${f.other && html`<div style="margin-top:12px">${field('How many days?', 'days', '25', true)}</div>`}<p class="soft" id="until" style="margin-top:10px">${untilText()}</p>`; };
const untilText = () => { const n = +form.days; return n >= 1 && n <= 366 && n % 1 === 0 ? `${many(n, 'day')}, until ${until(plus(form.from, n - 1))}` : 'From 1 to 366 days'; };
const days = f => ({ ...f, whole: !!f.habits && f.from.endsWith('-01') && f.days === rest(f.from), other: !LENGTHS.includes(f.days) && !(f.habits && f.from.endsWith('-01') && f.days === rest(f.from)) });
Object.assign(FORMS, {
  trackerForm: id => { const t = tracker(id); return days(t ? { id, name: t.name, from: t.from, days: t.days, habits: t.habits.filter(h => h.here).map(h => h.id) } : { id: '', name: '', from: S.today, days: 30, habits: [] }); },
  goalForm: id => { const g = goal(id); return g && days({ id, name: g.name, from: g.from, days: g.days, total: g.total, unit: g.total ? g.unit : '' }); },
  habitForm: id => { const h = habit(id); return h ? { id, name: h.name, five: h.parts > 1, link: h.link || '', always: h.always } : { id: '', name: '', five: false, link: '', always: false }; },
});
/** What a new habit most likely is, from its name. Only a first guess, and only until the person chooses. */
const GUESSES = [['MOSQUE', /mosque|masjid|مزگەوت/i], ['FAJR', /fajr|بەیانی/i], ['LEARN', /memori[sz]|by heart|لەبەر/i], ['READ', /quran|qur'an|قورئان/i], ['STUDY', /study|سەعی/i]];
const PRAYING = /(five|5|٥|پێنج) (daily )?(prayers|نوێژ)/i;
const guess = name => { const l = GUESSES.find(([, r]) => r.test(name))?.[0]; return { like: l || '', five: l === 'MOSQUE' || !l && PRAYING.test(name), link: l && S.planner.on && S.planner.links.includes(l) ? l : '' }; };

const change = (key, f = {}) => value => { typed(); Object.assign(form, { [key]: value }, f); draw(true); };
Object.assign(DO, {
  tapping: t => { tapping = t; draw(true); }, show: m => { shown = m; year = m.slice(0, 4); draw(true); }, year: y => { year = y; shown = ''; draw(true); },
  choose: id => { chosen = id; draw(true); },
  from: d => { typed(); const f = form, first = d.endsWith('-01') && f.habits && !f.id; f.from = d; if (first && !f.name.trim()) f.name = date(d).toLocaleDateString('en', { month: 'long' }); if (first) { f.whole = true; f.other = false; } if (f.whole) f.days = rest(d); draw(true); },
  whole: () => { typed(); Object.assign(form, { whole: true, other: false, days: rest(form.from) }); draw(true); },
  length: n => { typed(); Object.assign(form, n ? { days: +n, whole: false, other: false } : { days: '', whole: false, other: true }); draw(true); if (!n) $('#days').focus(); },
  pick: id => { typed(); const h = form.habits; form.habits = h.includes(id) ? h.filter(x => x !== id) : [...h, id]; draw(true); },
  unit: u => change('unit')(u), often: v => change('five', { link: '', touched: true })(!!v), link: l => change('link', { touched: true })(l), always: v => change('always')(!!v),
  saveTracker: () => { typed(); const f = form, a = [f.name, f.from, f.days, f.habits.join(',')]; if (!(f.id ? act('changeTracker', [f.id, ...a]) : act('addTracker', a))) return; if (f.after) act('closeTracker', [f.after]); leave(f.id ? '' : 'habits'); say(f.id ? 'Saved' : f.from > S.today ? `It starts on ${until(f.from)}` : 'Started'); },
  saveGoal: () => { typed(); const f = form, a = [f.name, f.from, f.days, f.unit ? f.total || 0 : '-', f.unit]; if (act('changeGoal', [f.id, ...a])) { leave(); say('Saved'); } },
  saveHabit: () => { typed(); const f = form, kind = [f.five ? 1 : 0, f.link || '-', f.always ? 1 : 0], old = habit(f.id);
    if (!f.id) { if (!act('addHabit', [f.name, ...kind])) return; f.below?.habits?.push(S.habits.at(-1).id); }
    else if (f.name !== old.name && !act('renameHabit', [f.id, f.name]) || !act('setHabit', [f.id, ...kind])) return;
    leave(); },
  again: id => { const t = tracker(id), n = t.next; go('trackerForm'); form = { ...form, ...days({ ...form, ...n }), habits: t.habits.filter(h => h.here).map(h => h.id), after: id }; draw(); },
  closeTracker: id => { if (act('closeTracker', [id])) draw(true); },
  removeTracker: id => { const t = tracker(id); if (act('removeTracker', [id])) { go('habits'); say(`${t.name} removed. Its habits and ticks are still there.`, undo); } },
  step: arg => { const [id, day = S.today] = arg.split(':'), g = goal(id), s = g.steps.find(s => s.day === day); ask(`${g.unit[0].toUpperCase() + g.unit.slice(1)} ${day === S.today ? 'today' : 'on ' + long(day)}`, s?.amount || '', 'Save', (n, no) => { const was = news(); if (!act('step', [id, day, n.trim() || 0], no)) return false; landed(+n !== 0, was, ''); return true; }, g.need && day === S.today ? String(g.need) : '0'); },
  worked: id => { const g = goal(id), was = news(); if (act('step', [id, S.today, g.today ? 0 : 1])) { landed(!g.today, was, id); draw(true); } },
  moreDays: id => { const g = goal(id); ask('How many days more, from today?', 7, 'Save', (n, no) => act('changeGoal', [id, g.name, g.from, between(g.from, S.today) + (+n || 0), g.total ?? '-', g.unit], no), '7'); },
  finish: id => { const g = goal(id), was = news(); if (act('finishGoal', [id, 1])) { landed(true, was, ''); draw(true); say(`${g.name} is finished`, undo); } },
  reopen: id => { if (act('finishGoal', [id, 0])) draw(true); },
  removeGoal: id => { const g = goal(id); if (act('removeGoal', [id])) { go('habits'); say(`${g.name} removed`, undo); } },
});
/** The five prayers of one day. */
function prayers(h, day, text, b) {
  const d = cleared(), show = () => d.innerHTML = html`<form method="dialog"><b class="words" dir="auto">${h.name}</b><div class="soft">${text}</div><div class="parts">${PRAYERS.map((n, i) => html`<button type="button" class="${b >> i & 1 && 'on'}" role="checkbox" aria-checked="${yes(b >> i & 1)}" data-p="${i}">${seal}${n}</button>`)}</div><div class="row"><button type="button" class="other" data-all>${b === 31 ? 'None' : 'All five'}</button><button class="main">Done</button></div></form>`;
  const set = (i, on) => { if (act('tick', [h.id, day, on ? 1 : 0, i])) b = on ? b | 1 << i : b & ~(1 << i); };
  d.onclick = e => { const x = e.target.closest('button'); if (!x || !x.type || x.type === 'submit') return; const was = news(), n = b; if (x.dataset.p) set(+x.dataset.p, !(b >> x.dataset.p & 1)); else { const on = b !== 31; for (let i = 0; i < 5; i++) set(i, on); } landed(b > n, was, ''); show(); };
  d.onclose = () => { d.onclose = null; draw(true); }; show(); d.showModal();
}
/** A tap on one of the days of a habit or a goal. */
function tapDay(b) {
  const of = b.parentNode.dataset.of, day = b.dataset.day, on = b.getAttribute('aria-checked') === 'true';
  if (of.startsWith('goal:')) { const was = news(); if (act('step', [of.slice(5), day, on ? 0 : 1])) { landed(!on, was, day); draw(true); } return; }
  const h = habit(of), n = +b.dataset.bits;
  if (tapping === 'off') { const off = !(n & 32); if (act('off', [day, day, off ? 1 : 0, of])) { feel(off ? 'light' : 'off'); draw(true); if (off && bits(n)) say(bits(n) >= h.parts ? 'It was done on this day, so it still counts' : 'What was done on this day still counts'); } return; }
  if (h.parts > 1) return prayers(h, day, b.getAttribute('aria-label').split(',').slice(0, -1).join(','), n & 31);
  const was = news(); if (act('tick', [h.id, day, on ? 0 : 1])) { landed(!on, was, day); draw(true); }
}
document.addEventListener('input', ev => {
  if (form) typed();
  if (ev.target.id === 'days' && form) $('#until').textContent = untilText();
  if (ev.target.id === 'name' && page === 'habitForm' && !form.id && !form.touched) { const g = guess(form.name); if (g.five !== form.five || g.link !== form.link) { Object.assign(form, g); keepTyping(() => draw(true)); } }
});
document.addEventListener('click', ev => { const m = ev.target.closest('[data-m]'); if (!m || page !== 'days') return; const k = m.dataset.m; if (k <= S.today.slice(0, 7) || tapping === 'off') { feel('light'); DO.show(k); } });
document.addEventListener('change', ev => { if (ev.target.id === 'from' && ev.target.value) DO.from(ev.target.value); });
