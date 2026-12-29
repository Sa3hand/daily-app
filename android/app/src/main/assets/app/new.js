'use strict';
// The page "New": a name, how long, Start. It comes up from below. Also the window for days that do not count.
/** What stands on it. It stays until it is started, also when the page is closed in between. */
let N = null;
const SOME = ['Quran', 'Walk', 'Drink water', 'Sleep early', 'The five prayers', 'Read'];
const same = (a, b) => a.trim().toLowerCase() === b.trim().toLowerCase(), named = n => S.habits.find(h => same(h.name, n));
/** This month until the 15th, then the next one. */
const theMonth = () => { const t = S.today, from = +t.slice(8) <= 15 ? t.slice(0, 8) + '01' : plus(lastDay(t), 1); return { from, days: rest(from), name: date(from).toLocaleDateString('en', { month: 'long' }) }; };
const nothing = () => ({ text: '', got: [], kind: 'day', long: '30', days: 30, much: '', unit: 'pages', title: '', from: S.today, more: false, hand: {}, wish: null });
/** What a habit of this name is: the one that is there, or a guess. A part of the planner is given only once. */
const item = (name, own = {}) => { const old = named(name); if (old) return { name: old.name, old: true, five: old.parts > 1, link: old.link || '' }; const g = guess(name); return { name, five: g.five, link: N.got.some(x => x.link === g.link) ? '' : g.link, ...own }; };
const typedName = () => N.wish?.name ? [item(N.wish.name, N.own)] : [];
const everyone = () => [...N.got, ...typedName().filter(x => !N.got.some(y => same(x.name, y.name)))];
const chip = (on, act, text, off) => html`<button type="button" class="chip" aria-pressed="${yes(on)}" data-n="${act}" ${off && 'disabled'}><bdi>${text}</bdi></button>`;

/** The line that always says what will happen. */
function saying() {
  const f = N, m = f.long === 'month' && theMonth(), from = m ? m.from : f.from, n = m ? m.days : +f.days, all = everyone();
  const link = f.kind === 'day' && all.find(x => x.link && !x.old), both = link ? ` ${all.length > 1 ? link.name + ' has' : 'It has'} one tick together with your planner.` : '';
  if (f.long === 'none') return 'Every day from today, without an end.' + both;
  if (!(n >= 1 && n <= 366 && n % 1 === 0)) return 'Choose 1 to 366 days.';
  const end = until(plus(from, n - 1)), start = from === S.today || m && from < S.today ? 'today' : until(from);
  if (f.kind === 'day') return `Every day from ${start} until ${end}${m && S.trackers.some(t => !t.solo && t.from === m.from && t.days === m.days) ? `, with your other habits of ${m.name}` : ''}.${both}`;
  const much = +f.much; return f.unit && much > 0 ? `About ${unit(Math.ceil(much / n), f.unit)} a day, then you finish on ${end}.` : f.unit ? `How many ${f.unit}?` : `One tick on each day you worked on it, until ${end}.`;
}
function moreOf() {
  const f = N, all = everyone(), one = all.length === 1 && !all[0].old && f.kind === 'day' && all[0], t = S.today, next = +t.slice(8) === 1 ? '' : plus(lastDay(t), 1), links = one ? Object.keys(LINKS).filter(l => (l === 'MOSQUE') === one.five && S.planner.links.includes(l)) : [], days = [[t, 'Today'], [plus(t, 1), 'Tomorrow'], ...(next && next !== plus(t, 1) ? [[next, long(next)]] : [])], other = !days.some(([d]) => d === f.from);
  return [f.long !== 'none' && f.long !== 'month' && html`<h2>First day</h2><div class="chips">${days.map(([d, n]) => chip(f.from === d, 'from:' + d, n))}<label class="chip date" aria-pressed="${yes(other)}">${other ? until(f.from) : 'Another day'}<input type="date" id="first" aria-label="Another day" value="${f.from}"></label></div>`,
    one && html`<h2>How often?</h2><div class="chips">${chip(!one.five, 'often:', 'Once a day')}${chip(one.five, 'often:5', 'The five prayers')}</div>`,
    one && S.planner.on && links.length > 0 && html`<h2>One tick together with your planner?</h2><div class="chips">${chip(!one.link, 'link:', 'No')}${links.map(l => chip(one.link === l, 'link:' + l, LINKS[l]))}</div>`,
    f.kind === 'day' && f.long !== 'none' && f.long !== 'month' && all.length > 1 && html`<h2>A name for all of them</h2><input class="box" id="title" dir="auto" autocomplete="off" maxlength="80" placeholder="${long(f.from)}, ${many(+f.days || 0, 'day')}" value="${f.title}">`].filter(Boolean);
}
/** Draws everything but the name line: who is typing keeps the keyboard. */
function sheet() {
  const f = N, d = $('#ask'), fin = f.kind === 'finish', got = f.got.length > 0 && !fin, m = theMonth(), a = document.activeElement, id = a?.id, at = a?.selectionStart, side = $('.some')?.scrollLeft, more = moreOf();
  const some = [...S.habits.filter(h => !h.always && !S.trackers.some(t => t.is !== 'over' && t.habits.some(x => x.id === h.id))).map(h => h.name), ...SOME.filter(n => !named(n))].filter(n => !f.got.some(x => same(x.name, n)));
  $('#got').innerHTML = got ? html`<div class="chips got">${f.got.map((x, i) => html`<button type="button" class="chip" data-n="drop:${i}" aria-label="Take ${x.name} away"><bdi>${x.name}</bdi></button>`)}</div>` : '';
  $('#what').placeholder = got ? 'One more' : 'What do you want to do?';
  $('#rest').innerHTML = html`${!fin && some.length > 0 && html`<div class="some">${some.map(n => html`<button type="button" class="chip" data-n="add:${n}"><bdi>${n}</bdi></button>`)}</div>`}
    <div class="half">${chip(!fin, 'kind:day', 'Every day')}${chip(fin, 'kind:finish', 'To finish', everyone().length > 1)}</div>
    ${fin && html`<div class="much"><input class="box num" id="much" inputmode="numeric" autocomplete="off" maxlength="7" aria-label="How many?" placeholder="300" value="${f.unit ? f.much : ''}" ${!f.unit && 'disabled'}>${chip(f.unit === 'pages', 'unit:pages', 'Pages')}${chip(f.unit === 'lessons', 'unit:lessons', 'Lessons')}${chip(!f.unit, 'unit:', 'No number')}</div>`}
    <h2>For how long?</h2><div class="chips">${(fin ? [['20', '20 days'], ['30', '30 days'], ['40', '40 days']] : [['none', 'No end'], ['30', '30 days'], ['month', m.name]]).map(([k, n]) => chip(f.long === k, 'long:' + k, n))}${chip(f.long === 'other', 'long:other', 'Other')}
    ${f.long === 'other' && html`<label class="row count"><input class="box num" id="count" inputmode="numeric" autocomplete="off" maxlength="3" aria-label="How many days?" value="${f.days}"> days</label>`}</div>${f.more && more}`;
  $('#say').textContent = saying(); $('#say').classList.remove('red'); $('#more').textContent = f.more ? 'Less' : 'More'; $('#more').hidden = !more.length;
  if (side) $('.some').scrollLeft = side;
  const e = id && id !== a?.id || id && !a.isConnected ? $('#' + id) : null; if (e && d.contains(e)) { e.focus(); try { e.setSelectionRange(at, at); } catch { } }
}
const setDays = n => { N.days = n; const s = String(n); N.long = (N.kind === 'day' ? ['30'] : ['20', '30', '40']).includes(s) ? s : 'other'; };
/** What the line says is taken over, but never against what was chosen by hand. */
function understand() {
  const f = N, w = f.wish = JSON.parse(Phone.wish(f.text)); if (!f.hand.kind) f.kind = w.finish ? 'finish' : 'day';
  if (!f.hand.much) { f.much = w.much || ''; if (w.much) f.unit = w.unit; }
  if (!f.hand.long) setDays(w.days || 30);
  if (!f.text.trim()) f.own = {};
}
const take = name => { if (!N.got.some(x => same(x.name, name))) N.got.push(item(name, N.own)); N.own = {}; };
const NEW = {
  add: n => { N.own = {}; take(n); },
  drop: i => N.got.splice(i, 1),
  kind: k => { const f = N; f.kind = k; f.hand.kind = true; if (k === 'finish') { if (f.got.length) { f.text = $('#what').value = f.got.pop().name; f.wish = JSON.parse(Phone.wish(f.text)); } if (f.long === 'none' || f.long === 'month') f.days = 30; } if (f.long !== 'none' && f.long !== 'month' || k === 'finish') setDays(f.days); },
  unit: u => { N.unit = u; N.hand.much = true; },
  long: k => { N.long = k; N.hand.long = true; if (+k) N.days = +k; else if (k === 'other') N.days = ''; },
  from: d => { N.from = d; }, often: v => { N.own = { ...N.own, five: !!v, link: '' }; own(); }, link: l => { N.own = { ...N.own, link: l }; own(); }, more: () => { N.more = !N.more; },
};
/** One habit that was tapped, not written, is changed too. */
const own = () => { if (N.got.length === 1 && !N.wish?.name) { N.got[0] = { ...N.got[0], ...N.own }; N.own = {}; } };
function start() {
  const f = N, m = f.long === 'month' && theMonth(), from = m ? m.from : f.long === 'none' ? S.today : f.from, no = t => { const s = $('#say'); s.textContent = t; s.classList.add('red'); };
  if (!(f.kind === 'finish' ? act('addGoal', [f.hand.kind && !f.much ? f.wish?.name || '' : f.wish?.bare || '', from, f.days, f.unit ? f.much || 0 : '-', f.unit], no) : act('start', [from, m ? m.days : f.long === 'none' ? '-' : f.days, m ? m.name : f.title, m ? 1 : 0, ...everyone().flatMap(x => [x.name, x.five ? 1 : 0, x.link || '-'])], no))) return;
  N = null; $('#ask').close(); feel('on'); go(from > S.today ? 'habits' : 'today'); say(from > S.today ? `It starts on ${until(from)}` : 'Started', undo);
}
DO.new = () => {
  N ||= nothing(); if (N.from < S.today) N.from = S.today; const d = cleared(); d.className = 'sheet'; d.setAttribute('aria-label', 'New');
  d.innerHTML = html`<div class="page"><div id="got"></div><input class="box" id="what" dir="auto" autocomplete="off" autocapitalize="sentences" enterkeyhint="done" maxlength="80" aria-label="What do you want to do?" value="${N.text}" autofocus><div id="rest"></div></div>
    <div class="start"><p class="soft" id="say" role="status"></p><div class="row"><button type="button" class="link" id="more" data-n="more"></button><button type="button" class="main grow" id="start">Start</button></div></div>`;
  d.onmousedown = e => { if (e.target.closest('button')) e.preventDefault(); };          // the keyboard stays open
  d.onclick = e => { const b = e.target.closest('button'); if (!b) { if (e.target === d && e.clientY < d.getBoundingClientRect().top) d.close(); return; } if (b.id === 'start') return start(); const i = b.dataset.n.indexOf(':'); feel('light'); NEW[i < 0 ? b.dataset.n : b.dataset.n.slice(0, i)](i < 0 ? '' : b.dataset.n.slice(i + 1)); sheet(); if (b.dataset.n === 'long:other') $('#count').focus(); };
  d.oninput = e => { const f = N, i = e.target; if (i.id === 'what') { f.text = i.value; understand(); sheet(); } else if (i.id === 'much') { f.much = i.value; f.hand.much = true; } else if (i.id === 'count') f.days = i.value; else if (i.id === 'title') f.title = i.value; $('#say').textContent = saying(); $('#say').classList.remove('red'); };
  d.onchange = e => { if (e.target.id === 'first' && e.target.value) { N.from = e.target.value; sheet(); } };
  d.onkeydown = e => { if (e.key !== 'Enter' || !e.target.matches('input')) return; e.preventDefault(); const f = N;
    if (e.target.id !== 'what' || f.kind === 'finish') return f.kind === 'finish' && f.unit && !+f.much ? $('#much').focus() : e.target.blur();
    if (!f.wish?.name) return e.target.blur(); if (f.wish.days) f.hand.long = true; take(f.wish.name); f.text = e.target.value = ''; f.wish = null; feel('light'); sheet(); };
  d.onclose = () => { if (!d.open) cleared(); };
  sheet(); d.showModal(); const w = $('#what'); w.focus(); w.setSelectionRange(99, 99);
};

// ---------- days that do not count ----------
const named2 = d => d === S.today ? 'Today' : date(d).toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' }).replace(/^(\w+) /, '$1, ');
DO.dayOff = () => {
  const d = cleared(), f = { from: S.today, to: S.today }, pick = (id, label) => html`<div class="row"><span class="which">${label}</span><label class="chip date grow">${named2(f[id])}<input type="date" id="off-${id}" aria-label="${label}" value="${f[id]}"></label></div>`;
  const show = () => d.innerHTML = html`<form><b>Days that do not count</b><p>Nothing is missed on these days. What you do anyway still counts.</p>${pick('from', 'From')}${pick('to', 'Until')}<div class="red" role="alert"></div><div class="row"><button type="button" class="other">Cancel</button><button class="main">OK</button></div></form>`;
  show(); d.onclick = e => { if (e.target.closest('.other')) d.close(); };
  d.onchange = e => { if (!e.target.value) return; const k = e.target.id.slice(4); f[k] = e.target.value; if (f.to < f.from) f[k === 'to' ? 'from' : 'to'] = f[k]; show(); };
  d.onsubmit = e => { e.preventDefault(); if (!act('off', [f.from, f.to, 1], no => d.querySelector('.red').textContent = no)) return; d.close(); feel('light'); draw(true); if (f.from > S.today || f.to < S.today) say(f.from === f.to ? `${long(f.from)} does not count` : `${long(f.from)} until ${long(f.to)} do not count`, undo); };
  d.showModal();
};
DO.countAgain = () => { if (act('off', [S.today, S.off, 0])) { feel('light'); draw(true); say(S.off ? 'Saved' : 'Today counts again', undo); } };
const offToday = () => S.off ? html`<div class="tell row"><span class="grow"><b>Today does not count</b>${S.off > S.today && html`, until ${long(S.off)}`}</span><button class="link" data-do="countAgain">Count again</button></div>` : '';
const offLink = () => !S.off && S.groups.length > 0 && html`<p><button class="quiet" data-do="dayOff">Ill or travelling today?</button></p>`;
