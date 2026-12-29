"""Draws the engraved lines and the seals once, for the pages (patterns.js) and for the box and the entry window (vector drawables). Run it again after a change."""
import math
from pathlib import Path
APP = Path(__file__).parent.parent / 'android/app/src/main'

def closed(points):
    return 'M' + 'L'.join(f'{x:.1f} {y:.1f}' for x, y in points) + 'Z'

def rosette(cx, cy, r, waves, loops):
    """Loops of a wavy ring, each turned a little: the flower on a banknote."""
    out = []
    for j in range(loops):
        p = []
        for a in range(0, 360, 3):
            t = math.radians(a); q = r * (.62 + .38 * math.sin(waves * t + j * 2 * math.pi / loops) * math.cos(j * .35))
            p.append((cx + q * math.cos(t), cy + q * math.sin(t)))
        out.append(closed(p))
    return out

def waves(w, h, n=16):
    return ['M' + 'L'.join(f'{x} {h * (j + .5) / n + 7 * math.sin(x / 26 + j * .55):.1f}' for x in range(0, w + 1, 6)) for j in range(n)]

def seal(r=20.5, teeth=18, depth=1.3, c=22):
    return closed([(c + (r + depth * math.cos(teeth * math.radians(a))) * math.cos(math.radians(a)), c + (r + depth * math.cos(teeth * math.radians(a))) * math.sin(math.radians(a))) for a in range(0, 360, 2)])

big, small, lines, ring = rosette(100, 100, 98, 9, 12), rosette(100, 100, 54, 7, 8), waves(360, 170), seal()
(APP / 'assets/app/patterns.js').write_text('// made by draw/patterns.py\nconst LINES = {\n big: "%s",\n small: "%s",\n waves: "%s",\n seal: "%s"\n};\n' % (''.join(big), ''.join(small), ''.join(lines), ring), encoding='utf-8')

def vector(name, w, h, vw, vh, body, extra=''):
    (APP / f'res/drawable/{name}.xml').write_text(f'<?xml version="1.0" encoding="utf-8"?>\n<!-- made by draw/patterns.py -->\n<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{w}dp" android:height="{h}dp" android:viewportWidth="{vw}" android:viewportHeight="{vh}"{extra}>\n{body}\n</vector>\n', encoding='utf-8')

def stroke(d, color, width, alpha=1.0):
    return f'    <path android:pathData="{d}" android:strokeColor="{color}" android:strokeWidth="{width}" android:strokeAlpha="{alpha}" />'

vector('rosette', 190, 190, 200, 200, '\n'.join([stroke(d, '@color/engraved', .8, .5) for d in big] + [stroke(d, '@color/engraved_red', .8, .5) for d in small]))
vector('waves', 360, 170, 360, 170, '\n'.join(stroke(d, '@color/line', .6, .34) for d in lines))
CHECK = 'M14 22.5L19.5 28L30 16.5'
vector('seal_done', 44, 44, 44, 44, f'''    <path android:pathData="{ring}" android:fillColor="@color/seal" />
    <path android:pathData="M22 5.5a16.5 16.5 0 1 0 0.01 0Z" android:strokeColor="#F4DCD8" android:strokeWidth="1" />
    <path android:pathData="{CHECK}" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />''')
vector('seal_open', 44, 44, 44, 44, f'    <path android:pathData="{ring}" android:fillColor="@color/seal_empty" android:strokeColor="@color/ink" android:strokeWidth="1.4" />')

# ---------- the app's icon and the small one for messages ----------
def check(points, w):
    """The tick as an area, so that it can be a hole."""
    (ax, ay), (bx, by), (cx, cy) = points
    def side(x0, y0, x1, y1): d = math.hypot(x1 - x0, y1 - y0); return -(y1 - y0) / d * w / 2, (x1 - x0) / d * w / 2
    n, m = side(ax, ay, bx, by), side(bx, by, cx, cy); k = 1 + (n[0] * m[0] + n[1] * m[1]) / (w * w / 4); j = ((n[0] + m[0]) / k, (n[1] + m[1]) / k)
    return closed([(ax + n[0], ay + n[1]), (bx + j[0], by + j[1]), (cx + m[0], cy + m[1]), (cx - m[0], cy - m[1]), (bx - j[0], by - j[1]), (ax - n[0], ay - n[1])])

def stamp(c, r, color, hole=None):
    k = r / 20.5; tick = check([(c + (x - 22) * k, c + (y - 22) * k) for x, y in ((14, 22.5), (19.5, 28), (30, 16.5))], 4.2 * k); d = seal(r, 18, 1.3 * k, c)
    return f'    <path android:pathData="{d}{tick if hole is None else ""}" android:fillColor="{color}" android:fillType="evenOdd" />' + (f'\n    <path android:pathData="{tick}" android:fillColor="{hole}" />' if hole else '')

vector('icon_front', 108, 108, 108, 108, stamp(54, 25, '#A8202C', '#FFFFFF'))
vector('icon_mono', 108, 108, 108, 108, stamp(54, 25, '#FFFFFF'))
vector('small', 24, 24, 24, 24, stamp(12, 10.6, '#FFFFFF'))
vector('icon_back', 108, 108, 108, 108, '    <path android:pathData="M0 0H108V108H0Z" android:fillColor="#DDEBE2" />\n' + '\n'.join(stroke(d, '#0B4A43', .5, .45) for d in rosette(54, 54, 50, 9, 12)))
print('drawn')
