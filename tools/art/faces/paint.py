"""The paint box of make_faces.py and make_icons.py: a 16 x 16 picture drawn in our own metals, lit from the top left.

A texel is a place on a ramp (0 dark to 5 light), so light and shade are added to it (`light`) before it is a colour; the ramps are the
plates' (`tools/art/plates/make_plates.py`) and the ones below. Everything is worked out from the picture's name: a run makes the same files again.
"""
import hashlib
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..', '..')
sys.path.insert(0, os.path.join(HERE, '..'))
from plates.make_plates import RAMPS as PLATE_RAMPS  # noqa: E402

TEXTURES = os.path.join(ROOT, 'src/main/resources/assets/void_reclaimer/textures')
CLEAR = (0, 0, 0, 0)

RAMPS = dict(PLATE_RAMPS)
for name, line in {
    'violet': '#1B0F2E #38206A #6238A6 #9160E6 #BC96FA #EBDCFF',
    'ember': '#3A1208 #7A2A10 #C4501A #F08030 #FFB45C #FFE6B0',
    'red': '#2C0A0C #5C1418 #9C2226 #D83A34 #FF7058 #FFC4A8',
    'green': '#0E2414 #1C4A28 #2E7E40 #4CBC5C #8AEC86 #DCFFD0',
    'lime': '#1C2A0C #3A5614 #648E22 #96CC38 #C8F468 #F2FFC4',
    'glass': '#0A121A #12222E #1C3A4A #30607A #5E9CB4 #C6ECF6',
    'cell': '#0C1230 #14204E #1E3276 #2C4CA4 #5078D0 #A8C4F8',
    'steelblue': '#1C2430 #2C3A4C #42566E #5C7694 #82A0BC #B8D0E0',
    'silver': '#2C3036 #50575F #7E868E #A9B1B9 #CED5DB #F4F7F9',
    'canvas': '#6E5C40 #8E7A58 #AE9A74 #CBB88E #E0D0A8 #F2E8C8',
    'oak': '#1E120A #321F12 #4A2E1A #654026 #825638 #A47450',
    'leather': '#2A160E #44261A #623828 #804E38 #A06C50 #C09074',
    'rust': '#2A120A #4A2010 #70341A #964A26 #BA6A3C #DA9A68',
    'stone': '#4A4E52 #6A6E72 #8A8E90 #A6AAAA #C0C4C2 #DCE0DC',
    'void': '#050509 #0A0A12 #10101C #181828 #262640 #42426A',
    'slag': '#121011 #1E1B1B #2C2827 #3C3735 #504946 #6C635E',
    'paper': '#8A7E68 #A89C84 #C4B8A0 #DAD0BA #EAE2D0 #F8F4E8',
    'moss': '#101A12 #1A2A1C #263C28 #345036 #486848 #648464',
    'plumgrey': '#1A1420 #2A2230 #3C3244 #52465C #6E6078 #948A9C',
    'gold': '#4A2C08 #7E4E0E #B87A16 #E6A828 #FCD050 #FFF2A8',
    'pink': '#5A3050 #8A4E78 #BC78A4 #E0A4C8 #F6CCE2 #FFF0F8',
    'carbon': '#0C0B10 #1C1A24 #2E2B38 #464252 #686278 #9C96AE',
    'indigo': '#14104A #2A2A8C #4848B8 #6E70D8 #A0A4F0 #DCE0FF',
    'azure': '#0C3A78 #1460B4 #1E8CE6 #4CB0F8 #8CD4FF #DCF4FF',
    'water': '#10286A #1C48A8 #2F6CD8 #5494F0 #8CBCFA #DCECFF',
    'magenta': '#5A1050 #8E1E80 #C832B0 #F060D4 #FF9CEC #FFE0FA',
    'silt': '#16282A #2A4240 #42605A #5E7E74 #829E90 #AEC4B4',
    'jade': '#063830 #0C5E54 #149080 #30C0A4 #7CE8CC #E0FFF4',
    'sand': '#5A2C14 #8A4A20 #B46A34 #D88E50 #F0B478 #FFDCB0',
    'sky': '#1C4A6C #2E6E94 #4A96BA #78BCD6 #AADEEC #E2F8FC',
}.items():
    RAMPS[name] = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in line.split()]
ALL = (0, 0, 15, 15)


def chance(*key):
    return int.from_bytes(hashlib.blake2b(repr(key).encode(), digest_size=4).digest(), 'big') / 2 ** 32


def colour(ramp, v):
    v = min(5, max(0, round(v * 4) / 4))
    k = min(4, int(v))
    a, b = RAMPS[ramp][k], RAMPS[ramp][k + 1]
    return tuple(round(a[c] * (1 - v + k) + b[c] * (v - k)) for c in range(3))


class Face:
    def __init__(self, name, ramp=None, v=2.5, grain=.35):
        self.name = name
        self.at = [[None] * 16 for _ in range(16)]
        self.tints = []
        self.alpha = {}
        if ramp:
            self.fill(ALL, ramp, v, grain)

    # Texels
    def put(self, x, y, ramp, v):
        if 0 <= x < 16 and 0 <= y < 16:
            self.at[y][x] = (ramp, v)

    def light(self, x, y, by):
        if 0 <= x < 16 and 0 <= y < 16 and self.at[y][x]:
            ramp, v = self.at[y][x]
            self.at[y][x] = (ramp, v + by)

    def clear(self, box):
        for x, y in texels(box):
            self.at[y][x] = None

    # Plain metal: soft blotches three to five texels wide, and a little grain
    def fill(self, box, ramp, v, grain=.35):
        def lattice(i, j):
            return chance(self.name, ramp, 'b', i, j) - .5

        for x, y in texels(box):
            i, j, fx, fy = x // 4, y // 4, x % 4 / 4, y % 4 / 4
            soft = (lattice(i, j) * (1 - fx) + lattice(i + 1, j) * fx) * (1 - fy) + (lattice(i, j + 1) * (1 - fx) + lattice(i + 1, j + 1) * fx) * fy
            self.put(x, y, ramp, v + grain * (1.8 * soft + .8 * (chance(self.name, 'g', x, y) - .5)))

    # Edges of a box: raised (light at the top left) or sunk
    def raised(self, box=ALL, by=.9):
        x0, y0, x1, y1 = box
        for x, y in texels(box):
            up, down = x == x0 or y == y0, x == x1 or y == y1
            if up != down:
                self.light(x, y, by if up else -by)

    def sunk(self, box, ramp=None, v=1.4, grain=.3, shadow=.9, lip=.6):
        x0, y0, x1, y1 = box
        if ramp:
            self.fill(box, ramp, v, grain)
        for x in range(x0, x1 + 1):
            self.light(x, y0, -shadow)
            self.light(x, y1 + 1, lip)
        for y in range(y0 + 1, y1 + 1):
            self.light(x0, y, -shadow * .7)
        for y in range(y0, y1 + 1):
            self.light(x1 + 1, y, lip * .7)

    def plate(self, box, ramp, v, grain=.35, by=.9, shadow=.8):
        """A plate lying on what is there: its own light edge and dark edge, and its shadow to the lower right."""
        x0, y0, x1, y1 = box
        self.fill(box, ramp, v, grain)
        self.raised(box, by)
        for x in range(x0 + 1, x1 + 2):
            self.light(x, y1 + 1, -shadow)
        for y in range(y0 + 1, y1 + 1):
            self.light(x1 + 1, y, -shadow)

    def bolts(self, places, ramp='brass', v=4.2):
        for x, y in places:
            self.put(x, y, ramp, v)
            self.light(x + 1, y, -.5)
            self.light(x, y + 1, -.9)

    def bar(self, box, ramp, v=3, across=None, by=1.1):
        """A round bar or pipe: bright a little above its middle, dark below. It runs the longer way of its box unless `across` says so."""
        x0, y0, x1, y1 = box
        flat = (x1 - x0 >= y1 - y0) if across is None else across == 'x'
        n = (y1 - y0 if flat else x1 - x0) + 1
        for x, y in texels(box):
            t = ((y - y0 if flat else x - x0) + .5) / n
            self.put(x, y, ramp, v + by * (1 - 2.4 * abs(t - .32)) - (.6 if t > .75 else 0))

    def slots(self, box, v=.4, lip=.7, step=3, ramp='iron', up=False):
        """Louvres: a dark slot and the lit edge under it, every `step` texels."""
        x0, y0, x1, y1 = box
        for x, y in texels(box):
            k = (x - x0 if up else y - y0) % step
            if k == 0:
                self.put(x, y, ramp, v)
            elif k == 1:
                self.light(x, y, lip)

    # Round things: the middle is in texels, 7.5 for the middle of the face
    def disc(self, cx, cy, r, ramp, v, dome=1.2, edge=0):
        for x, y in texels(ALL):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            if d <= r:
                self.put(x, y, ramp, v - dome * (dx + dy) / (1.4 * max(r, 1)) - (edge if d > r - 1 else 0))

    def ring(self, cx, cy, inner, outer, ramp, v, by=1.1):
        for x, y in texels(ALL):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            if inner < d <= outer:
                self.put(x, y, ramp, v - by * (dx + dy) / (1.4 * d))

    def shade_round(self, cx, cy, r, by=-.8):
        """The shadow of a round thing, one texel down and right."""
        for x, y in texels(ALL):
            if math.hypot(x - cx - .8, y - cy - .8) <= r < math.hypot(x - cx, y - cy):
                self.light(x, y, by)

    def lens(self, cx, cy, r, ramp, v=2.4, lit=0):
        """Glass in a bezel: dark to the top left, light gathered at the lower right, and a highlight."""
        for x, y in texels(ALL):
            dx, dy = x - cx, y - cy
            d = math.hypot(dx, dy)
            if d <= r:
                self.put(x, y, ramp, v + lit * (1 - d / (r + .5)) + .8 * (dx + dy) / (1.4 * max(r, 1)) - (.7 if d > r - .8 and not lit else 0))
        s = max(1, round(r * .45))
        self.put(math.floor(cx - s + .5), math.floor(cy - s + .5), ramp, 5)

    def glow(self, cx, cy, r, ramp, strength=.5, v=3.5):
        self.tints.append((lambda x, y: strength * max(0, 1 - math.hypot(x - cx, y - cy) / r), colour(ramp, v)))

    def glow_line(self, box, reach, ramp, strength=.45, v=3.5):
        x0, y0, x1, y1 = box

        def at(x, y):
            d = math.hypot(max(x0 - x, 0, x - x1), max(y0 - y, 0, y - y1))
            return strength * max(0, 1 - d / (reach + 1)) if d else 0
        self.tints.append((at, colour(ramp, v)))

    def line(self, points, ramp, v):
        for (ax, ay), (bx, by) in zip(points, points[1:]):
            n = max(abs(bx - ax), abs(by - ay), 1)
            for k in range(n + 1):
                self.put(round(ax + (bx - ax) * k / n), round(ay + (by - ay) * k / n), ramp, v)

    def sprite(self, rows, ink, ox=0, oy=0):
        """A letter a texel: `ink` says each letter's ramp and step; '.' leaves what is there."""
        for y, row in enumerate(rows.split()):
            for x, c in enumerate(row):
                if c != '.':
                    self.put(ox + x, oy + y, *ink[c])

    def stains(self, n, ramp='iron', by=-.7, seed='s'):
        """Streaks running down from a point, and scorch."""
        for k in range(n):
            x, y, long = (int(chance(self.name, seed, k, i) * m) for i, m in enumerate((16, 11, 6)))
            for d in range(long + 2):
                self.light(x, y + d, by * (1 - d / (long + 3)))
                if d < 2:
                    self.light(x + 1, y + d, by * .5)

    def rusty(self, n, ramp='rust', v=2.6):
        for k in range(n):
            x, y = (int(chance(self.name, 'r', k, i) * 16) for i in range(2))
            for dx, dy in ((0, 0), (1, 0), (0, 1), (0, 2), (1, 1))[:2 + int(chance(self.name, 'rn', k) * 4)]:
                if x + dx < 16 and y + dy < 16 and self.at[y + dy][x + dx]:
                    self.put(x + dx, y + dy, ramp, v + .8 * (chance(self.name, 'rv', x + dx, y + dy) - .5) - .3 * dy)

    def rows(self):
        out = []
        for y in range(16):
            row = []
            for x in range(16):
                if self.at[y][x] is None:
                    row.append(CLEAR)
                    continue
                c = self.at[y][x]
                c = c[1] if c[0] == 'rgb' else colour(*c)
                for tint, to in self.tints:
                    t = round(tint(x, y) * 8) / 8
                    c = tuple(round(c[i] + (to[i] - c[i]) * t) for i in range(3))
                row.append(c + (self.alpha.get((x, y), 255),))
            out.append(row)
        return out


def texels(box):
    x0, y0, x1, y1 = box
    return [(x, y) for y in range(max(0, y0), min(15, y1) + 1) for x in range(max(0, x0), min(15, x1) + 1)]


CORNERS = ((1, 1), (14, 1), (1, 14), (14, 14))


def casing(name, ramp='andesite', v=3.1, inner=None, deep=2.1, bolts='brass', grain=.35):
    """A machine's face: a raised rim two texels wide with a bolt in each corner, round a panel sunk into it."""
    f = Face(name, ramp, v, grain)
    f.raised()
    f.sunk((2, 2, 13, 13), inner or ramp, deep, grain)
    if bolts:
        f.bolts(CORNERS, bolts)
    return f


def slab_plate(name, ramp='andesite', v=2.7, bolts='brass', at=CORNERS, grain=.35):
    """A plain back plate: raised, with four bolts."""
    f = Face(name, ramp, v, grain)
    f.raised()
    if bolts:
        f.bolts(at, bolts)
    return f
