'use strict';
// The pages. Counting and saving happen in Kotlin (core/): Phone.state gives everything written out, Phone.act changes it.
const $ = s => document.querySelector(s);
const esc = v => String(v).replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
class Html { constructor(s) { this.s = s; } toString() { return this.s; } }
/** Text in ${} is always escaped; only other html`` pieces go in as they are. */
const html = (t, ...v) => new Html(t.reduce((a, s, i) => a + part(v[i - 1]) + s));
const yes = v => v ? 'true' : 'false';
const part = v => v instanceof Html ? v.s : Array.isArray(v) ? v.map(part).join('') : v == null || v === false ? '' : esc(v);

let S, about, page = 'today', what = '', month = '', form = null, opened = '', stamped = '', shining = false, chosen = '', tapping = 'done', year = '', shown = '', place = {}, origin = {};
const PARENT = { month: 'today', habits: 'today', planner: 'today', settings: 'today', edit: 'habits', days: 'habits', tracker: 'habits', goal: 'habits', thirty: 'planner', guide: 'planner', categories: 'settings' };
const TABS = [['today', 'Today', 'M4 11l8-7 8 7v9H4z'], ['month', 'Month', 'M5 20v-9M12 20V4M19 20v-6'], ['habits', 'Habits', 'M12 3a9 9 0 1 0 .01 0M8 12.5l3 3 5-6'], ['planner', 'Planner', 'M12 5C9 3.4 6 3.2 3.500 4v14.500c2.500-.8 5.500-.6 8.500 1 3-1.600 6-1.800 8.500-1V4C18 3.200 15 3.400 12 5v14.500']];
const tabs = () => TABS.filter(t => t[0] !== 'planner' || S.planner.on);
const icon = d => html`<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${d}"/></svg>`;
const GEAR = 'M12 8.7a3.3 3.3 0 1 0 .01 0M12 2.8v3M12 18.2v3M2.8 12h3M18.2 12h3M5.5 5.5l2.1 2.1M16.4 16.4l2.1 2.1M5.5 18.5l2.1-2.1M16.4 7.6l2.1-2.1';

// ---------- small pieces ----------
const note = (inside, x = 74, y = 50, size = 190, gold = '') => html`<div class="note ${gold}"><svg class="lines" aria-hidden="true" fill="none"><path class="w" d="${LINES.waves}"/><svg x="${x}%" y="${y}%" overflow="visible"><g transform="translate(${-size / 2} ${-size / 2}) scale(${size / 200})"><path class="b" d="${LINES.big}"/><path class="s" d="${LINES.small}"/></g></svg></svg>${gold && html`<i class="foil"></i>`}<div class="frame"></div>${inside}</div>`;
const seal = html`<svg class="seal" viewBox="0 0 44 44" aria-hidden="true"><circle class="ink" cx="22" cy="22" r="21"/><path class="ring" d="${LINES.seal}"/><circle class="in" cx="22" cy="22" r="16.5" stroke="#f4dcd8"/><path class="in" d="M14 22.5l5.5 5.5L30 16.5" stroke="#fff" stroke-width="3.6" stroke-linecap="round" stroke-linejoin="round"/></svg>`;
const big = n => html`<div class="big num ${n.length > 9 ? 'long' : ''}">${n}</div>`;
const line = (e, below) => html`<button class="row" data-go="entry/${e.id}"><span class="grow"><span class="words" dir="auto">${e.title}</span><span class="soft small">${below}</span></span><b class="num">${e.money}</b></button>`;
const back = title => html`<header class="row head"><button class="icon left" data-do="back" aria-label="Back">${icon('M15 5l-7 7 7 7')}</button><h1 class="grow words" dir="auto">${title}</h1></header>`;
const setting = (key, text, on) => html`<button class="row set" role="switch" aria-checked="${yes(on)}" data-set="${key}"><b class="grow">${text}</b><span class="switch"><i></i></span></button>`;

// ---------- the pages ----------
const PAGES = {
  today: () => html`
    <header class="row head"><span class="grow soft">${S.todayText}${S.gold && html`, <b class="alldone">everything done</b>`}</span><button class="icon right" data-go="settings" aria-label="Settings">${icon(GEAR)}</button></header>
    ${note(html`<div>Spent today</div>${big(S.spentToday)}<div class="num">${S.spentMonth} this month</div>`, 74, 50, 190, S.gold && (shining ? 'gold now' : 'gold'))}
    ${about.note && html`<div class="tell"><b>${about.note}</b><div class="row"><button class="other" data-do="seen">OK</button></div></div>`}
    ${fresh() && html`<div class="tell"><b>Did you use Daily before?</b><p>Bring your entries back from the copy in the folder Documents, Daily.</p><div class="row"><button class="other" data-do="open">Bring entries back</button></div></div>`}
    ${overCards()}${offToday()}${groups()}
    ${!S.groups.length && html`<h2>Habits</h2><p>Write what you want to do and choose how long, for example 30 days.</p><p style="margin-top:12px"><button class="other" data-do="new">New habit</button></p>`}
    ${goalsToday()}${offLink()}${plannerToday()}
    ${!fresh() && about.canPin && !about.box && html`<div class="tell"><b>Put the box on your home screen</b><p>Then you can add spending and tick habits without opening the app.</p><div class="row"><button class="other" data-do="pin">Add the box</button></div></div>`}
    <h2>Spent today</h2>
    ${S.entries.length ? html`<div class="list">${S.entries.map(e => line(e, e.categoryName))}</div>` : html`<p>Nothing written yet.</p>`}`,

  month: () => { const m = S.month; return html`
    <header class="row head"><h1 class="grow">${m.title}</h1><button class="icon" data-month="${m.older || ''}" ${m.older ? '' : 'disabled'} aria-label="Month before">${icon('M15 5l-7 7 7 7')}</button><button class="icon right" data-month="${m.newer || ''}" ${m.newer ? '' : 'disabled'} aria-label="Next month">${icon('M9 5l7 7-7 7')}</button></header>
    ${note(html`<div>${m.current ? 'Spent so far' : 'Spent'}</div>${big(m.total)}`, 80, 50, 140)}
    ${m.categories.length ? html`<h2>Where it went</h2>${m.categories.map(c => html`<button class="cat" aria-expanded="${yes(opened === c.id)}" data-open="${c.id}"><span class="row"><span class="grow words" dir="auto">${c.name}</span><b class="num">${c.money}</b></span><span class="bar" style="display:block"><i style="width:${c.part}%"></i></span></button>
      ${opened === c.id && html`<div class="list inside">${c.entries.map(e => line(e, e.dayText))}</div>`}`)}` : html`<p style="margin-top:18px">No spending written in ${m.title}.</p>`}
    ${m.habits.length > 0 && html`<h2>Habits</h2>${m.habits.map(h => html`<div class="score"><div class="row"><span class="grow words" dir="auto">${h.name}</span><b class="num">${h.done} of ${h.of}</b></div><div class="bar done"><i style="width:${100 * h.done / h.of}%"></i></div></div>`)}`}
    ${m.days.length > 0 && html`<h2>Every entry</h2>${m.days.map(d => html`<div class="row soft" style="margin-top:14px"><span class="grow">${d.text}</span><span class="num">${d.money}</span></div><div class="list">${d.entries.map(e => line(e, e.categoryName))}</div>`)}`}`; },

  entry: () => { const f = form; return html`${back('Correct')}
    ${note(html`<label class="field"><span class="soft small">Dinar</span><input class="big num" id="amount" inputmode="numeric" autocomplete="off" value="${f.amount}"></label><label class="field"><span class="soft small">What was it?</span><input class="word" id="word" dir="auto" autocomplete="off" maxlength="80" value="${f.word}"></label>`, 84, 40, 150)}
    <h2>Category</h2><div class="chips">${S.categories.map(c => html`<button class="chip" dir="auto" aria-pressed="${yes(c.id === f.category)}" data-category="${c.id}">${c.name}</button>`)}<button class="link" data-do="addCategory">New</button></div>
    <h2>Day</h2><div class="chips"><button class="chip" aria-pressed="${yes(f.day === S.today)}" data-on="${S.today}">Today</button><button class="chip" aria-pressed="${yes(f.day === S.yesterday)}" data-on="${S.yesterday}">Yesterday</button>
      <label class="chip date" aria-pressed="${yes(f.day < S.yesterday)}">${f.day < S.yesterday ? long(f.day) : 'Another day'}<input type="date" id="date" aria-label="Another day" max="${S.today}" value="${f.day}"></label></div>
    <div class="row" style="margin-top:26px"><button class="main grow" data-do="saveEntry">Save</button><button class="other red" style="width:120px" data-do="deleteEntry">Delete</button></div>`; },

  categories: () => html`${back('Categories')}${editor(S.categories, 'Category', c => !c.used)}
    <p style="margin-top:20px"><button class="main" data-do="addCategory">Add a category</button></p><p class="soft" style="margin-top:16px">Tap a name to change it. A category that has entries cannot be removed.</p>`,

  settings: () => { const s = S.settings; return html`${back('Settings')}
    ${setting('remind', 'Evening reminder', s.remind)}${s.remind && html`<label class="row set"><span class="grow">Time</span><input type="time" id="time" value="${s.remindAt}"></label><p class="soft small" style="padding:8px 0">It only comes when something is still open today, or no spending was written.</p>`}
    ${setting('tellMonth', 'Tell me when a month is ready', s.tellMonth)}
    ${about.feel !== 'none' && html`${setting('feel', 'Vibrate when I tap', s.feel)}${s.feel && about.feel === 'off' && html`<p class="soft small" style="padding:8px 0">Vibration for touch is off on this phone, so you feel nothing. Turn it on in the phone’s Settings, Sound and vibration.</p>`}`}
    ${(s.remind || s.tellMonth) && about.messages !== 'on' && html`<div class="tell"><b>Android does not show messages from Daily yet.</b><div class="row"><button class="other" data-do="messages">Allow messages</button></div></div>`}
    <button class="row set" data-go="categories"><b class="grow">Categories</b>${html`<span class="icon right">${icon('M9 5l7 7-7 7')}</span>`}</button>
    ${about.canPin && html`<button class="row set" data-do="pin"><b class="grow">Put the box on your home screen</b><span class="icon right">${icon('M12 5v14M5 12h14')}</span></button>`}
    ${plannerSettings()}
    <h2>Your entries</h2>${setting('copy', 'Keep a copy in Documents', s.copy)}
    <p class="soft small" style="padding:8px 0 14px">${s.copy ? (about.copied ? `Last copy: ${about.copied}. ` : '') + 'It is in the folder Documents, Daily, and stays when the app is deleted. It holds your entries, habits, planner and everything you wrote in it. Other apps that may open all your files could read it.' : 'Off. If you delete the app, everything only comes back from Android’s own backup.'}</p>
    <div class="stack"><button class="main" data-do="save">Save a copy somewhere else</button><button class="other" data-do="open">Bring entries back from a copy</button></div>
    <p class="soft small" style="margin-top:26px">Daily ${about.version}. This app cannot use the internet. Everything is only on this phone, and in Android’s own backup if that is on.</p>`; },
};
const fresh = () => !S.entries.length && !S.habits.length && !S.trackers.length && !S.goals.length && !S.planner.any && S.spentMonth === '0' && !S.month.older && !S.month.days.length;
const date = d => new Date(d + 'T12:00');
const weekday = d => date(d).toLocaleDateString('en', { weekday: 'short' }), short = d => date(d).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' }), long = d => date(d).toLocaleDateString('en-GB', { day: 'numeric', month: 'long' });
const row = h => h.streak > 1 ? `${h.streak} days in a row` : h.days.some(d => bits(d.is)) ? 'Keep going' : 'Not started yet';
const editor = (items, kind, removable) => html`<div class="list edit">${items.map(x => html`<div class="row" data-id="${x.id}">${kind === 'Habit' && html`<button class="hold" aria-label="Move ${x.name}">${icon('M4 8h16M4 16h16')}</button>`}<button class="grow name words" dir="auto" ${kind === 'Habit' ? html`data-go="habitForm/${x.id}" aria-label="Change ${x.name}"` : html`data-rename="${kind}" aria-label="Rename ${x.name}"`}>${x.name}</button>${removable(x) && html`<button class="link" data-remove="${kind}" aria-label="Remove ${x.name}">Remove</button>`}</div>`)}</div>`;

// ---------- drawing and moving between pages ----------
/** Instead of a page that cannot be drawn: a tap never does just nothing. */
const broken = e => html`<header class="row head"><h1 class="grow">This page does not open</h1></header><p>Something is wrong in the app. Your entries are safe, and the other pages still work.</p><p style="margin-top:12px">Take a picture of this page and send it to whoever gave you Daily. Then it can be repaired.</p><p class="soft small broken" style="margin-top:22px">Daily ${about.version}, ${page}: ${e.message}</p>`;
function draw(keep) {
  flush(); const y = scrollY; let tab = tabs().some(t => t[0] === page), body;
  try { body = PAGES[page](); } catch (e) { console.error(e); body = broken(e); tab = true; }
  if (!(body instanceof Html)) return;                        // the page sent us somewhere else
  $('#page').className = page === 'today' ? 'adding' : tab ? '' : 'sub';
  $('#page').innerHTML = body; document.body.classList.toggle('pl', ['planner', 'thirty', 'guide'].includes(page));
  $('#foot').innerHTML = tab ? html`${page === 'today' && html`<div class="add"><button class="main" data-do="add">Add spending</button></div>`}${page === 'planner' && sumBar()}<nav class="tabs">${tabs().map(([id, name, d]) => html`<button data-go="${id}" ${id === page ? 'aria-current=page' : ''}>${icon(d)}${name}</button>`)}</nav>` : '';
  fit(); rule(); scrollTo(0, keep ? y : place[page] || 0);
  stamped = ''; shining = false;
}
/** A long amount gets smaller until it fits, also with large text on the phone. */
function fit() { for (const e of document.querySelectorAll('.big')) { let size = parseFloat(getComputedStyle(e).fontSize); for (let i = 0; i < 8 && e.scrollWidth > e.clientWidth; i++) e.style.fontSize = (size *= .98 * e.clientWidth / e.scrollWidth) + 'px'; } }
function load() { S = JSON.parse(Phone.state(month)); about = JSON.parse(Phone.about()); }
function refresh() { const was = S.today; load(); newDay(was); if (writing()) return; if (page === 'entry' && !find(form?.id)) go(form.from); else keepTyping(() => draw(true)); }       // Android calls this: a new day, a tick in the box, a new entry
function keepTyping(f) { const a = document.activeElement, id = a?.id, at = a?.selectionStart; typed(); f(); const e = id && $('#' + id); if (!e || e === a) return; e.focus(); if (at != null) try { e.setSelectionRange(at, at); } catch { } }
function typed() { if (form) for (const e of document.querySelectorAll('main [data-f]')) form[e.dataset.f] = e.value; if (form && $('#amount')) { form.amount = $('#amount').value; form.word = $('#word').value; } }
const find = id => [...S.entries, ...S.month.days.flatMap(d => d.entries)].find(e => e.id === id);
/** Pages where something is filled in: what stands in them at first. Null: there is no such thing any more. */
const FORMS = {
  entry: id => { const e = find(id); return e && { id, from: page === 'entry' ? form.from : page, amount: e.money, word: e.word, category: e.category, day: e.day }; },
};
function go(to, returning) {
  if ($('#ask').open) $('#ask').close();                    // a tap on the box or on a message can come at any time
  const [p, id = ''] = to.split('/'), sub = page + (what && '/' + what); place[page] = scrollY;
  if (FORMS[p]) { const f = FORMS[p](id); if (!f) return; typed(); f.back = form?.page ? form.back : sub; f.below = form?.page && page !== p ? { ...form, page, what } : null; if (p !== 'entry') f.page = p; form = f; place[p] = 0; }
  else { if (!returning && !FORMS[page] && page !== p) origin[p] = PARENT[p] === 'habits' && page === 'today' || p === 'planner' && page === 'thirty' && id || PARENT[p] === 'planner' && page === 'planner' && what ? sub : ''; if (p === 'planner' && page === p && id && !what) origin[p] = p; form = null; }
  if (['days', 'edit', 'tracker', 'goal', 'thirty', 'guide'].includes(p) || p === 'planner' && (id || S.today) !== seenDay || p === 'settings' && page === 'today') place[p] = 0;
  if (p === 'month' && page !== 'entry') { month = id; opened = ''; place.month = 0; load(); }
  if (p !== page || id !== what) { tapping = 'done'; year = shown = ''; }
  page = p; what = id; draw();
}
/** Out of a page where something is filled in, to where it was opened, or to `to`. */
function leave(to) { const f = form; if (f.below) { form = f.below; page = form.page; what = form.what; draw(true); } else { form = null; go(to || f.back); } }
/** Back on the phone. False: there is nothing to go back to, the app goes to the background. */
function goBack() { if ($('#ask').open) { $('#ask').close(); return true; } if (page === 'entry') { go(form.from); return true; } if (form) { leave(); return true; } if (PARENT[page]) { const to = origin[page] || PARENT[page]; origin[page] = ''; go(to, true); return true; } return false; }
function insets(top, bottom, keys) { document.body.classList.toggle('keys', !!keys); const s = document.documentElement.style; s.setProperty('--top', top + 'px'); s.setProperty('--bottom', bottom + 'px'); }

// ---------- changes ----------
/** True when it was saved. Otherwise the reason is shown, here or where `tell` puts it. */
function act(name, args, tell = say) { const no = Phone.act(name, args.map(a => String(a).replace(name === 'talk' ? /\t/g : /[\t\n\r]/g, ' ')).join('\t')); if (no) { feel('no'); tell(no); return false; } load(); return true; }
/** What the finger feels: Feel.kt. */
const feel = what => { if (S.settings.feel) Phone.feel(what); }, still = matchMedia('(prefers-reduced-motion: reduce)');
/** What can be finished by one tap. */
const news = () => ({ gold: S.gold, ends: S.goals.filter(g => g.finished).length + S.trackers.filter(t => t.last).length });
/** After a tick: the stamp lands, and is felt at that moment. `was`: news() from before. */
function landed(on, was, id) { const is = news(); stamped = on ? id : ''; shining = is.gold && !was.gold; const what = !on ? 'off' : is.ends > was.ends ? 'end' : shining ? 'day' : 'on'; if (on && !still.matches) setTimeout(feel, 85, what); else feel(what); }
/** Takes the last change back. */
const undo = () => act('undo', []);
let timer;
function say(text, undo) {
  const t = $('#toast'); clearTimeout(timer); t.innerHTML = html`<span class="grow words" dir="auto">${text}</span>${undo && html`<button>Undo</button>`}`; t.hidden = false;
  if (undo) t.querySelector('button').onclick = () => { t.hidden = true; undo(); draw(true); };
  timer = setTimeout(() => t.hidden = true, undo ? 8000 : 4500);
}
/** The window for questions, empty: nothing stays in it from what was open before. */
function cleared() { const d = $('#ask'); if (d.open) d.close(); d.onclose = d.onclick = d.onmousedown = d.oninput = d.onchange = d.onkeydown = d.onsubmit = null; d.className = ''; d.removeAttribute('aria-label'); d.innerHTML = ''; return d; }
function ask(title, value, button, done, number) {
  const d = cleared();
  d.innerHTML = html`<form><label><b>${title}</b><input dir="auto" autocomplete="off" maxlength="80" value="${value}" ${number && html`inputmode="numeric" placeholder="${number}"`}></label><div class="red" role="alert"></div><div class="row"><button type="button" class="other">Cancel</button><button class="main">${button}</button></div></form>`;
  d.querySelector('.other').onclick = () => d.close();
  d.querySelector('form').onsubmit = e => { e.preventDefault(); if (done(d.querySelector('input').value, no => d.querySelector('.red').textContent = no)) { d.close(); draw(true); } };
  d.showModal(); const i = d.querySelector('input'); i.focus(); i.select();
}
const DO = {
  back: goBack, add: () => Phone.add(), pin: () => Phone.pin(), save: () => Phone.save(), open: () => Phone.open(), messages: () => Phone.messages(), seen: () => { Phone.seen(); load(); draw(true); },
  addCategory: () => { typed(); ask('Which category?', '', 'Add', (n, no) => { if (!act('addCategory', [n], no)) return false; if (form) form.category = S.categories.at(-1).id; return true; }); },
  saveEntry: () => { typed(); const f = form; if (act('change', [f.id, f.amount, f.word, f.category, f.day])) { go(f.from); say('Saved'); } },
  deleteEntry: () => { const e = find(form.id), from = form.from; if (act('delete', [e.id])) { go(from); say('Deleted', () => act('restore', [e.id, e.day, e.amount, e.word, e.category, e.at])); } },
};
document.addEventListener('click', ev => {
  const b = ev.target.closest('button'); if (!b || !b.isConnected || b.closest('dialog')) return; const d = b.dataset;
  if (b.matches('.chip, .pick, [role=switch]') && d.set !== 'feel') feel('light');
  if (d.go) go(d.go);
  else if (d.do) { const i = d.do.indexOf(':'); DO[i < 0 ? d.do : d.do.slice(0, i)](i < 0 ? '' : d.do.slice(i + 1), b); }
  else if (d.tick) { const [id, p = 0] = d.tick.split(':'), on = S.habits.find(h => h.id === id).marks[p], was = news(); if (act('tick', [id, S.today, on ? 0 : 1, p])) { landed(!on, was, d.tick); draw(true); } }
  else if (d.day) tapDay(b);
  else if (d.month) { month = d.month; opened = ''; load(); draw(); scrollTo(0, 0); }
  else if (d.open) { opened = opened === d.open ? '' : d.open; draw(true); }
  else if (d.category) { typed(); form.category = d.category; draw(true); }
  else if (d.on) { typed(); form.day = d.on; draw(true); }
  else if (d.set) { act('set', [d.set, S.settings[d.set] ? 0 : 1]); if (d.set === 'feel') feel('on'); draw(true); }
  else if (d.rename) { const id = b.closest('[data-id]').dataset.id; ask('New name', b.textContent, 'Save', (n, no) => act('rename' + d.rename, [id, n], no)); }
  else if (d.remove) { const id = b.closest('[data-id]').dataset.id, name = (d.remove === 'Habit' ? S.habits : S.categories).find(x => x.id === id).name;
    if (act('remove' + d.remove, [id])) { draw(true); say(`${name} removed`, undo); } }
});
document.addEventListener('change', ev => {
  if (ev.target.id === 'time' && ev.target.value) act('set', ['remindAt', ev.target.value]);
  if (ev.target.id === 'date' && ev.target.value) { typed(); form.day = ev.target.value; draw(true); }
});
document.addEventListener('input', ev => { if (ev.target.id === 'amount') { ev.target.style.fontSize = ''; fit(); } });
document.addEventListener('keydown', ev => {
  if (page === 'entry' && ev.key === 'Enter' && ev.target.matches('input')) { ev.preventDefault(); DO.saveEntry(); }
  const h = ev.target.closest('.hold'); if (h && (ev.key === 'ArrowUp' || ev.key === 'ArrowDown')) { ev.preventDefault(); const id = h.parentNode.dataset.id, i = S.habits.findIndex(x => x.id === id); if (act('moveHabit', [id, Math.max(0, i + (ev.key === 'ArrowUp' ? -1 : 1))])) { draw(true); $(`[data-id="${CSS.escape(id)}"] .hold`).focus(); } }
});
// moving a habit with the finger on its lines
document.addEventListener('pointerdown', ev => {
  const h = ev.target.closest('.hold'); if (!h) return;
  const li = h.parentNode, all = [...li.parentNode.children], from = all.indexOf(li), high = li.offsetHeight, y = ev.clientY; let to = from;
  h.setPointerCapture(ev.pointerId); li.classList.add('moving');
  h.onpointermove = e => { const by = e.clientY - y; to = Math.max(0, Math.min(all.length - 1, from + Math.round(by / high))); li.style.transform = `translateY(${by}px)`; all.forEach((o, i) => { if (o !== li) o.style.transform = i > from && i <= to ? `translateY(${-high}px)` : i < from && i >= to ? `translateY(${high}px)` : ''; }); };
  h.onpointerup = () => { if (to !== from) act('moveHabit', [li.dataset.id, to]); draw(true); };
  h.onpointercancel = () => draw(true);
});
document.addEventListener('DOMContentLoaded', () => { load(); draw(); });
