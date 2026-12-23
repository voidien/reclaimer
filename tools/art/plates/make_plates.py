#!/usr/bin/env python3
"""Makes the hull plate textures from the picked takes of the hull art run (2026-12-22) and the colour ramps below.

    python3 tools/art/plates/make_plates.py            # writes the textures
    python3 tools/art/plates/make_plates.py --check    # says whether the files are what this makes (exit 1 if not)
    python3 tools/art/plates/make_plates.py --sheet OUT.png   # one picture of them all, five times their size, to look at
    python3 tools/art/plates/make_plates.py --sheets OUT.png  # the same of the joined sheets (NAME_sheet.png), each twice across

A take (`takes/NAME.png`) is six 16 x 16 faces under each other, as they were drawn: north, east, south, west, up, down. Only its light
and dark is used: each texel's brightness picks a place along a ramp, so another look is another ramp here and one run of this script.
Three of the paints have no take: looks.py draws them.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..', '..')
sys.path.insert(0, os.path.join(HERE, '..'))
sys.path.insert(0, HERE)
import looks  # noqa: E402
from pngutil import png_read, png_write  # noqa: E402

BLOCKS = os.path.join(ROOT, 'src/main/resources/assets/void_reclaimer/textures/block')
FACES = ('north', 'east', 'south', 'west', 'up', 'down')

# Six steps a metal, dark to light. The first five are the model kit's (tools/art/models/kit/kit.js, RAMP); the paints are ours here.
RAMPS = {
    'metallic': '#3C444C #5F6A74 #8A949D #B8C2CC #CBD3DB #DCE3EA',
    'andesite': '#2E3236 #43484D #5B6166 #767C80 #959A9C #B6BAB9',
    'iron': '#0E0F13 #16181E #20232B #2C3039 #3A3F4A #4C5260',
    'brass': '#4A3214 #6E4B1C #96682A #BF8B3A #E0B054 #F5D88A',
    'copper': '#3B1E14 #5E2E1D #8A4428 #B65E36 #D98250 #F0A97A',
    'plum': '#22152B #38233F #53365F #6E4C7B #8C6A98 #B396BC',
    'teal': '#0F2A32 #1A434D #28626E #3A8290 #5CA5B0 #93CBD1',
    'white': '#56585A #85878A #B0B1AF #D2D1CB #E4E2DB #F6F4EC',
    'black': '#08090B #101215 #181A1F #22252B #30343C #474C56',
    'yellow': '#4A3209 #7A5711 #AF801A #DDA728 #EFC24A #FAE08C',
}
RAMPS = {k: [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in v.split()] for k, v in RAMPS.items()}

# The texture: (the take, its ramp, where on the ramp its darkest and lightest texels go).
PLATES = {
    'light_alloy_plating': ('light', 'metallic', .9, 4.2),
    'hull_plating': ('plate', 'andesite', .4, 4.3),
    'armored_plating': ('armored', 'iron', .6, 5),
    'plum_hull_plating': ('plate', 'plum', .4, 4.3),
    'cyan_hull_plating': ('plate', 'teal', .4, 4.3),
    'pale_hull_plating': ('plate', 'white', .3, 4.4),
    'dark_hull_plating': ('plate', 'black', .4, 4.6),
    'hazard_plating': ('plate', 'yellow', .4, 4.4),
}
# A Hull Plate with a part of another take set into it: (the take, its face, its ramps, the part's columns and rows).
INLAID = {
    'wired_hull_plate': ('wired', 'north', ('iron', 'andesite', 'copper', 'cyan'), range(16), range(5, 10)),
    'wired_hull_plate_end': ('wired', 'up', ('iron', 'andesite', 'copper', 'cyan'), range(4, 12), range(4, 12)),
}
RAMPS['cyan'] = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in '#1A86A6 #2FC0E0 #5AD8F0 #8BE8F7 #C4F4FD #E6FBFF'.split()]
STEPS = 14
# Cover Frames, drawn here: a raised rim, a dark well and a brace across it, each in its grade's metal.
FRAMES = {'light_cover_frame': 'metallic', 'cover_frame': 'andesite', 'armored_cover_frame': 'iron'}

# The Plate Carver's icon, drawn here: a letter a texel, each a step of a metal ('.' is nothing).
ITEMS = os.path.join(ROOT, 'src/main/resources/assets/void_reclaimer/textures/item')
INK = {'k': ('iron', 0), 'a': ('metallic', 1), 'b': ('metallic', 3), 'c': ('metallic', 5), 'C': ('cyan', 2), 'x': ('brass', 2), 'y': ('brass', 3), 'z': ('brass', 5),
       'g': ('iron', 3), 'h': ('iron', 5)}
CARVER = '''
............kk..
...........kCck.
..........kCbbk.
.........kCbbak.
........kCbbak..
.......kCbbak...
......kkbbak....
.....kyykak.....
....kyzyyk......
....kxyyxk......
...kghxxk.......
..kghgkk........
.kghgk..........
.khgk...........
.kkk............
................
'''.split()

# Trims, drawn here: strips two texels wide along the four edges and through the middle, each where the block's six models have it (TrimLine).
TRIMS = {'brass_trim_strip': 'brass', 'copper_trim_strip': 'copper'}
# The sheets: 4 x 4 blocks of plate that repeat over a hull (client/render/JoinedPlateModel). A panel is (its first block across and down,
# its width and height in blocks); the seams between the blocks of one panel are painted over, so the plates join into bigger ones.
SHEET = 4
BRICK = ((0, 0, 2, 1), (2, 0, 2, 1), (1, 1, 2, 1), (3, 1, 2, 1), (0, 2, 2, 1), (2, 2, 2, 1), (1, 3, 2, 1), (3, 3, 2, 1))
PANELS = {
    'light': ((0, 0, 3, 1), (3, 0, 1, 1), (0, 1, 1, 1), (1, 1, 3, 1), (0, 2, 2, 1), (2, 2, 2, 1), (0, 3, 1, 1), (1, 3, 3, 1)),
    'plate': BRICK,
    'armored': ((0, 0, 2, 2), (2, 0, 2, 2), (1, 2, 2, 2), (3, 2, 2, 2)),
}


def take(name):
    with open(os.path.join(HERE, 'takes', name + '.png'), 'rb') as f:
        px = png_read(f.read())
    return {face: px[16 * i:16 * i + 16] for i, face in enumerate(FACES)}


def light(p):
    return .3 * p[0] + .59 * p[1] + .11 * p[2]


def shade(px, ramp, lo, hi):
    """The picture's light and dark in one metal: from the darkest fiftieth to the lightest, along the ramp in STEPS steps."""
    order = sorted(light(p) for row in px for p in row)
    a, b = order[len(order) // 50], order[-len(order) // 50]

    def one(p):
        t = round(min(1, max(0, (light(p) - a) / max(1, b - a))) * STEPS) / STEPS
        v = lo + (hi - lo) * t
        k = min(4, int(v))
        return tuple(round(ramp[k][c] * (1 - v + k) + ramp[k + 1][c] * (v - k)) for c in range(3)) + (255,)
    return [[one(p) for p in row] for row in px]


def cut(px, ramps):
    """The picture in our own metals, its hues kept: each texel takes the nearest colour of the ramps."""
    colours = [c for r in ramps for c in RAMPS[r]]
    return [[min(colours, key=lambda c: 3 * (c[0] - p[0]) ** 2 + 4 * (c[1] - p[1]) ** 2 + 2 * (c[2] - p[2]) ** 2) + (255,)
             for p in row] for row in px]


def copper_band(px, y):
    """Armored plate's mark: a copper strip three texels high, light on top."""
    for k, step in ((0, 4), (1, 3), (2, 1)):
        px[(y + k) % len(px)] = [RAMPS['copper'][step] + (255,)] * len(px[0])


def stripes(px, plain):
    """Hazard paint: slanting stripes of the yellow plate and the dark one, the rim and the bolts showing through both."""
    return [[px[y][x] if (x + y) % 16 < 8 else plain[y][x] for x in range(len(px[0]))] for y in range(len(px))]


def level(px):
    """The face without its slow fade from one edge to the other, which would show as a step where two blocks of a panel meet."""
    inner = range(3, 13)
    mid = sum(inner) / len(inner)
    spread = sum((i - mid) ** 2 for i in inner) * len(inner)
    across = sum((x - mid) * light(px[y][x]) for y in inner for x in inner) / spread
    down = sum((y - mid) * light(px[y][x]) for y in inner for x in inner) / spread
    return [[tuple(c - across * (x - mid) - down * (y - mid) for c in p[:3]) for x, p in enumerate(row)] for y, row in enumerate(px)]


def sheet(faces, panels):
    """A sheet of 4 x 4 blocks: a seam inside a panel is painted over with the plate beside it, mirrored, so its blotches run on."""
    size, n = 16 * SHEET, 0
    out = [[None] * size for _ in range(size)]
    for bx, by, w, h in panels:
        for y in range(h):
            for x in range(w):
                q = [list(row) for row in faces[n % len(faces)]]
                n += 1
                for row in q:
                    if x > 0:
                        row[0:5] = row[5:10][::-1]
                    if x < w - 1:
                        row[11:16] = row[6:11][::-1]
                if y > 0:
                    q[0:5] = [list(row) for row in q[5:10][::-1]]
                if y < h - 1:
                    q[11:16] = [list(row) for row in q[6:11][::-1]]
                left, top = (bx + x) % SHEET * 16, (by + y) % SHEET * 16
                for i in range(16):
                    out[top + i][left:left + 16] = q[i]
    return out


def sheets():
    """Each plate's sheet, from the four sides of its take, so no two blocks beside each other are the same."""
    out = {}
    for name, (of, ramp, lo, hi) in PLATES.items():
        sides = [level(take(of)[side]) for side in FACES[:4]]
        px = sheet([shade(q, RAMPS[ramp], lo, hi) for q in sides], PANELS[of])
        if name == 'armored_plating':
            copper_band(px, 15)
            copper_band(px, 47)
        if name == 'hazard_plating':
            px = stripes(px, sheet([shade(q, RAMPS['black'], .4, 4.6) for q in sides], PANELS[of]))
        out[name + '_sheet'] = px
    out.update({name + '_sheet': paint(False) for name, paint in looks.PAINTS.items()})
    return out


def frame(ramp):
    """A Cover Frame's face: a rim two texels wide, lit from above, a bolt in each corner, a sunk panel and a cross brace with a copper hub."""
    def one(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            if {x, y} <= {1, 14}:
                return ramp[5]
            lit = y == edge or x == edge
            return ramp[(4 if lit else 2) if edge == 0 else 3]
        if 6 <= x <= 9 and 6 <= y <= 9:
            return RAMPS['copper'][4 if {x, y} <= {7, 8} else 3 if y == 6 else 2]
        a, b = x - y, x + y - 15
        if abs(a) <= 1 or abs(b) <= 1:
            return ramp[4 if a in (0, 1) and abs(b) > 1 or b in (-1, 0) and abs(a) > 1 else 2]
        return ramp[1 if edge == 2 and (y == 2 or x == 2) else 0 if (x + y) % 5 else 1]
    return [[one(x, y) + (255,) for x in range(16)] for y in range(16)]


def trim(ramp):
    """A trim's texture: a bright outer line and a dark inner one, a rivet every eight texels, and plain metal in the four squares between."""
    def strip(along, inner):
        if along % 8 in (3, 4):
            return ramp[5 if not inner else 1]
        return ramp[4 if not inner else 2]

    def one(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            return strip(x if y in (edge, 15 - edge) else y, edge == 1)
        if x in (7, 8) or y in (7, 8):
            return strip(y, x == 8) if x in (7, 8) else strip(x, y == 8)
        return ramp[3]
    return [[one(x, y) + (255,) for x in range(16)] for y in range(16)]


def housing():
    """An Engine Housing's side, the exhaust at the top: a heat-stained copper lip, a dark gap, cooling ribs, a brass band and a foot."""
    steel, iron, copper, brass = (RAMPS[r] for r in ('andesite', 'iron', 'copper', 'brass'))

    def one(x, y):
        if y < 3:
            return copper[(4, 3, 1)[y]] if (x * 7 + y * 3) % 11 else copper[(5, 2, 1)[y]]
        if y == 3 or y == 15:
            return iron[1]
        if y == 11 or y == 14:
            return steel[4 if y == 11 else 1]
        if y in (12, 13):
            return brass[(5 if y == 12 else 1) if x % 8 in (3, 4) else (4 if y == 12 else 2)]
        return (steel[4], steel[3], steel[2], iron[2 if y > 4 else 1])[x % 4]
    return [[one(x, y) + (255,) for x in range(16)] for y in range(16)]


def housing_end():
    """Its two ends: dark plate with a grid of heads, a lit rim to the top left."""
    steel, iron = RAMPS['andesite'], RAMPS['iron']

    def one(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            return steel[3 if 0 in (x, y) else 1]
        if x % 4 == 2 and y % 4 == 2:
            return steel[3]
        if x % 4 == 3 and y % 4 == 3:
            return iron[0]
        return iron[4 if (x // 4 + y // 4) % 2 else 3]
    return [[one(x, y) + (255,) for x in range(16)] for y in range(16)]


def vent():
    """The Hull Vent's louvres and the dark well behind them, the Hull Grille's bars and the Hull Pipe: (its barrel, 4 x 9, at the top left; its
    collar's edge and a joint's face at 5, 0; the open end below them)."""
    steel, iron, copper = RAMPS['andesite'], RAMPS['iron'], RAMPS['copper']
    clear = (0, 0, 0, 0)

    def solid(one):
        return [[one(x, y) + (255,) for x in range(16)] for y in range(16)]

    def bar(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            corner = {x, y} <= {1, 14}
            return steel[5 if corner else (4 if 0 in (x, y) else 2) if edge == 0 else 3] + (255,)
        return (steel[(4, 2)[y % 4 // 2 if y % 4 > 1 else 0]] if y % 4 == 2 else steel[1]) + (255,) if y % 4 in (2, 3) else iron[2] + (255,) if x in (7, 8) else clear

    def pipe(x, y):
        if x < 4:
            return copper[(3, 5, 4, 2)[x]] if y % 8 != 7 else copper[(2, 4, 3, 1)[x]]
        if y < 2:
            return copper[(5, 2)[y]]
        if y < 8 and 5 <= x <= 10:
            edge = min(x - 5, 10 - x, y - 2, 7 - y)
            return copper[(4 if x == 5 or y == 2 else 1) if edge <= 0 else 5 if (x, y) in ((6, 3), (9, 6)) else 3]
        edge = min(x - 4, 9 - x, y - 9, 14 - y)
        return copper[4] if edge <= 0 else copper[2] if edge == 1 else iron[0]
    return {'hull_vent_slat': solid(lambda x, y: steel[(5, 4, 4, 3)[y % 4]] if x % 8 != 7 else steel[2]),
            'hull_vent_well': solid(lambda x, y: iron[1] if min(x, y, 15 - x, 15 - y) < 3 or (x + y) % 4 else iron[2]),
            'hull_grille': [[bar(x, y) for x in range(16)] for y in range(16)], 'hull_pipe': solid(pipe)}


def trim_icon(ramp):
    """A trim in the hand: two strips side by side, slanting up to the right, with their rivets."""
    def one(x, y):
        at, across = (x - y + 15) // 2, x + y - 15
        if not 2 <= at <= 13:
            return (0, 0, 0, 0)
        for middle in (-3, 3):
            d = across - middle
            if abs(d) <= 2:
                return (RAMPS['iron'][1] if d == 2 or at in (2, 13) else ramp[5] if d == -1 and at % 4 == 0 else ramp[{-2: 1, -1: 4, 0: 3, 1: 2}[d]]) + (255,)
        return (0, 0, 0, 0)
    return [[one(x, y) for x in range(16)] for y in range(16)]


def drawn():
    """The block textures with no take behind them: drawn here from nothing."""
    out = {name: frame(RAMPS[ramp]) for name, ramp in FRAMES.items()}
    out.update({name: trim(RAMPS[ramp]) for name, ramp in TRIMS.items()})
    out.update(engine_housing=housing(), engine_housing_end=housing_end())
    out.update(vent())
    out.update({name: paint(True) for name, paint in looks.PAINTS.items()})
    return out


def icons():
    out = {name: trim_icon(RAMPS[ramp]) for name, ramp in TRIMS.items()}
    out['plate_carver'] = [[(0, 0, 0, 0) if c == '.' else RAMPS[INK[c][0]][INK[c][1]] + (255,) for c in row] for row in CARVER]
    return out


def pictures():
    out = {}
    for name, (of, ramp, lo, hi) in PLATES.items():
        face = take(of)['north']
        px = shade(face, RAMPS[ramp], lo, hi)
        if name == 'armored_plating':
            copper_band(px, 7)
        if name == 'hazard_plating':
            px = stripes(px, shade(face, RAMPS['black'], .4, 4.6))
        out[name] = px
    for name, (of, face, ramps, columns, rows) in INLAID.items():
        px, part = [list(row) for row in out['hull_plating']], cut(take(of)[face], ramps)
        for y in rows:
            for x in columns:
                px[y][x] = part[y][x]
        out[name] = px
    out.update(drawn())
    return out


def main(args):
    pics = pictures()
    items = icons()
    if args[:1] == ['--sheets']:
        rows = []
        big = list(sheets().values())
        for a, b in zip(big[::2], big[1::2]):
            rows += [[p for p in left * 2 + right * 2 for _ in range(4)] for left, right in zip(a, b) for _ in range(4)]
        with open(args[1], 'wb') as f:
            f.write(png_write(rows))
        return 0
    if args[:1] == ['--sheet']:
        rows = []
        for name, px in pics.items():
            line = [row * 3 for row in px] * 2
            rows += [[p for p in row for _ in range(5)] for row in line for _ in range(5)]
        half = len(rows) // 2 // 160 * 160
        a, b = rows[:half], rows[half:]
        gap = [(30, 32, 40, 255)] * 10
        b += [[(30, 32, 40, 255)] * len(b[0])] * (len(a) - len(b))
        a += [[(30, 32, 40, 255)] * len(a[0])] * (len(b) - len(a))
        with open(args[1], 'wb') as f:
            f.write(png_write([p + gap + q for p, q in zip(a, b)]))
        return 0
    pics.update(sheets())
    stale = []
    for folder, name, px in [*((BLOCKS, *one) for one in pics.items()), *((ITEMS, *one) for one in items.items())]:
        path = os.path.join(folder, name + '.png')
        if args[:1] == ['--check']:
            if not os.path.exists(path) or png_read(open(path, 'rb').read()) != px:
                stale.append(name)
        else:
            with open(path, 'wb') as f:
                f.write(png_write(px))
    if stale:
        print('not what tools/art/plates/make_plates.py makes: ' + ', '.join(stale) + '; run it')
        return 1
    print('%d plate textures %s' % (len(pics) + len(items), 'checked' if args else 'written'))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
