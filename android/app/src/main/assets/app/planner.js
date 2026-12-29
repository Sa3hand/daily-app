'use strict';
// The 30-day planner: a page for each day and the table of the 30 days. Points come in halves. Words for each day and a guidance can be added in planner-texts.js.
let P = null, drafts = {}, saving, touched = Date.now(), more = {}, seenDay = '';
const ar = n => String(n).replace(/\.5$/, '٫٥').replace(/\d/g, d => '٠١٢٣٤٥٦٧٨٩'[d]);
/** A number as people type it, also with ٠١٢ or ۰۱۲. */
const number = t => +t.trim().replace(/[٠-٩]/g, c => c.charCodeAt(0) - 0x660).replace(/[۰-۹]/g, c => c.charCodeAt(0) - 0x6f0).replace(/[٫,،]/, '.');
const WEEK = ['یەکشەممە', 'دووشەممە', 'سێشەممە', 'چوارشەممە', 'پێنجشەممە', 'هەینی', 'شەممە'], PRAY = ['بەیانی', 'نیوەڕۆ', 'عەسر', 'ئێوارە', 'عیشا'];
const numbers = d => ar(d.split('-').reverse().join('/'));
/** The words of a day, if there are any. A planner that starts while the one with words runs has them too, by the number of the day. */
const printed = (first, n) => PLANNERS.find(p => first >= p.from && first < plus(p.from, 30))?.days[n - 1];
const planner = d => JSON.parse(Phone.planner(d));
/** The planner to show when none runs today: the last one that was there, else the first one to come. */
const nearest = () => S.planner.all.filter(d => d <= S.today).at(-1) || S.planner.all[0];

// ---------- pieces ----------
const STAR = 'M12 2.8l2.8 5.9 6.4.8-4.7 4.500 1.200 6.400L12 17.300 6.300 20.400l1.200-6.400L2.800 9.500l6.400-.8z';
const eight = html`<svg class="eight" viewBox="0 0 40 40" aria-hidden="true"><rect x="9" y="9" width="22" height="22"/><rect x="9" y="9" width="22" height="22" transform="rotate(45 20 20)"/><circle cx="20" cy="20" r="7"/><circle cx="20" cy="20" r="3"/></svg>`;
const head = (title, small, above, away) => html`<header class="top row">${away ? html`<button class="icon" data-do="back" aria-label="Back">${icon('M9 5l7 7-7 7')}</button>` : eight}<div class="grow">${above && html`<small class="verses">${above}</small>`}<h1>${title}</h1>${small && html`<small>${small}</small>`}</div>${away ? html`<span class="icon"></span>` : eight}</header>`;
const section = (title, worth, body) => html`<section class="sec"><header><h2>${title}</h2>${worth && html`<em>${worth} نمرە</em>`}</header><div>${body}</div></section>`;
const points = (p, all) => html`<div class="pts" role="group">${all.map(n => html`<button class="${P.points[p] === 2 * n && 'on'}" aria-pressed="${yes(P.points[p] === 2 * n)}" ${P.future ? 'disabled' : ''} data-do="points:${p}:${2 * n}">${ar(n)}</button>`)}</div>`;
const star = (i, name) => { const v = P.stars[i]; return html`<button ${P.future ? 'disabled' : ''} aria-label="${name}: ${['بەتاڵ', 'نیوە', 'پڕ'][v]}" data-do="star:${i}"><svg viewBox="0 0 24 24" aria-hidden="true">${v > 0 && html`<path class="f" d="${STAR}" ${v === 1 ? html`style="clip-path:inset(0 0 0 50%)"` : ''}/>`}<path d="${STAR}"/></svg></button>`; };
/** What stands in a line: also what is not saved yet. */
const written = (p, i) => drafts[`${P.day}:${p}:${i}`]?.text ?? P.lines[p][i]?.text ?? '';
const lines = (p, n, title, hint = ' ') => { const all = Math.max(n + (more[P.day + p] || 0), P.lines[p].length); return html`${Array.from({ length: all }, (_, i) => html`<div class="write">${p === 'OWN' ? html`<button class="tick ${P.lines.OWN[i]?.done && 'on'}" role="checkbox" aria-checked="${yes(P.lines.OWN[i]?.done)}" aria-label="${title} ${ar(i + 1)}" data-do="own:${i}"><i></i></button>` : all > 1 && html`<i>${ar(i + 1)}-</i>`}<textarea rows="1" dir="auto" maxlength="300" enterkeyhint="${i < all - 1 ? 'next' : 'done'}" id="${p}${i}" data-w="${p}:${i}" aria-label="${title} ${ar(i + 1)}" placeholder="${hint}">${written(p, i)}</textarea></div>`)}
  ${n > 1 && all < 20 && html`<button class="another" id="more${p}" ${written(p, all - 1) ? '' : 'hidden'} data-do="more:${p}">دێڕێکی تر</button>`}`; };

// ---------- the pages ----------
const dayPage = () => {
  seenDay = P.day;
  const t = printed(P.first, P.number), d = date(P.day), free = d.getDay() === 4 || d.getDay() === 5, names = [P.sister ? 'هاندان' : 'مزگەوت', 'کاتی خۆی', 'خشوع'], end = plus(P.first, 29);
  const step = (to, name, path) => html`<button class="icon" ${to ? html`data-go="planner/${to}"` : 'disabled'} aria-label="${name}">${icon(path)}</button>`;
  return html`${head('پلانەری ڕۆژانەم', '', 'بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ')}
    <div class="daynav">${step(P.day > P.first ? plus(P.day, -1) : '', 'ڕۆژی پێشوو', 'M9 5l7 7-7 7')}<b>ڕۆژی ${ar(P.number)}، ${WEEK[d.getDay()]}، ${numbers(P.day)}</b>${step(P.day < end ? plus(P.day, 1) : '', 'ڕۆژی داهاتوو', 'M15 5l-7 7 7 7')}</div>
    <div class="ways">${P.day !== S.today && S.planner.first && html`<button data-go="planner/${S.today}">ئەمڕۆ</button>`}<button data-go="thirty/${P.first}">هەر ٣٠ ڕۆژەکە</button>${PLANNERS[0]?.guide && html`<button data-go="guide">ڕێنمایی</button>`}</div>
    ${P.day === S.today && S.planner.yesterday === 0 && html`<button class="tell2" data-go="planner/${S.yesterday}">دوێنێ هێشتا بەتاڵە</button>`}
    ${P.day < S.today && (P.paper != null || P.canPaper) && html`<button class="tell2" data-do="paper">${P.paper != null ? html`تەنها کۆی نمرەکە لە کاغەزەوە: ${ar(P.paper / 2)}` : 'تەنها کۆی نمرەکە لە کاغەزەوە بنووسە'}</button>`}
    ${t && html`<section class="message"><b>ئەمڕۆ دەمەوێت پێت بڵێم</b><p>${t.say}</p></section>`}
    ${section('نوێژەکانم', ar(75), html`<div class="pray names"><span></span>${names.map(n => html`<span>${n}</span>`)}</div>${PRAY.map((n, i) => html`<div class="pray"><b>${n}</b>${names.map((x, j) => star(3 * i + j, `${n}، ${x}`))}</div>`)}<p class="foot">تێبینی: هەر ئەستێرەیەک ٥ نمرەیە</p>`)}
    ${section('سەعیکردنی فێرگە', ar(30), html`<div class="row"><span class="grow">کاتژمێر: ١:٠٠ تا ١:٣٠</span>${free && html`<span class="rest">پشوو</span>`}</div>${points('STUDY', [10, 15, 20, 25, 30])}`)}
    ${section('قورئان', 'هەر بەشێک ٥', html`<div>٢ دێڕ لەبەرکردن</div>${points('LEARN', [2.5, 5])}<div style="margin-top:10px">٥ لاپەڕە خوێندنەوە</div>${points('READ', [1, 2, 3, 4, 5])}`)}
    ${[['FAMILY', 'چاکەکاری لەگەڵ خێزانم'], ['PEOPLE', 'چاکەکاری لەگەڵ خەڵکیدا']].map(([p, n]) => section(n, ar(20), html`${lines(p, 3, n)}${points(p, [5, 10, 15, 20])}`))}
    ${section('بەردەوامی لە سڕینەوەی کارە هەڵەکەی ژیانم', ar(20), html`${lines('WRONG', 1, 'کارە هەڵەکە', P.wrong || 'کارە هەڵەکە')}${points('WRONG', [5, 10, 15, 20])}`)}
    ${section('کارە تایبەتەکانی ئەمڕۆی خۆم', ar(20), html`${lines('OWN', 5, 'کاری تایبەت')}${points('OWN', [5, 10, 15, 20])}`)}
    ${section('پێنج خاڵ کە شوکرانەی خوای لەسەر دەکەم لە ئەمڕۆدا', ar(5), html`${lines('THANKS', 5, 'شوکرانە')}${points('THANKS', [1, 2, 3, 4, 5])}`)}
    ${t && html`<div class="verse"><p lang="ar">${t.verse}</p><small lang="ar">${t.place}</small></div>`}
    ${section('لەگەڵ خودا باسی دەکەم', '', html`<div class="talk"><span class="probe" aria-hidden="true">ا</span><textarea dir="auto" id="talk" data-w="talk" aria-label="لەگەڵ خودا باسی دەکەم" placeholder="لێرە بنووسە">${drafts[P.day + ':talk']?.text ?? P.talk}</textarea></div>`)}`;
};
const table = (first, away) => {
  P = planner(first); const near = (to, name, path) => html`<button class="icon" ${to ? html`data-go="thirty/${to}"` : 'disabled'} aria-label="${name}">${icon(path)}</button>`, left = P.days.filter(d => d.future || d.day === S.today && !d.sum).length;
  return html`${head('چۆنیەتی حساباتی هەر ٣٠ ڕۆژەکەت', 'هەر ڕۆژێک ٢٠٠ نمرەت هەیە. کۆی نمرەی ٣٠ ڕۆژەکە دەگاتە ٦٠٠٠ نمرە.', '', away)}
    <div class="daynav">${P.earlier || P.later ? near(P.earlier, 'پلانەری پێشوو', 'M9 5l7 7-7 7') : ''}<b>${numbers(P.first)} تا ${numbers(plus(P.first, 29))}</b>${P.earlier || P.later ? near(P.later, 'پلانەری داهاتوو', 'M15 5l-7 7 7 7') : ''}</div>
    <div class="t30">${P.days.map((d, i) => html`<button class="${d.day === S.today && 'now'} ${d.future && 'later'}" data-go="planner/${d.day}"><span>ڕۆژی ${ar(i + 1)}</span><b>${d.future || d.day === S.today && !d.sum ? '' : ar(d.sum / 2)}</b></button>`)}</div>
    <div class="two"><div>کۆی نمرەی ٣٠ ڕۆژ<b>${ar(P.total / 2)}</b><small>لە ٦٠٠٠</small></div><div>نمرەی مانگ<b>${ar(Math.floor(P.mark / 10))}${P.mark % 10 > 0 && `٫${ar(P.mark % 10)}`}</b><small>لە ١٠٠</small></div></div>
    ${(left > 0 || P.empty > 0) && html`<p class="until">${left > 0 && 'تا ئێستا'}${left > 0 && P.empty > 0 && '، '}${P.empty > 0 && `${ar(P.empty)} ڕۆژ بەتاڵە`}</p>`}
    ${P.over && html`<div class="verse"><p lang="ar">الْحَمْدُ لِلَّهِ رَبِّ الْعَالَمِينَ</p></div>${!P.later && html`<p style="margin-top:18px"><button class="main" data-go="plannerForm">پلانەری نوێ دەست پێ بکە</button></p>`}`}`;
};
Object.assign(PAGES, {
  planner: () => {
    if (!S.planner.any) return html`${head('پلانەری ڕۆژانەم')}<p style="margin:20px 0"><button class="main" data-go="plannerForm">پلانەری نوێ دەست پێ بکە</button></p>`;
    if (!what && S.planner.first) what = S.today;
    if (what) { P = planner(what); if (P.first) return dayPage(); what = ''; return PAGES.planner(); }
    return table(nearest());
  },
  thirty: () => S.planner.all.includes(what) ? table(what, true) : go('planner'),
  guide: () => PLANNERS[0]?.guide ? html`${head('ڕێنمایی', '', '', true)}${PLANNERS[0].guide.map(g => section(g.title, '', g.text.split('\n').map(t => html`<p>${t}</p>`)))}` : go('planner'),

  plannerForm: () => { const f = form, after = !f.id && S.planner.any ? plus(S.planner.all.at(-1), 30) : '', printedNow = [...PLANNERS.map(p => p.from).filter(d => S.today >= d && S.today < plus(d, 30) && (f.id === d || !S.planner.all.includes(d))), ...(after ? [after] : [])], same = S.habits.map(h => [h, h.link ? '' : guess(h.name).like]).filter(([, l], i, a) => l && !(l === 'MOSQUE' && f.sister) && a.findIndex(x => x[1] === l) === i); return html`${back('Your planner')}
    <p>30 days with stars and points for prayers, study and good deeds, a table of the 30 days, and a page where you talk to God.</p>
    <h2>Who fills it in?</h2><div class="chips"><button class="chip" aria-pressed="${yes(!f.sister)}" data-do="sister:">Brother</button><button class="chip" aria-pressed="${yes(f.sister)}" data-do="sister:1">Sister</button></div>
    <p class="soft" style="margin-top:10px">The first star is ${f.sister ? 'encouraging others to pray' : 'the mosque'}.</p>
    ${firstDay([...printedNow.map(d => [d, long(d)]), [S.today, 'Today'], [plus(S.today, 1), 'Tomorrow']])}
    <p class="soft" style="margin-top:10px">30 days, until ${until(plus(f.from, 29))}.${PLANNERS.length > 0 && !printed(f.from, 1) && ' There are no words for each day in these 30 days.'}</p>
    ${!f.id && same.length > 0 && html`<h2>One tick for both?</h2><p class="soft">These habits look the same as a part of the planner. Then you tick them only once.</p>${same.map(([h, l]) => html`<button class="pick ${f.links[h.id] && 'on'}" role="checkbox" aria-checked="${yes(f.links[h.id])}" data-do="same:${h.id}:${l}">${seal}<span class="words"><bdi>${h.name}</bdi><span class="soft small below">${LINKS[l]}${l === 'MOSQUE' && h.parts < 2 && '. It gets five ticks a day, one for each prayer'}</span></span></button>`)}`}
    <p style="margin-top:26px"><button class="main" data-do="savePlanner">${f.id ? 'Save' : 'Start'}</button></p>`; },
});
FORMS.plannerForm = id => ({ id, sister: S.planner.sister, links: {}, from: id || PLANNERS.map(p => p.from).find(d => S.today >= d && S.today < plus(d, 30) && !S.planner.any) || (S.planner.any ? planner(S.planner.all.at(-1)).next : S.today) });

/** The sum stays in sight at the bottom. */
const sumBar = () => P && P.day === what && html`<div class="sum"><span class="grow">کۆ نمرەی ئەمڕۆم</span><b>${ar(P.sum / 2)}</b><span>لە ٢٠٠</span></div>`;
const plannerToday = () => { const p = S.planner;
  if (p.on === null) return html`<div class="tell"><b>Do you want a 30-day planner?</b><p>Stars and points for prayers, study and good deeds. It is in Kurdish.</p><div class="row"><button class="other" data-go="plannerForm">Show the planner</button><button class="link" data-do="noPlanner">No, thanks</button></div></div>`;
  if (!p.on || !p.any) return '';
  if (p.first) return html`<button class="goal" data-go="planner/${S.today}"><span class="row"><b class="grow name">Planner</b><b class="do">${p.sum / 2} of 200</b></span><span class="bar"><i style="width:${p.sum / 4}%"></i></span><span class="soft small">Day ${p.number} of 30${p.yesterday === 0 && '. Yesterday is still empty'}</span></button>`;
  const first = nearest(); if (first > S.today) return html`<button class="goal" data-go="planner"><span class="row"><b class="grow name">Planner</b><span class="soft">starts on ${until(first)}</span></span></button>`;
  const x = planner(first); return S.today < plus(first, 44) && html`<div class="tell"><b>Your planner is over</b><p>The mark of the 30 days is ${x.mark / 10} of 100.${x.empty > 0 && ` ${many(x.empty, 'day')} ${x.empty === 1 ? 'is' : 'are'} empty.`}</p><div class="row"><button class="other" data-go="plannerForm">Start the next one</button><button class="link" data-go="thirty/${first}">Look at it</button></div></div>`; };
const plannerSettings = () => html`<button class="row set" role="switch" aria-checked="${yes(S.planner.on)}" data-do="plannerOn"><b class="grow">The 30-day planner</b><span class="switch"><i></i></span></button>
  ${S.planner.on && S.planner.any && html`<button class="row set" data-go="plannerForm/${S.planner.first || nearest()}"><b class="grow">First day, brother or sister</b><span class="icon right">${icon('M9 5l7 7-7 7')}</span></button>`}`;

// ---------- writing: saved shortly after the last letter, when leaving, and when the app goes away ----------
/** Saves what was written and not saved yet. What could not be saved stays in its place. */
function flush() { clearTimeout(saving); for (const [k, d] of Object.entries(drafts)) { const [day, p, i] = k.split(':'); if (!(p === 'talk' ? act('talk', [day, d.text]) : act('write', [day, p, i, d.done ? 1 : 0, d.text]))) break; if (drafts[k] === d) delete drafts[k]; } }
const writing = () => page === 'planner' && document.activeElement?.dataset.w;
document.addEventListener('input', ev => {
  touched = Date.now(); const e = ev.target, w = e.dataset.w; if (!w || !P) return; const [p, i] = w.split(':');
  if (p !== 'talk' && /[\n\r]/.test(e.value)) e.value = e.value.replace(/[\n\r]+/g, ' ');
  drafts[`${P.day}:${w}`] = { text: e.value, done: !!P.lines[p]?.[i]?.done }; clearTimeout(saving); saving = setTimeout(flush, 800);
  const m = $('#more' + p); if (m) m.hidden = ![...document.querySelectorAll(`[data-w^="${p}:"]`)].at(-1).value.trim();
});
document.addEventListener('focusout', ev => { if (ev.target.dataset.w) flush(); });
document.addEventListener('visibilitychange', () => { if (document.hidden) flush(); });
document.addEventListener('keydown', ev => { const w = ev.target.dataset.w; if (ev.key !== 'Enter' || !w || w === 'talk') return; ev.preventDefault(); const [p, i] = w.split(':'), next = document.getElementById(p + (+i + 1)); if (next) next.focus(); else ev.target.blur(); });
document.addEventListener('click', () => touched = Date.now(), true);
/** A new day: who left the page open and comes back after hours wants today, not yesterday. Who is still writing stays. */
function newDay(was) { if (page === 'planner' && what === was && S.today !== was && !writing() && Date.now() - touched > 2 * 36e5) { what = ''; place.planner = 0; } }

/** The lines to write on lie under the words, whatever size the letters have on this phone. */
function rule() { const p = $('.probe'); if (p) $('#talk').style.setProperty('--row', p.getBoundingClientRect().height + 'px'); }
const mark = (name, args, on) => { flush(); if (act(name, [P.day, ...args])) { feel(on ? 'on' : 'off'); draw(true); } };
Object.assign(DO, {
  star: i => mark('star', [Math.floor(i / 3), i % 3, [2, 0, 1][P.stars[i]]], P.stars[i] !== 1),
  points: a => { const [p, n] = a.split(':'); mark('points', [p, P.points[p] === +n ? 0 : n], P.points[p] !== +n); },
  own: i => { flush(); P = planner(P.day); const l = P.lines.OWN[i]; mark('write', ['OWN', i, l?.done ? 0 : 1, l?.text || ''], !l?.done); },
  more: p => { flush(); more[P.day + p] = (more[P.day + p] || 0) + 1; draw(true); [...document.querySelectorAll(`[data-w^="${p}:"]`)].at(-1).focus(); },
  paper: () => ask('Total of this day, from the paper', P.paper != null ? P.paper / 2 : '', 'Save', (t, no) => { const n = number(t); if (!t.trim()) return act('paper', [P.day, '-'], no); if (!(n >= 0 && n <= 200)) { no('Write a number from 0 to 200.'); return false; } return act('paper', [P.day, Math.round(2 * n)], no); }, '185'),
  sister: v => change('sister')(!!v),
  same: a => { typed(); const [id, l] = a.split(':'); if (form.links[id]) delete form.links[id]; else form.links[id] = l; draw(true); },
  savePlanner: () => { const f = form; if (f.id ? f.from !== f.id && !act('movePlanner', [f.id, f.from]) : !act('startPlanner', [f.from])) return; if (f.sister !== S.planner.sister) act('set', ['sister', f.sister ? 1 : 0]);
    for (const [id, l] of Object.entries(f.links)) if (!(l === 'MOSQUE' && f.sister)) act('setHabit', [id, l === 'MOSQUE' || habit(id).parts > 1 ? 1 : 0, l, habit(id).always ? 1 : 0]);
    if (f.id) leave(); else { form = null; go('planner'); } say(f.id ? 'Saved' : 'Started'); },
  noPlanner: () => { if (act('set', ['planner', 0])) { draw(true); say('You find it in Settings when you want it'); } },
  plannerOn: () => { if (!S.planner.on && !S.planner.any) go('plannerForm'); else if (act('set', ['planner', S.planner.on ? 0 : 1])) draw(true); },
});
