"""Do the pages behave, and how do they look? A real browser at the size of a Pixel 9 Pro, with the app's real counting behind them.
python check/pages.py            starts the page server itself; pictures go to tools/pictures"""
import base64, json, subprocess, sys, time, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
sys.path.insert(0, str(Path(__file__).parent)); sys.stdout.reconfigure(encoding='utf-8')
from edge import Browser
ROOT = Path(__file__).parent.parent; OUT = ROOT / 'tools/pictures'; OUT.mkdir(parents=True, exist_ok=True); PORT = 8932; bad = []; count = [0]
JS = """const wait = ms => new Promise(r => setTimeout(r, ms)); const $$ = s => [...document.querySelectorAll(s)];
const named = (t, root = document) => [...root.querySelectorAll('button')].find(b => (b.getAttribute('aria-label') || b.textContent).trim() === t) || (() => { throw new Error('no button: ' + t) })();
const press = async t => { named(t).click(); await wait(30); }; const text = () => document.querySelector('#page').innerText.replace(/\\s+/g, ' ');
const type = async v => { const i = document.querySelector('dialog[open] input'); i.value = v; i.form.requestSubmit(); await wait(30); };
const fill = async (id, v) => { const i = $('#' + id); i.focus(); i.value = v; i.dispatchEvent(new Event(i.type === 'date' ? 'change' : 'input', { bubbles: true })); await wait(30); };
const tap = async (t, n = 0) => { const b = $$('main button').filter(b => b.innerText.replace(/\\s+/g, ' ').includes(t))[n]; if (!b) throw new Error('nothing to tap: ' + t); b.click(); await wait(30); };
const toast = () => $('#toast').hidden ? '' : $('#toast').innerText; const on = t => named(t).getAttribute('aria-pressed') === 'true';
const D = $('#ask'), tapN = async t => { named(t, D).click(); await wait(20); }, chosen_ = () => [...D.querySelectorAll('[aria-pressed=true]')].map(b => b.innerText.trim()), says = () => $('#say').textContent, line = async v => { const i = $('#what'); i.focus(); i.value = v; i.dispatchEvent(new Event('input', { bubbles: true })); await wait(20); }, enter = async () => { document.activeElement.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })); await wait(20); };
const news_ = async (...names) => { DO.new(); for (const n of names) { await line(n); await enter(); } }, felt_ = async f => { felt.length = 0; await f(); await wait(120); return felt.join(); };
"""
# everything that is wider than the page, cut, too small for a finger, or without a name
FAULTS = """await Promise.all(document.getAnimations().map(a => a.finished)); const w = document.documentElement.clientWidth, out = [];
for (const e of document.querySelectorAll('main *, #foot *, dialog[open] *, #toast:not([hidden]) *')) { if (e.closest('svg, .some') || e.matches('.lines, .frame, .foil')) continue; const r = e.getBoundingClientRect(); if (!r.width) continue;
  if (r.right > w + 1 || r.left < -1) out.push('outside: ' + e.className + ' ' + e.textContent.slice(0, 40)); if (e.scrollWidth > e.clientWidth + 1 && !e.matches('input, .moving, #rest') && getComputedStyle(e).display !== 'inline' && !e.closest('.note') && !e.querySelector(':scope > .icon.right')) out.push('cut: ' + e.className + ' ' + e.textContent.slice(0, 40)); }
for (const e of document.querySelectorAll('.note .big, .note .num')) { const r = e.getBoundingClientRect(), n = e.closest('.note').getBoundingClientRect(); const c = document.createRange(); c.selectNodeContents(e); if (c.getBoundingClientRect().right > n.right - 6) out.push('over the edge of the note: ' + e.textContent); }
for (const e of document.querySelectorAll('button, main input, label.chip')) { const r = e.getBoundingClientRect(); if (!r.width || e.closest('dialog:not([open])')) continue; if (r.height < 43.5 || r.width < 43.5) out.push(`small ${r.width | 0}x${r.height | 0}: ` + (e.getAttribute('aria-label') || e.textContent)); if (!(e.getAttribute('aria-label') || e.textContent || e.closest('label')?.textContent || '').trim()) out.push('no name: ' + e.outerHTML.slice(0, 80)); }
return [...new Set(out)].slice(0, 6);"""

class Page:
    def __init__(self, name, book='example', dark=False, large=1.0, wide=412, high=915, below=24):
        self.name = name; self.e = BROWSER.page(f'http://127.0.0.1:{PORT}/{name}/{book}/index.html', wide, high, dark=dark); self.e.js(f'insets(42, {below}); await document.fonts.ready; fit()')
        if large != 1: self.e.js("const grow = () => { for (const e of document.querySelectorAll('body, body *')) { if (e.dataset.big || e.closest('svg')) continue; e.dataset.now = getComputedStyle(e).fontSize; } for (const e of document.querySelectorAll('[data-now]')) { e.style.fontSize = parseFloat(e.dataset.now) * %s + 'px'; e.dataset.big = 1; delete e.dataset.now; } }; const old = draw; draw = k => { old(k); grow(); fit(); rule(); }; draw();" % large)
    def __enter__(self): return self
    def __exit__(self, *x):
        self.is_('no mistakes in the page', self.e.errors, []); self.e.close()
    def do(self, code): return self.e.js(JS + code)
    def is_(self, what, got, want):
        count[0] += 1
        if got != want: bad.append(self.name); print(f'BAD  {self.name}: {what}\n     got  {json.dumps(got, ensure_ascii=False)}\n     want {json.dumps(want, ensure_ascii=False)}')
    def look(self, what, whole=False):
        self.is_('nothing cut or too small on ' + what, self.do(FAULTS), []); self.e.shot(OUT / f'{self.name}-{what}.png')

def money():
    with Page('money') as p:
        p.is_('today', p.do("return ['12,500', '412,000 this month', 'Lunch', 'Bread and fruit'].map(t => text().includes(t))"), [True] * 4)
        p.is_('Add opens the entry window', p.do("await press('Add spending'); return said"), ['add'])
        p.do("[...$$('.list button')].find(b => b.textContent.includes('Taxi')).click(); await wait(30)"); p.look('entry')
        p.is_('a change is saved and counted', p.do("$('#amount').value = '4,500'; $('#word').value = 'Taxi home'; await press('Home'); await press('Save'); return [$('.big').textContent, text().includes('Taxi home'), text().includes('Home')]"), ['13,500', True, True])
        p.is_('no amount is refused and nothing is lost', p.do("[...$$('.list button')].find(b => b.textContent.includes('Taxi home')).click(); $('#amount').value = ''; await press('Yesterday'); const kept = $('#word').value; await press('Save'); return [page, kept, $('#toast').innerText.includes('amount')]"), ['entry', 'Taxi home', True])
        p.is_('moved to yesterday', p.do("$('#amount').value = '4k'; await press('Save'); return [page, $('.big').textContent, text().includes('Taxi home')]"), ['today', '9,000', False])
        p.is_('deleted', p.do("[...$$('.list button')].find(b => b.textContent.includes('Lunch')).click(); await press('Delete'); return [$('.big').textContent, text().includes('Lunch')]"), ['4,000', False]); p.look('undo')
        p.is_('and brought back', p.do("await press('Undo'); return [$('.big').textContent, text().includes('Lunch')]"), ['9,000', True])
        p.is_('a new category is chosen at once', p.do("[...$$('.list button')].find(b => b.textContent.includes('Lunch')).click(); $('#word').value = 'Lunch with Ali'; await press('New'); await type('Friends'); return [$('[aria-pressed=true]').textContent, $('#word').value]"), ['Friends', 'Lunch with Ali'])
        p.is_('the same name is refused in the window', p.do("await press('New'); await type('friends'); const t = $('dialog .red').textContent; await press('Cancel'); return t.includes('already')"), True)
        p.is_('Back leaves without saving', p.do("goBack(); return [page, text().includes('Lunch with Ali'), goBack()]"), ['today', False, False])
def month():
    with Page('month') as p:
        p.do("await press('Month')"); p.is_('December', p.do("return [$('h1').textContent, $('.big').textContent, $$('.cat').length]"), ['December', '412,000', 6]); p.look('december')
        p.is_('a category opens', p.do("$('[data-open=food]').click(); await wait(30); return $$('.inside button').length"), 2); p.look('open')
        p.is_('an entry of it comes back to the same place', p.do("$('.inside button').click(); await wait(30); goBack(); return [page, $$('.inside button').length]"), ['month', 2])
        p.is_('November', p.do("await press('Month before'); return [$('h1').textContent, $('.big').textContent, named('Next month').disabled, named('Month before').disabled, text().includes('28 of 30')]"), ['November', '486,250', False, False, True]); p.look('november')
        p.do("scrollTo(0, 9999); await wait(50)"); p.look('november-down')
        p.is_('October has no spending', p.do("await press('Month before'); return [$('h1').textContent, named('Month before').disabled, text().includes('No spending written in October')]"), ['October', True, True])
        p.is_('the message about a finished month opens that month', p.do("goBack(); go('month/2026-11'); return [$('h1').textContent, $('.big').textContent]"), ['November', '486,250'])
        p.is_('back to Today, and Month starts with this month', p.do("goBack(); const was = page; await press('Month'); return [was, $('h1').textContent, named('Next month').disabled]"), ['today', 'December', True])
def habits():
    with Page('habits') as p:
        p.is_('a tick', p.do("const c = () => $$('.habit').map(h => h.getAttribute('aria-checked')); const a = c(); $$('.habit')[2].click(); await wait(20); const b = c(); $$('.habit')[0].click(); await wait(20); return [a, b, c()]"), [['true', 'true', 'false', 'false'], ['true', 'true', 'true', 'false'], ['false', 'true', 'true', 'false']])
        p.do("$$('.habit')[0].click(); await wait(20); await press('Habits')"); p.is_('30 days', p.do("return [text().includes('24 of 30'), text().includes('12 days in a row'), text().includes('9 days in a row'), $$('.dots')[0].children.length]"), [True, True, True, 30]); p.look('list')
        p.is_('a forgotten day', p.do("$$('.month')[0].click(); await wait(20); const n = () => +$('.yearsum').textContent.split(' ')[0], i = $$('.days button').findIndex(b => !b.disabled && b.getAttribute('aria-checked') === 'false'), a = n(); $$('.days button')[i].click(); await wait(20); return ['false', $$('.days button')[i].getAttribute('aria-checked'), n() === a + 1, $$('.days span').map(s => s.textContent).join(' ')]"), ['false', 'true', True, 'Tue Wed Thu Fri Sat Sun Mon']); p.look('days')
        p.do("goBack(); await press('Edit')"); p.look('edit')
        p.is_('the same name is refused, and it stays written', p.do("await press('Change Water'); await fill('name', 'walk'); await press('Save'); return [toast().includes('already'), page, $('#name').value]"), [True, 'habitForm', 'walk']); p.look('form')
        p.is_('add', p.do("goBack(); await press('New habit'); await line('Gym'); await tapN('No end'); await tapN('Start'); const a = page; await press('Habits'); await press('Edit'); return [a, $$('.edit .name').map(b => b.textContent)]"), ['today', ['Read', 'Walk', 'Water', 'Sleep before 12', 'Gym']])
        p.is_('rename', p.do("await press('Change Gym'); await fill('name', 'Run <b>5</b> km'); await press('Save'); return $$('.edit .name').map(b => b.textContent).at(-1)"), 'Run <b>5</b> km')
        x, y, high = p.do("const h = $$('.hold')[4].getBoundingClientRect(); return [h.x + 20, h.y + 25, $('.edit .row').offsetHeight]")
        for kind, at in (('mousePressed', y), ('mouseMoved', y - 1.4 * high), ('mouseMoved', y - 2 * high)): p.e.do('Input.dispatchMouseEvent', type=kind, x=x, y=at, button='left', buttons=1, clickCount=1)
        p.look('moving'); p.e.do('Input.dispatchMouseEvent', type='mouseReleased', x=x, y=y - 2 * high, button='left', clickCount=1)
        p.is_('moved with the finger', p.do("return $$('.edit .name').map(b => b.textContent)"), ['Read', 'Walk', 'Run <b>5</b> km', 'Water', 'Sleep before 12'])
        p.is_('removed, and Undo puts it back where it was', p.do("const n = () => $$('.edit .name').map(b => b.textContent); await press('Remove Walk'); const a = n(); await press('Undo'); return [a, n(), S.habits[1].full]"), [['Read', 'Run <b>5</b> km', 'Water', 'Sleep before 12'], ['Read', 'Walk', 'Run <b>5</b> km', 'Water', 'Sleep before 12'], 19])
def tracker():
    with Page('tracker', 'january') as p:
        p.is_('each habit once', p.do("return [$$('h2').map(h => h.textContent), $$('.five').length, $$('.seals .habit').map(h => h.textContent), text().includes('Mosque, also in Exam weeks 2 of 5')]"), [['January', 'Exam weeks', 'Every day', 'To finish', 'Spent today'], 1, ['Quran, 5 pages', 'Read a book', 'Sleep early', 'Walk'], True]); p.look('today'); p.do('scrollTo(0, 9999); await wait(30)'); p.look('today-down')
        p.is_('one tap counts in both trackers', p.do("const c = () => S.trackers.filter(t => t.is === 'now').map(t => t.habits[0].done); const a = c(); $('[data-tick$=\":2\"]').click(); await wait(30); const b = c(); return [b[0] - a[0], b[1] - a[1], text().includes('3 of 5'), $$('.parts .on').length]"), [1, 1, True, 3])
        p.do("await press('Habits')"); p.is_('the trackers', p.do("return [$$('.card .title').map(t => t.textContent), $$('.card')[0].innerText.includes('day 15 of 31'), $$('.card .strip')[0].children.length, $$('h2').map(h => h.textContent)]"), [['January', 'Exam weeks'], True, 31, ['Every day', 'To finish', 'Over']]); p.look('habits'); p.do('scrollTo(0, 9999); await wait(30)'); p.look('habits-down')
        p.do("scrollTo(0, 0); $('.card').click(); await wait(30)"); p.is_('its own days', p.do("return [$('h1').textContent, $$('.days button').length, $$('.days button:disabled').length, text().includes('1 January until 31 January, 31 days'), $$('.pie').length > 0]"), ['January', 31, 16, True, True]); p.look('one')
        p.is_('a day is corrected prayer by prayer', p.do("const was = S.trackers.find(t => t.name === 'January').habits[0].done; $$('.days button')[0].click(); await wait(30); const a = $$('dialog .on').length; await press('All five'); const b = $$('dialog .on').length; $$('dialog .parts button')[4].click(); await wait(20); return [a, b, $$('dialog .on').length, S.trackers.find(t => t.name === 'January').habits[0].done - was]"), [4, 5, 4, 0]); p.look('prayers')
        p.is_('another habit of it', p.do("await tapN('Done'); await press('Read a book'); const b = $$('.days button')[14]; b.click(); await wait(30); return [document.querySelector('dialog').open, $$('.days button')[14].getAttribute('aria-checked')]"), [False, 'true'])
        p.is_('Back to where it was opened', p.do("goBack(); const a = page; goBack(); await tap('January'); const b = page; goBack(); return [a, b, page]"), ['habits', 'tracker', 'today'])
        p.is_('removed, and brought back', p.do("await tap('January'); await press('Remove'); const a = [page, S.trackers.length, S.habits.length]; await press('Undo'); return [a, S.trackers.length]"), [['habits', 2, 5], 3])
        p.is_('changed', p.do("await press('Habits'); await tap('Exam weeks'); await press('Change'); const a = [$('#name').value, on('14')]; await press('20'); await press('Save'); return [...a, page, text().includes('Day 3 of 20')]"), ['Exam weeks', True, 'tracker', True])
def start():
    with Page('start', 'january') as p:
        p.is_('one page, 30 days, and a line that says what will happen', p.do("await press('Habits'); await press('New'); await wait(300); return [D.open, document.activeElement.id, chosen_(), says()]"), [True, 'what', ['Every day', '30 days'], 'Every day from today until 13 February.']); p.look('empty')
        p.is_('nothing written', p.do("await tapN('Start'); return [says(), D.open, S.habits.length]"), ['Write what you want to do.', True, 5])
        p.is_('a length in the line, and typing keeps the place', p.do("await line('Gym 40 days'); const w = $('#what'); w.setSelectionRange(3, 3); w.dispatchEvent(new Event('input', { bubbles: true })); return [says(), chosen_(), $('#count').value, w.isConnected, w.selectionStart]"), ['Every day from today until 23 February.', ['Every day', 'Other'], '40', True, 3])
        p.is_('what was chosen by hand stays', p.do("await tapN('No end'); await line('Gym 20 days'); return [says(), chosen_()]"), ['Every day from today, without an end.', ['Every day', 'No end']])
        p.is_('a month joins what runs in it', p.do("await tapN('January'); return says()"), 'Every day from today until 31 January, with your other habits of January.')
        p.is_('closed by Back, everything is still there', p.do("D.close(); await wait(20); const a = [page, D.innerHTML]; DO.new(); return [...a, $('#what').value, chosen_()]"), ['habits', '', 'Gym 20 days', ['Every day', 'January']]); p.look('month')
        p.is_('started, seen, and all taken back at once', p.do("await tapN('Start'); const g = () => S.groups.map(g => g.habits.length), a = [page, toast(), g(), S.trackers.find(t => t.name === 'January').habits.at(-1)].flat(); await press('Undo'); return [a[0], a[1], a.slice(2, 5), a[5].name, a[5].done + ' of ' + a[5].of, a[5].marks.slice(12, 16), g(), S.habits.length]"), ['today', 'Started\nUndo', [4, 1, 1], 'Gym', '0 of 1', [-1, -1, 0, -1], [3, 1, 1], 5])
    with Page('start2', 'january') as p:
        p.is_('several, one after the other', p.do("await news_('Gym', 'Read the news'); await line('Tea'); return [$$('.got .chip').map(b => b.innerText.trim()), $('#what').placeholder, named('To finish', D).disabled, says()]"), [['Gym', 'Read the news'], 'One more', True, 'Every day from today until 13 February.']); p.look('several')
        p.is_('one tapped, one taken away', p.do("await tapN('Take Gym away'); [...$$('.some .chip')].find(b => b.textContent === 'Drink water').click(); await wait(20); return [$$('.got .chip').map(b => b.innerText.trim()), $('#what').value, $$('.some .chip').some(b => b.textContent === 'Drink water')]"), [['Read the news', 'Drink water'], 'Tea', False])
        p.is_('More: another first day and a name for all', p.do("await tapN('More'); const a = [$$('#rest h2').map(h => h.textContent), $('#title').placeholder]; await tapN('Tomorrow'); await fill('title', 'Winter'); return [a, says()]"), [[['For how long?', 'First day', 'A name for all of them'], '15 January, 30 days'], 'Every day from 16 January until 14 February.']); p.do("$('.sheet .page').scrollTo(0, 999)"); p.look('more')
        p.is_('it starts tomorrow, and it is shown where it is', p.do("await tapN('Start'); return [page, toast(), S.trackers.at(-1).name, S.trackers.at(-1).habits.map(h => h.name)]"), ['habits', 'It starts on 16 January\nUndo', 'Winter', ['Read the news', 'Drink water', 'Tea']]); p.look('coming')
        p.is_('the five prayers have five ticks, and no part of the planner', p.do("DO.new(); [...$$('.some .chip')].find(b => b.textContent === 'The five prayers').click(); await wait(20); const a = says(); await tapN('More'); const b = chosen_(); await tapN('No end'); await tapN('Start'); return [a, b, S.habits.at(-1).parts, S.habits.at(-1).link]"), ['Every day from today until 13 February.', ['Every day', '30 days', 'Today', 'The five prayers'], 5, None])
        p.is_('one tick together with the planner is said, and can be changed', p.do("await news_(); await line('Study hard'); const a = says(); await tapN('More'); const b = on('Study of the lessons'); await tapN('No'); await line('Study harder'); return [a, b, says(), chosen_().at(-1)]"), ['Every day from today until 13 February. It has one tick together with your planner.', True, 'Every day from today until 13 February.', 'No']); p.do("$('.sheet .page').scrollTo(0, 999)"); p.look('link')
        p.is_('a habit alone is shown as itself', p.do("await tapN('30 days'); await tapN('Start'); const h = $$('.habit').find(b => b.innerText.includes('Study')); return [h.innerText.replace(/\\s+/g, ' ').trim(), $$('h2').some(h => h.textContent.includes('Study'))]"), ['Study harder day 1 of 30', False])
        p.is_('its card says its name once', p.do("await press('Habits'); return $$('.card').map(c => c.innerText.replace(/\\s+/g, ' ')).find(c => c.includes('Study'))"), 'Study harder 0 of 1 day 1 of 30'); p.do("$$('.card').find(c => c.innerText.includes('Study')).scrollIntoView({ block: 'center' })"); p.look('alone')
        p.is_('refused, with the reason under the finger', p.do("await news_(); await line('study harder'); await tapN('Start'); return [says(), $('#say').className, D.open]"), ['You already have Study harder, until 13 February.', 'soft red', True])
    with Page('finish', 'january') as p:
        p.is_('a book is understood in one line', p.do("DO.new(); await line('Grammar 300 pages 20 days'); return [says(), chosen_(), $('#much').value]"), ['About 15 pages a day, then you finish on 3 February.', ['To finish', 'Pages', '20 days'], '300']); p.look('book')
        p.is_('and started', p.do("await tapN('Start'); const g = S.goals.at(-1); return [page, g.name, g.total, g.unit, g.toText, S.habits.length]"), ['today', 'Grammar', 300, 'pages', '3 February', 5])
        p.is_('chosen by hand: how many is asked', p.do("DO.new(); await line('Chemistry'); await tapN('To finish'); const a = says(); await enter(); const b = document.activeElement.id; await tapN('Lessons'); await fill('much', '24'); await tapN('20 days'); return [a, b, says()]"), ['How many pages?', 'much', 'About 2 lessons a day, then you finish on 3 February.'])
        p.is_('without a number', p.do("await tapN('No number'); const a = [says(), $('#much').disabled]; await tapN('Other'); await fill('count', '60'); await tapN('Start'); return [...a, S.goals.at(-1).days, S.goals.at(-1).total]"), ['One tick on each day you worked on it, until 3 February.', True, 60, None])
        p.is_('10 pages a day is a habit', p.do("DO.new(); await line('Read 10 pages a day'); return [chosen_(), says()]"), [['Every day', '30 days'], 'Every day from today until 13 February.'])
        p.is_('a number that was taken away again is gone', p.do("await line('Atlas 90 pages'); await line('Atlas'); await tapN('To finish'); const a = $('#much').value; N = null; D.close(); DO.new(); return a"), '')
        p.is_('Kurdish', p.do("await line('کتێب ٣٠٠ لاپەڕە ٢٠ ڕۆژ'); return [says(), $('#much').value]"), ['About 15 pages a day, then you finish on 3 February.', '300']); p.look('kurdish')
        p.is_('a number that is no length', p.do("await tapN('Every day'); await tapN('Other'); await fill('count', '400'); const a = says(); await tapN('Start'); return [a, says(), D.open]"), ['Choose 1 to 366 days.', 'Choose 1 to 366 days.', True])
        p.is_('a habit becomes something to finish', p.do("await line(''); await line('Gym'); await enter(); await tapN('To finish'); return [$('#what').value, $$('.got .chip').length]"), ['Gym', 0])
    for name, size, wide in (('keyboard', 1.0, 412), ('keyboardlarge', 1.3, 360)):          # what is left above the keyboard
        with Page(name, 'january', False, size, wide, 560, 0) as p:
            p.is_('the line and Start are both to be seen', p.do("await news_('Gym', 'Read the news before breakfast'); await line('Tea'); await wait(300); const v = s => { const r = $(s).getBoundingClientRect(); return r.top >= 0 && r.bottom <= innerHeight + .5; }; const a = [v('#start'), v('#say'), v('#what')]; await tapN('More'); return [...a, v('#start')]"), [True] * 4); p.look('more')
            p.is_('Back closes it, and only it', p.do("const a = goBack(); await wait(20); return [a, D.open, page, D.innerHTML]"), [True, False, 'today', ''])
    with Page('question', 'january') as p:
        p.is_('a question after it is a normal question', p.do("DO.new(); await line('Gym'); await wait(300); stepFor(S.goals.find(g => g.total).id); await wait(50); const i = D.querySelector('input'); const a = [D.className, D.innerText.includes('Pages today'), document.activeElement === i]; i.value = '15'; const e = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true }); i.dispatchEvent(e); return [...a, e.defaultPrevented, N.text]"), ['', True, True, False, 'Gym']); p.look('open')
def feel():
    with Page('feel', 'january') as p:
        p.is_('a tick, and back', p.do("const t = () => $$('.habit').find(b => b.textContent.startsWith('Sleep')).click(); return [await felt_(t), $('.stamp') !== null, await felt_(t)]"), ['on', True, 'off'])
        p.is_('a light one for what is chosen, nothing for pages', p.do("DO.new(); const a = await felt_(() => tapN('No end')); D.close(); return [a, await felt_(async () => { await press('Habits'); await press('Today'); }), await felt_(async () => act('start', ['2027-01-15', '-', '', 0, 'Walk', 0, '-']))]"), ['light', '', 'no'])
        p.is_('the last thing of the day', p.do("const all = [...S.groups.flatMap(g => g.habits.map(h => habit(h.id)))]; for (const h of all) for (let i = 0; i < h.parts; i++) if (!h.marks[i]) act('tick', [h.id, S.today, 1, i]); act('step', [S.goals.find(g => g.total).id, S.today, 99]); const c = S.goals.find(g => !g.total); if (c.today) act('step', [c.id, S.today, 0]); draw(); const a = [S.gold, !!$('.foil')]; const f = await felt_(() => tap(c.name)); return [a, f, S.gold, $('.note').className, $('header, .top, main').innerText.includes('everything done')]"), [[False, False], 'day', True, 'note gold now', True]); p.do("$('#toast').hidden = true"); p.look('gold')
        p.is_('the strip runs once', p.do("draw(); const a = $('.note').className; const y = $('.habit').getBoundingClientRect().y; const h = $$('.habit').find(b => b.textContent.startsWith('Walk')); h.click(); await wait(20); return [a, $('.note').className.trim(), Math.abs($('.habit').getBoundingClientRect().y - y) < 1]"), ['note gold', 'note', True])
        p.is_('a goal is finished', p.do("await press('Habits'); await tap('Programming course'); return await felt_(() => press('It is finished'))"), 'end')
        p.is_('switched off in Settings', p.do("go('today'); await press('Settings'); await press('Vibrate when I tap'); const a = S.settings.feel; goBack(); return [a, await felt_(() => $('.habit').click())]"), [False, ''])
        p.is_('the phone has it switched off', p.do("await press('Settings'); await press('Vibrate when I tap'); PHONE.feel = 'off'; refresh(); const a = text().includes('Vibration for touch is off on this phone'); PHONE.feel = 'none'; refresh(); return [a, text().includes('Vibrate when I tap')]"), [True, False])
    with Page('feelplanner', 'planner') as p:
        p.is_('stars and points', p.do("await press('Planner'); const s = () => felt_(() => $('[data-do=\"star:14\"]').click()), n = () => felt_(() => $('[data-do=\"points:LEARN:5\"]').click()); return [await s(), await s(), await s(), await n(), await n()]"), ['on', 'on', 'off', 'on', 'off'])
def off():
    with Page('off', 'january') as p:
        p.is_('ill until Sunday', p.do("await press('Ill or travelling today?'); const i = $('#off-to'); i.value = '2027-01-17'; i.dispatchEvent(new Event('change', { bubbles: true })); await wait(20); return D.innerText.replace(/\\s+/g, ' ')"), 'Days that do not count Nothing is missed on these days. What you do anyway still counts. From Today Until Sunday, 17 January Cancel OK'); p.look('dialog')
        p.is_('is said on Today, and everything can still be done', p.do("await tapN('OK'); const a = text().includes('Today does not count, until 17 January'); const h = $$('.habit').find(b => b.textContent.startsWith('Sleep')); h.click(); await wait(20); return [a, text().includes('Ill or travelling'), habit(h.dataset.tick.split(':')[0]).done, S.off]"), [True, False, True, '2027-01-17']); p.look('today')
        p.is_('it counts again', p.do("await press('Count again'); return [S.off, text().includes('does not count'), text().includes('Ill or travelling')]"), [None, False, True])
        p.is_('the days are never the wrong way round', p.do("DO.dayOff(); const set = async (k, v) => { const i = $('#off-' + k); i.value = v; i.dispatchEvent(new Event('change', { bubbles: true })); await wait(10); }; await set('from', '2027-01-20'); const a = $('#off-to').value; await set('to', '2027-01-18'); const b = $('#off-from').value; await tapN('OK'); return [a, b, S.off, toast()]"), ['2027-01-20', '2027-01-18', None, '18 January does not count\nUndo'])
def year():
    with Page('year', 'long') as p:
        p.do("await press('Habits'); $$('.month')[0].click(); await wait(30)"); p.is_('twelve lines and a month', p.do("return [page, $$('.year > div').length, $$('.year > div')[0].children.length, $$('.days button').length, $$('.year .at').length]"), ['days', 12, 32, p.do("return new Date(+S.today.slice(0, 4), +S.today.slice(5, 7), 0).getDate()"), 1]); p.look('year')
        p.do("scrollTo(0, 9999); await wait(30)"); p.look('month')
    with Page('years', 'january') as p:
        p.is_('one day that does not count', p.do("await press('Habits'); await tap('Walk'); const n = () => $('.yearsum').textContent, d = i => $$('.days button')[i], a = n(); const k = $$('.days button').findIndex(b => !b.disabled && b.getAttribute('aria-checked') === 'false'); await press('Does not count'); d(k).click(); await wait(20); const b = [n(), d(k).className.includes('off'), $$('.year .o').length]; d(k).click(); await wait(20); return [+a.split(' of ')[1].split(' ')[0] - +b[0].split(' of ')[1].split(' ')[0], b[1], b[2], n() === a]"), [1, True, 1, True])
        p.is_('days to come, and a day that was done', p.do("$$('.days button')[19].click(); await wait(20); const a = $$('.days button')[19].className.includes('off'); const k = $$('.days button').findIndex(b => b.getAttribute('aria-checked') === 'true'); $$('.days button')[k].click(); await wait(20); const t = toast(), c = $$('.days button')[k].getAttribute('aria-checked'); await press('Done'); return [a, t, c, $$('.days button')[19].disabled]"), [True, 'It was done on this day, so it still counts', 'true', True]); p.look('off')
        p.is_('done anyway', p.do("await press('Does not count'); const k = $$('.days button').findIndex(b => !b.disabled && b.getAttribute('aria-checked') === 'false'); $$('.days button')[k].click(); await wait(20); await press('Done'); $$('.days button')[k].click(); await wait(20); const a = $$('.days button')[k].getAttribute('aria-checked'); $$('.days button')[k].click(); await wait(20); return [a, $$('.days button')[k].className.includes('off')]"), ['true', True])
        p.is_('the arrows', p.do("const m = () => $('.monthrow h2').textContent; const a = [m(), named('Next month').disabled, named('Month before').disabled]; await press('Does not count'); await press('Next month'); const b = m(); goBack(); return [...a, b, page]"), ['January', True, True, 'February', 'habits'])
        p.is_('a tracker has the same, and leads to the year', p.do("await tap('January'); await press('Does not count'); $$('.days button')[2].click(); await wait(20); const a = $$('.days button')[2].getAttribute('aria-label').includes('does not count'); await press('The whole year'); return [a, page, tapping]"), [True, 'days', 'done'])
def new():
    with Page('new', 'over') as p:
        p.do("await press('Start the next one')"); p.look('form')
        p.is_('a whole month', p.do("await fill('from', '2027-02-01'); const a = [$('#until').textContent, on('Whole month')]; await press('40'); const b = $('#until').textContent; await press('Other number'); const e = document.activeElement.id; await fill('days', '25'); const c = $('#until').textContent; await fill('days', '400'); return [...a, b, e, c, $('#until').textContent]"), ['28 days, until 28 February', True, '40 days, until 12 March', 'days', '25 days, until 25 February', 'From 1 to 366 days'])
        p.is_('too many days are refused, and everything stays', p.do("await fill('name', 'Course'); await press('Start'); return [toast(), $('#name').value, $('#days').value, $$('.pick.on').length]"), ['Choose 1 to 366 days.', 'Course', '400', 3])
        p.is_('nothing chosen says what is missing', p.do("await fill('days', '25'); await fill('name', ''); await press('Start'); const a = toast(); await fill('name', 'Course'); $$('.pick.on').forEach((_, i) => $('.pick.on').click()); await wait(20); await press('Start'); return [a, toast()]"), ['Write a name for the tracker.', 'Choose at least one habit.'])
        p.is_('a new habit is made inside it, its kind is guessed until it is chosen', p.do("await press('New habit'); await fill('name', 'Going to mosque'); const a = [document.activeElement.id, on('The five prayers')]; await press('Once a day'); await fill('name', 'Mosque lesson'); return [...a, on('Once a day')]"), ['name', True, True]); p.look('habit')
        p.is_('and is chosen', p.do("await press('Save'); return [page, $('#name').value, $$('.pick.on').length, S.habits.at(-1).always]"), ['trackerForm', 'Course', 1, False])
    with Page('kind', 'january') as p:
        p.is_('a habit becomes the five prayers', p.do("await press('Habits'); await tap('Walk'); await press('Change this habit'); await press('The five prayers'); return text().includes('gets all five')"), True); p.look('kind')
        p.is_('and its days stay', p.do("const was = habit(form.id).full; await press('Save'); return [page, habit(what).parts, habit(what).full === was, was > 5, $('.yearsum').textContent.endsWith('prayers')]"), ['days', 5, True, True, True]); p.look('five-days')
        p.is_('nothing is lost when Android draws again', p.do("await press('Change this habit'); $('#name').focus(); $('#name').value = 'Walk far'; $('#name').setSelectionRange(2, 2); refresh(); return [$('#name').value, document.activeElement.id, $('#name').selectionStart, goBack(), page]"), ['Walk far', 'name', 2, True, 'days'])
def goals():
    with Page('goals', 'january') as p:
        p.is_('pages for today', p.do("await tap('15 pages today'); const h = $('dialog b').textContent; await type('15'); return [h, text().includes('Done for today'), text().includes('135 of 300 pages, day 9 of 20')]"), ['Pages today', True, True])
        p.is_('a tap on the book in the box asks at once, also over an open question', p.do("DO.new(); await wait(20); stepFor(S.goals.find(g => g.total).id); await wait(20); const a = [page, $('#ask').open, $('#ask').innerText.includes('Pages today')]; $('#ask').close(); stepFor('gone'); await wait(20); return [...a, page, $('#ask').open]"), ['today', True, True, 'today', False])
        p.is_('less than needed', p.do("await tap('Done for today'); await type('5'); return text().includes('10 pages today')"), True); p.look('today')
        p.is_('worked on the course', p.do("await tap('Programming course'); return [$('.habit.wide').getAttribute('aria-checked'), text().includes('worked on it today')]"), ['true', True])
        p.do("await press('Habits'); await tap('Book')"); p.is_('the goal', p.do("return [$('h1').textContent, text().includes('10 pages today, then you finish on time, on 26 January'), $$('.list button').length]"), ['Book', True, 9]); p.look('goal')
        p.is_('another day', p.do("await tap('Wednesday, 13 January'); const h = $('dialog b').textContent; await type('20'); return [h, goal(what).read]"), ['Pages on 13 January', 145])
        p.is_('words are no number', p.do("await tap('Wednesday, 13 January'); await type('many'); const t = $('dialog .red').textContent; $('#ask').close(); return t"), 'Write a number, for example 15.')
        p.is_('finished, and open again', p.do("await press('It is finished'); const a = !!goal(what).finished; await press('Undo'); const b = !!goal(what).finished; await tap('Today'); await type('160'); return [a, b, goal(what).finished, text().includes('Finished today')]"), [True, False, '2027-01-15', True]); p.look('finished')
        p.do("goBack(); await tap('Programming course')"); p.look('course'); p.is_('a day of it', p.do("$$('.days button')[0].click(); await wait(30); return goal(what).worked"), 3)
        p.is_('changed', p.do("await press('Change'); await fill('name', ''); await press('Save'); const a = toast(); await fill('name', 'Grammar'); await press('Lessons'); await press('Save'); const b = toast(); await fill('total', '24'); await press('14'); return [a, b, $('#name').value]"), ['Write a name for the goal.', 'How many are there? Write a number.', 'Grammar']); p.look('form')
        p.is_('is saved', p.do("await press('Save'); return [page, goal(what).name, goal(what).total, goal(what).unit]"), ['goal', 'Grammar', 24, 'lessons'])
        p.is_('removed and brought back', p.do("await press('Remove'); const a = S.goals.length; await press('Undo'); return [a, S.goals.length]"), [1, 2])
def over():
    with Page('over', 'over') as p:
        p.is_('what is over says so and starts nothing', p.do("return [$$('.tell').map(t => t.innerText.replace(/\\s+/g, ' ')).filter(t => t.includes('is over')).map(t => t.slice(0, 60)), text().includes('8 days over'), S.groups.map(g => g.name)]"), [['January is over Mosque 63 of 155 Quran, 5 pages 13 of 31 Rea', 'Exam weeks is over Mosque 10 of 70 Sleep early 1 of 14 Start'], True, [None]]); p.look('today'); p.do('scrollTo(0, 700); await wait(30)'); p.look('today-down')
        p.is_('the next one, with the same habits', p.do("scrollTo(0, 0); await press('Start the next one'); return [$('h1').textContent, $('#name').value, $('#until').textContent, $$('.pick.on').length]"), ['New habit tracker', 'February', '28 days, until 28 February', 3]); p.look('next')
        p.is_('is started, the card is gone', p.do("await press('Start'); await press('Today'); return [text().includes('January is over'), text().includes('February day 3 of 28')]"), [False, True])
        p.is_('Not now', p.do("await press('Not now'); return text().includes('Exam weeks is over')"), False)
        p.is_('more days for a goal', p.do("await press('More days'); await type('10'); return [goal(S.goals[0].id).over, text().includes('18 pages today'), goal(S.goals[0].id).toText]"), [0, True, '12 February'])
        p.do("await press('Habits'); scrollTo(0, 9999); await wait(30)"); p.look('habits')
        p.is_('an old day can still be corrected', p.do("$$('.list [data-go^=tracker]').at(-1).click(); await wait(30); await press('Read a book'); const a = tracker(what).habits[1].done; $$('.days button')[2].click(); await wait(30); return [$('h1').textContent, tracker(what).habits[1].done - a]"), ['December', 1]); p.look('december')
def walk(p, *at):
    for y in at: p.do(f"scrollTo(0, {y}); await wait(30)"); p.look(f'day-{y}')
def gone():
    """A habit that runs alone, and is then taken away under Edit."""
    with Page('gone', 'empty') as p:
        p.is_('the habit is gone, and Habits still opens', p.do("await news_(); await line('Gym'); await tapN('Start'); await press('Habits'); await press('Edit'); await press('Remove Gym'); goBack(); const a = [page, $('h1').textContent, S.habits.length]; await press('Today'); await press('Habits'); return [...a, page, $('h1').textContent]"), ['habits', 'Habits', 0, 'habits', 'Habits'])
        p.is_('nothing of it is left, and it can start again', p.do("const a = $$('.card').length; await press('New'); await line('Gym'); await tapN('Start'); return [a, page, toast(), S.habits.length, S.trackers.length]"), [0, 'today', 'Started\nUndo', 1, 1])
        p.is_('Undo after Remove brings both back', p.do("await press('Habits'); await press('Edit'); await press('Remove Gym'); const a = S.trackers.length; await press('Undo'); goBack(); return [a, S.trackers.length, $$('.card').length]"), [0, 1, 1])
        p.is_('a page that breaks says so, and the others still open', p.do("const was = PAGES.month, say = console.error; console.error = () => {}; PAGES.month = () => { throw new Error('no such thing'); }; await press('Month'); const a = [page, $('h1').textContent, text().includes('no such thing'), text().includes('0.3')]; await wait(20); window.back_ = () => { PAGES.month = was; console.error = say; }; return a"), ['month', 'This page does not open', True, True]); p.look('broken')
        p.is_('and back', p.do("await press('Today'); const a = $$('.note').length; back_(); await press('Month'); return [a, $('h1').textContent]"), [1, 'December'])
WILD = """window.wild ??= (() => { let seed = SEED, i = 0; const n = k => (seed = seed * 48271 % 2147483647) % k, any = a => a[n(a.length)], some = a => a.filter(() => n(3) === 0), id = a => any(a)?.id || 'x', bit = () => n(2), day = () => plus(S.today, n(70) - 45), len = () => any([1, 2, 7, 30, 31, 90, 366]), out = {};
  const name = () => any(['Gym', 'Read', 'Walk', 'January', 'مزگەوت', 'Tea', 'Mosque', 'Quran']) + any(['', '', ' 2', ' 3']);
  const steps = [() => ['start', day(), any(['-', len()]), any(['', 'January']), bit(), name(), bit(), '-'], () => ['start', S.today, len(), '', 0, name(), 0, '-'], () => ['start', S.today, 30, '', 0, name(), 0, '-', name(), 1, '-'], () => ['removeHabit', id(S.habits)], () => ['removeHabit', id(S.habits)],
    () => ['setHabit', id(S.habits), bit(), any(['-', ...Object.keys(LINKS)]), bit()], () => ['renameHabit', id(S.habits), name()], () => ['tick', id(S.habits), day(), bit(), n(5)], () => ['off', day(), day(), bit(), id(S.habits)], () => ['off', day(), day(), bit()], () => ['addTracker', name(), day(), len(), some(S.habits).map(h => h.id).join()],
    () => { const t = any(S.trackers); return t ? ['changeTracker', t.id, name(), day(), len(), some(S.habits).map(h => h.id).join()] : ['undo']; }, () => ['closeTracker', id(S.trackers)], () => ['removeTracker', id(S.trackers)], () => ['addGoal', name(), day(), len(), any(['-', 1, 300]), any(['pages', ''])], () => ['step', id(S.goals), day(), n(90)], () => ['finishGoal', id(S.goals), bit()], () => ['removeGoal', id(S.goals)], () => ['startPlanner', day()], () => ['set', any(['planner', 'sister', 'feel']), bit()]];
  const places = () => ['today', 'habits', 'month', 'edit', 'settings', ...(S.planner.on ? ['planner', 'thirty', 'guide'] : []), ...[any(S.habits)].filter(Boolean).flatMap(h => ['days/' + h.id, 'habitForm/' + h.id]), ...S.trackers.slice(-2).flatMap(t => ['tracker/' + t.id, 'trackerForm/' + t.id]), ...S.goals.slice(-1).flatMap(g => ['goal/' + g.id, 'goalForm/' + g.id])];
  return { most: 0, some: () => { const until = performance.now() + 2500; while (performance.now() < until && i < 160) { const a = any(steps)(); Phone.act(a[0], a.slice(1).join('\\t')); load(); wild.most = Math.max(wild.most, S.trackers.length + S.habits.length + S.goals.length); if (i++ % 4) continue; for (const to of places()) { try { go(to); } catch (e) { out[to.split('/')[0] + ': ' + e.message] ??= i; } const b = $('#page .broken'); if (b) out[to.split('/')[0] + ': ' + b.textContent] ??= i; } } return [i, out]; } }; })(); return wild.some()"""
def wild(book, seed):
    """Many random changes, always the same ones; after them every page still opens."""
    with Page(f'wild{seed}', book) as p:
        for _ in range(20):
            i, out = p.do(WILD.replace('SEED', str(seed)))
            if i >= 160: break
        p.is_(f'every page opens, after {i} changes', out, {}); p.is_('all changes were made', [i, p.do('return wild.most > 8')], [160, True])
# Words for each day, made up for these checks: none come with the app
OWN = "PLANNERS.push({ from: '2026-12-12', guide: [{ title: 'About the stars', text: 'One line\\nAnother line' }, { title: 'About the points', text: 'More' }], days: Array.from({ length: 30 }, (_, i) => ({ say: `هەنگاوێکی بچووک، ڕۆژی ${i + 1}`, verse: 'رَبِّ زِدْنِي عِلْمًا', place: 'طه ١١٤' })) }); draw();"
def planner():
    with Page('planner', 'planner') as p:
        p.is_('the line on Today', p.do("return [text().includes('Planner 63 of 200'), text().includes('Day 14 of 30. Yesterday is still empty')]"), [True, True]); p.do("scrollTo(0, 9999); await wait(30)"); p.look('today')
        p.do("await press('Planner')"); p.is_('without words for each day', p.do("const a = [$$('.message, .verse').length, text().includes('ڕێنمایی')]; go('guide'); return [...a, page]"), [0, False, 'planner']); p.do(OWN); p.is_('the day, with words', p.do("return [text().includes('ڕۆژی ١٤، هەینی، ٢٥/١٢/٢٠٢٦'), text().includes(PLANNERS[0].days[13].say.replace(/\\s+/g, ' ')), $('.verse p').textContent === PLANNERS[0].days[13].verse, text().includes('پشوو'), $('.sum').innerText.replace(/\\s+/g, ' ')]"), [True, True, True, True, 'کۆ نمرەی ئەمڕۆم ٦٣ لە ٢٠٠']); walk(p, 0, 620, 1240, 9999)
        p.is_('the parts, in their order', p.do("return $$('.sec h2').map(h => h.textContent)"), ['نوێژەکانم', 'سەعیکردنی فێرگە', 'قورئان', 'چاکەکاری لەگەڵ خێزانم', 'چاکەکاری لەگەڵ خەڵکیدا', 'بەردەوامی لە سڕینەوەی کارە هەڵەکەی ژیانم', 'کارە تایبەتەکانی ئەمڕۆی خۆم', 'پێنج خاڵ کە شوکرانەی خوای لەسەر دەکەم لە ئەمڕۆدا', 'لەگەڵ خودا باسی دەکەم'])
        p.is_('a star: full, half, empty', p.do("const s = () => { const b = $('[data-do=\"star:14\"]'); b.click(); return [b.isConnected, P.stars[14], $('.sum b').textContent]; }; return [s(), s(), s()]"), [[False, 2, '٦٨'], [False, 1, '٦٥٫٥'], [False, 0, '٦٣']])
        p.is_('points are given and taken back', p.do("const s = () => { $('[data-do=\"points:LEARN:5\"]').click(); return $('.sum b').textContent; }; return [s(), s()]"), ['٦٥٫٥', '٦٣'])
        p.is_('the mosque is one tick for both', p.do("const a = S.habits[0].marks[2]; $('[data-do=\"star:6\"]').click(); const b = S.habits[0].marks[2]; await press('Today'); $('[data-tick$=\":2\"]').click(); await wait(20); await press('Planner'); return [a, b, P.stars[6]]"), [False, True, 0])
        p.is_('the bad habit chosen for the month', p.do("return $('#WRONG0').placeholder"), 'درەنگ نووستن')
        p.is_('a box of the own tasks', p.do("$('[data-do=\"own:1\"]').click(); await wait(20); return P.lines.OWN"), [{'text': 'پێداچوونەوەی وانەکان', 'done': True}, {'text': 'ڕێکخستنی ژوورەکەم', 'done': True}])
def writing():
    with Page('writing', 'planner') as p:
        p.do("window.put = (id, v) => { const e = $('#' + id); e.focus(); e.value = v; e.setSelectionRange(v.length, v.length); e.dispatchEvent(new Event('input', { bubbles: true })); return e; }; window.kept = p => planner('2026-12-25').lines[p].map(l => l.text); await press('Planner')")
        p.is_('saved shortly after the last letter, and nothing moves', p.do("const e = put('PEOPLE1', 'سەردانی نەخۆش'); const a = kept('PEOPLE'); await wait(950); return [a, kept('PEOPLE'), e.isConnected, document.activeElement === e, Object.keys(drafts)]"), [[], ['', 'سەردانی نەخۆش'], True, True, []])
        p.is_('Android draws again while someone writes', p.do("const e = put('PEOPLE1', 'سەردانی نەخۆشێک'); refresh(); return [e.isConnected, e.value, e.selectionStart]"), [True, 'سەردانی نەخۆشێک', 15])
        p.is_('leaving saves at once', p.do("await press('Today'); return kept('PEOPLE')"), ['', 'سەردانی نەخۆشێک'])
        p.is_('the app goes away', p.do("await press('Planner'); put('FAMILY1', 'one'); flush(); return kept('FAMILY')"), ['یارمەتیدانی دایکم', 'one'])
        p.is_('Enter goes to the next line', p.do("const e = put('FAMILY1', 'two'); e.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true })); return document.activeElement.id"), 'FAMILY2')
        p.is_('one more line when the last one is used', p.do("const m = $('#moreFAMILY').hidden; put('FAMILY2', 'three'); const n = $('#moreFAMILY').hidden; $('#moreFAMILY').click(); await wait(20); const id = document.activeElement.id; put('FAMILY3', 'four'); flush(); return [m, n, id, kept('FAMILY').length]"), [True, False, 'FAMILY3', 4])
        p.is_('a line that is pasted with breaks stays one line', p.do("return put('THANKS0', 'a\\nb').value"), 'a b')
        p.is_('a star does not lose what was just written', p.do("put('THANKS0', 'health'); $('[data-do=\"star:12\"]').click(); await wait(20); return [$('#THANKS0').value, kept('THANKS')]"), ['health', ['health']])
        p.is_('a tick keeps the words of its line', p.do("put('OWN2', 'wash'); $('[data-do=\"own:2\"]').click(); await wait(20); return P.lines.OWN[2]"), {'text': 'wash', 'done': True})
        p.is_('talking to God, over several lines', p.do("put('talk', 'خودایە\\n\\nسوپاس\\tبۆ تۆ'); const h = $('#talk').offsetHeight; await press('Habits'); await press('Planner'); return [$('#talk').value, P.talk]"), ['خودایە\n\nسوپاس بۆ تۆ'] * 2)
        p.is_('long texts grow the box, not the page', p.do("put('talk', 'وشە '.repeat(900)); put('FAMILY0', 'وشەیەکی درێژ '.repeat(20)); await wait(30); return [$('#talk').scrollHeight <= $('#talk').clientHeight + 1, $('#FAMILY0').scrollHeight <= $('#FAMILY0').clientHeight + 1]"), [True, True]); p.do("document.activeElement.blur(); scrollTo(0, 1100); await wait(30)"); p.look('lines'); p.do("scrollTo(0, 3000); await wait(30)"); p.look('talk')
        p.do("document.activeElement.blur(); const real = Phone.state; Phone.state = m => { const s = JSON.parse(real(m)); s.today = '2026-12-26'; s.yesterday = '2026-12-25'; return JSON.stringify(s); }")
        p.is_('midnight: who is writing stays on the day', p.do("put('talk', 'late'); touched = 0; refresh(); return [what, $('#talk').value]"), ['2026-12-25', 'late'])
        p.is_('and it is saved on that day', p.do("flush(); return [planner('2026-12-25').talk, planner('2026-12-26').talk]"), ['late', ''])
        p.is_('who comes back in the morning gets the new day', p.do("document.activeElement.blur(); S.today = '2026-12-25'; touched = Date.now(); refresh(); const a = what; S.today = '2026-12-25'; touched = Date.now() - 9 * 36e5; refresh(); return [a, what]"), ['2026-12-25', '2026-12-26'])
def thirty():
    with Page('thirty', 'planner') as p:
        p.do("await press('Planner'); await press('هەر ٣٠ ڕۆژەکە')"); p.look('table')
        p.is_('the table', p.do("const x = planner('2026-12-12'); return [$$('.t30 button').length, x.empty, text().includes('تا ئێستا، ٢ ڕۆژ بەتاڵە'), text().includes('لە ٦٠٠٠'), x.total === x.days.reduce((a, d) => a + d.sum, 0), $$('.two b')[0].textContent === ar(x.total / 2), $('.now span').textContent]"), [30, 2, True, True, True, True, 'ڕۆژی ١٤'])
        p.is_('a day from paper has only its total', p.do("$$('.t30 button')[2].click(); await wait(20); await tap('لە کاغەزەوە بنووسە'); await type('many'); const no = $('dialog .red').textContent; await type('201'); const no2 = $('dialog .red').textContent; await type('١٨٥٫٥'); return [what, no, no2, $('.sum b').textContent]"), ['2026-12-14', 'Write a number from 0 to 200.', 'Write a number from 0 to 200.', '١٨٥٫٥']); p.look('paper')
        p.is_('back to the table, the day, and Today', p.do("goBack(); const a = [page, $$('.t30 b')[2].textContent]; goBack(); const b = [page, what]; goBack(); return [a, b, page]"), [['thirty', '١٨٥٫٥'], ['planner', '2026-12-25'], 'today'])
        p.is_('the first star takes the total away', p.do("go('planner/2026-12-14'); $('[data-do=\"star:1\"]').click(); await wait(20); return [$('.sum b').textContent, P.paper]"), ['٥', None])
        p.is_('a day with points has no total from paper', p.do("return text().includes('لە کاغەزەوە')"), False)
        p.is_('tomorrow can be planned, not marked', p.do("go('planner/2026-12-26'); const s = $('[data-do=\"star:0\"]').disabled; const e = $('#OWN0'); e.value = 'exam'; e.dispatchEvent(new Event('input', { bubbles: true })); flush(); return [s, planner('2026-12-26').lines.OWN[0].text, named('ڕۆژی داهاتوو').disabled]"), [True, 'exam', False])
        p.is_('the last day ends the arrows', p.do("go('planner/2027-01-10'); return [named('ڕۆژی داهاتوو').disabled, text().includes('ڕۆژی ٣٠، یەکشەممە، ١٠/٠١/٢٠٢٧')]"), [True, True])
        p.is_('today is one tap away', p.do("await press('ئەمڕۆ'); return what"), '2026-12-25'); p.do(OWN + "await press('ڕێنمایی')"); p.look('guide'); p.is_('the guidance', p.do("return [$$('.sec').length, goBack(), page, what]"), [2, True, 'planner', '2026-12-25'])
def setup():
    with Page('setup', 'fresh') as p:
        p.is_('asked once', p.do("return [text().includes('a 30-day planner'), $$('.tabs button').length]"), [True, 3]); p.do("scrollTo(0, 9999); await wait(30)"); p.look('card')
        p.is_('No, thanks', p.do("await press('No, thanks'); return [text().includes('a 30-day planner'), $$('.tabs button').length]"), [False, 3])
        p.is_('without words the first day is today', p.do("go('plannerForm'); const a = [$$('.chips')[1].innerText.trim().split(/\\s*\\n\\s*/).slice(0, 2), on('Today'), text().includes('until 23 January 2027'), text().includes('words')]; goBack(); return [...a, page]"), [['Today', 'Tomorrow'], True, True, False, 'today']); p.do(OWN)
        p.is_('from Settings', p.do("await press('Settings'); await press('The 30-day planner'); return [page, $('.chip.date').getAttribute('aria-pressed'), on('12 December'), text().includes('until 10 January 2027'), $$('.pick').length]"), ['plannerForm', 'false', True, True, 2]); p.look('form')
        p.is_('days without words say so', p.do("await fill('from', '2027-01-11'); const a = text().includes('no words for each day'); await fill('from', '2027-01-10'); const b = text().includes('no words for each day'); await press('12 December'); return [a, b]"), [True, False])
        p.is_('started, and old ticks are stars now', p.do("$$('.pick').forEach(b => b.click()); await wait(20); [...$$('.pick')].filter(b => !b.matches('.on')).forEach(b => b.click()); await wait(20); await press('Start'); return [page, what, S.habits.map(h => [h.parts, h.link]), planner('2026-12-24').stars]"), ['planner', '2026-12-25', [[5, 'MOSQUE'], [1, 'READ'], [1, None]], [2, 0, 0] * 5]); p.look('started')
        p.is_('a sister', p.do("await press('Today'); await press('Settings'); await tap('First day, brother'); await press('Sister'); await fill('from', '2026-12-13'); await press('Save'); const a = page; goBack(); await press('Planner'); return [a, $$('.names span')[1].textContent, P.number, S.habits[0].link, S.habits[0].days.at(-2).is]"), ['settings', 'هاندان', 13, None, 31])
        p.is_('off hides the page and keeps everything', p.do("await press('Today'); await press('Settings'); await press('The 30-day planner'); goBack(); const a = $$('.tabs button').length; await press('Settings'); await press('The 30-day planner'); goBack(); await press('Planner'); return [a, planner('2026-12-24').stars[0], P.number]"), [3, 2, 13])
def ended():
    with Page('ended', 'ended') as p:
        p.is_('over', p.do("const x = planner('2026-12-12'); return [text().includes('Your planner is over'), text().includes(`is ${x.mark / 10} of 100`), $$('.tabs button').length]"), [True, True, 4]); p.look('today')
        p.do("await press('Planner')"); p.is_('the mark, and the next one', p.do("return [$$('.t30 button').length, text().includes('تا ئێستا'), text().includes('الْحَمْدُ')]"), [30, False, True]); p.do("scrollTo(0, 9999); await wait(30)"); p.look('table')
        p.is_('an old day can still be marked', p.do("$$('.t30 button')[29].click(); await wait(20); $('[data-do=\"star:0\"]').click(); await wait(20); const a = P.sum; goBack(); return [a, page, $$('.t30 b')[29].textContent]"), [10, 'planner', '٥'])
        p.is_('the next one', p.do("await tap('پلانەری نوێ'); const a = [on('Today'), named('11 January') && true]; await press('11 January'); await press('Start'); return [a, page, P.number, !!$('.message'), !!$('.verse'), $('.tabs [aria-current]').textContent]"), [[True, True], 'planner', 3, False, False, 'Planner']); p.look('next')
        p.is_('from one table to the other', p.do("await press('هەر ٣٠ ڕۆژەکە'); await press('پلانەری پێشوو'); const a = what; goBack(); return [a, page]"), ['2026-12-12', 'planner'])
def plannerlook(name, size, dark):
    with Page(name, 'planner', dark, size) as p:
        p.do("await press('Planner')"); walk(p, 0, 700, 1400, 9999); p.is_('the lines lie under the words', p.do("const s = getComputedStyle($('#talk')); return Math.abs(parseFloat(s.getPropertyValue('--row')) - parseFloat(s.lineHeight)) < .6"), True); p.do("await press('هەر ٣٠ ڕۆژەکە')"); p.look('table'); p.do("goBack(); " + OWN + "await press('ڕێنمایی')"); p.look('guide'); p.do("goBack(); go('plannerForm')"); p.look('form')
def rest():
    with Page('rest') as p:
        p.do("await press('Settings')"); p.look('settings')
        p.is_('switches', p.do("const c = () => $$('[role=switch]').map(b => b.getAttribute('aria-checked')).join(); const a = c(); $('[data-set=remind]').click(); await wait(20); const time = !!$('#time'); $('[data-set=copy]').click(); await wait(20); return [a, c(), time, S.settings.remind]"), ['true,true,true,false,true', 'false,true,true,false,false', False, False])
        p.is_('the time', p.do("$('[data-set=remind]').click(); await wait(20); const t = $('#time'); t.value = '20:15'; t.dispatchEvent(new Event('change', { bubbles: true })); return S.settings.remindAt"), '20:15')
        p.is_('what Android does', p.do("PHONE.messages = 'off'; refresh(); for (const t of ['Allow messages', 'Save a copy somewhere else', 'Bring entries back from a copy', 'Put the box on your home screen']) await press(t); return said"), ['messages', 'save', 'open', 'pin']); p.do('scrollTo(0, 0)'); p.look('settings-off')
        p.do("[...$$('button')].find(b => b.dataset.go === 'categories').click(); await wait(20)"); p.look('categories')
        p.is_('only unused categories can go', p.do("return $$('[data-remove]').map(b => b.getAttribute('aria-label'))"), ['Remove Health'])
        p.is_('gone and back', p.do("await press('Remove Health'); const a = S.categories.length; await press('Undo'); return [a, S.categories.length, S.categories[6].name]"), [7, 8, 'Health'])
        p.is_('Back, one step at a time', p.do("const a = []; while (goBack()) a.push(page); return a"), ['settings', 'today'])
def empty():
    with Page('empty', 'empty') as p:
        p.is_('a new app offers the copy, not the box', p.do("return [text().includes('Did you use Daily before?'), text().includes('Put the box'), text().includes('Nothing written yet')]"), [True, False, True]); p.look('today')
        for t in ('Month', 'Habits'): p.do(f"await press('{t}')"); p.look(t.lower())
        p.is_('the first habit: a name and Start', p.do("await press('New'); await line('Read'); await tapN('Start'); return [page, toast(), text().includes('Did you use'), text().includes('Put the box'), $$('.habit').length, text().includes('day 1 of 30')]"), ['today', 'Started\nUndo', False, True, 1, True]); p.look('first')
        p.is_('a note from saving', p.do("PHONE.note = 'The last save was damaged.'; refresh(); const a = text().includes('damaged'); await press('OK'); return [a, text().includes('damaged')]"), [True, False])
def dark():
    with Page('dark', dark=True) as p:
        p.look('today'); p.do("await press('Month')"); p.look('month'); p.do("await press('Habits')"); p.look('habits'); p.do("await press('Edit'); goBack(); goBack(); await press('Settings')"); p.look('settings'); p.do("goBack(); $('.list button').click(); await wait(20)"); p.look('entry')
def large(name, book, size, dark):
    with Page(name, book, dark, size) as p:
        p.look('today'); p.do("scrollTo(0, 9999); await wait(30)"); p.look('today-down'); p.do("await press('Month'); $('.cat').click(); await wait(20)"); p.look('month'); p.do("await press('Habits')"); p.look('habits')
        p.do("$$('.month')[1].click(); await wait(20)"); p.look('days'); p.do("goBack(); await press('Edit')"); p.look('edit'); p.do("goBack(); await news_('Supercalifragilisticexpialidocious', 'خوێندنەوەی کتێبێکی درێژ پێش خەوتن هەموو شەوێک', 'Drink water'); await tapN('More'); await wait(300)"); p.look('new'); p.do("$('.sheet .page').scrollTo(0, 9999); await wait(20)"); p.look('new-down'); p.do("await tapN('Start'); await press('Habits'); await tap('30 days'); await wait(30)"); p.look('tracker'); p.do("goBack(); go('trackerForm/' + S.trackers.at(-1).id); await wait(20)"); p.look('form'); p.do("goBack(); goBack(); DO.dayOff(); await wait(20)"); p.look('dayoff'); p.do("await tapN('OK')"); p.look('grouped'); p.do("await press('Settings')"); p.look('settings'); p.do("goBack(); $('.list button').click(); await wait(20)"); p.look('entry')

def sheet(name):
    """The pictures of each group beside each other, to look at."""
    for name in [name]:
        pics = sorted(OUT.glob(name + '-*.png')); wide = min(4, len(pics)) * 424
        if not pics: continue
        e = BROWSER.page(f'http://127.0.0.1:{PORT}/sheet/empty/app.css', wide, 1854 if len(pics) > 4 else 927, 1); e.js("document.body.style = 'margin:0;background:#777;display:flex;flex-wrap:wrap;gap:12px;align-items:flex-start'; document.body.innerHTML = " + json.dumps(''.join(f'<img width=412 src="data:image/png;base64,{base64.b64encode(f.read_bytes()).decode()}">' for f in pics)) + "; await Promise.all([...document.images].map(i => i.decode()))"); e.shot(OUT / f'sheet_{name}.png'); e.close()

if __name__ == '__main__':
    t = time.time(); server = subprocess.Popen(['sh', str(ROOT / 'check/serve.sh'), str(PORT)], stdout=subprocess.PIPE, stderr=open(OUT / 'server.log', 'w')); BROWSER = None
    jobs = {'money': money, 'month': month, 'habits': habits, 'rest': rest, 'tracker': tracker, 'start': start, 'feel': feel, 'off': off, 'year': year, 'new': new, 'goals': goals, 'over': over, 'gone': gone, 'wild3': lambda: wild('empty', 3), 'wild4': lambda: wild('january', 4), 'wild5': lambda: wild('fresh', 5), 'planner': planner, 'writing': writing, 'thirty': thirty, 'setup': setup, 'ended': ended, 'pdark': lambda: plannerlook('pdark', 1.0, True), 'plarge': lambda: plannerlook('plarge', 1.3, False), 'empty': empty, 'dark': dark, 'long': lambda: large('long', 'long', 1.0, False), 'large': lambda: large('large', 'long', 1.3, False), 'largeexample': lambda: large('largeexample', 'example', 1.3, True)}
    jobs = {k: v for k, v in jobs.items() if k in sys.argv[1:] or not sys.argv[1:]}; MORE = {'start': ['start2', 'finish', 'keyboard', 'keyboardlarge', 'question'], 'year': ['years'], 'new': ['kind']}; names = [n for k in jobs for n in [k, *MORE.get(k, [])]]
    for f in [f for k in names for f in OUT.glob(k + '-*.png')]: f.unlink()
    try:
        assert server.stdout.readline().strip() == b'ready'
        BROWSER = Browser(); print(f'started after {time.time() - t:.0f} s')
        with ThreadPoolExecutor(3) as pool:
            for f in [pool.submit(j) for j in jobs.values()]:
                try: f.result()
                except Exception as x: bad.append('stopped'); print('BAD  stopped:', str(x)[:600])
        print(f'checked after {time.time() - t:.0f} s'); 
        with ThreadPoolExecutor(3) as pool: list(pool.map(sheet, names))
    finally:
        if BROWSER: BROWSER.close()
        subprocess.run(['taskkill', '/F', '/T', '/PID', str(server.pid)], capture_output=True)
    print((OUT / 'server.log').read_text('utf-8', 'replace')[:1500]); print(f'{count[0]} checks, {len(bad)} bad, {time.time() - t:.0f} s'); sys.exit(bool(bad))
