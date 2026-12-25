#!/usr/bin/env python3
"""Makes the textures of the Marking (hull/MarkingBlock): painted lines, arrows, digits, letters, warning signs and the landing circle.

    python3 tools/art/markings/make_markings.py            # writes the textures
    python3 tools/art/markings/make_markings.py --check    # says whether the files are what this makes (exit 1 if not)
    python3 tools/art/markings/make_markings.py --sheet OUT.png   # one picture of them all on hull plate, to look at

Everything but the signs is near white, for the game to tint with a dye. A line runs from edge to edge, in the middle of the block, so the next
block's goes on with it. The landing circle has a picture for each width in blocks, 16 texels a block.
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', '..', '..')
sys.path.insert(0, os.path.join(HERE, '..'))
from faces.paint import chance  # noqa: E402
from plates.make_plates import RAMPS, plate  # noqa: E402
from pngutil import png_read, png_write  # noqa: E402

TEXTURES = os.path.join(ROOT, 'src/main/resources/assets/void_reclaimer/textures')
OUT = os.path.join(TEXTURES, 'block/marking')
CLEAR = (0, 0, 0, 0)
WIDEST = 9  # hull/MarkRing.WIDEST

# Strokes of the letters, three texels thick, in a field 9 wide and 13 high: a b c the top, middle and foot; l L the left side's upper and
# lower half, r R the right's; m the middle upright.
BARS = {'a': (0, 0, 8, 2), 'b': (0, 5, 8, 7), 'c': (0, 10, 8, 12), 'l': (0, 0, 2, 7), 'L': (0, 5, 2, 12), 'r': (6, 0, 8, 7), 'R': (6, 5, 8, 12), 'm': (3, 0, 5, 12)}
# Each: its strokes, the corners cut off it, the texels added and the ones taken away.
GLYPHS = {
    '0': ('acLlrR', [(0, 0), (8, 0), (0, 12), (8, 12)], [(4, 5), (4, 6), (4, 7)]), '1': ('mc', [], [(1, 2), (2, 1), (2, 2), (2, 3), (1, 3)]), '2': ('abcrL', [(0, 0), (8, 0), (8, 7), (0, 5)]),
    '3': ('abcrR', [(0, 0), (8, 0), (8, 12), (0, 12), (8, 6)], [], [(0, 5), (1, 5), (0, 6), (1, 6), (0, 7), (1, 7)]), '4': ('lrRb', [(0, 7)]),
    '5': ('ablRc', [(8, 5), (8, 12), (0, 12), (0, 7)]), '6': ('abclLR', [(0, 0), (8, 0), (8, 5), (0, 12), (8, 12)]), '7': None, '8': ('abclLrR', [(0, 0), (8, 0), (0, 12), (8, 12), (0, 6), (8, 6)]),
    '9': ('abcrRl', [(0, 0), (8, 0), (0, 7), (0, 12), (8, 12)]),
    'a': ('ablLrR', [(0, 0), (8, 0)]), 'b': ('abclLrR', [(8, 0), (8, 6), (8, 12)]), 'c': ('aclL', [(0, 0), (8, 0), (0, 12), (8, 12)], [(6, 3), (7, 3), (8, 3), (6, 9), (7, 9), (8, 9)]),
    'd': ('aclLrR', [(8, 0), (7, 0), (8, 1), (8, 12), (7, 12), (8, 11)]), 'e': ('abclL', [], [], [(7, 5), (8, 5), (7, 6), (8, 6), (7, 7), (8, 7)]),
    'f': ('ablL', [], [], [(7, 5), (8, 5), (7, 6), (8, 6), (7, 7), (8, 7)]),
    'g': ('aclLR', [(0, 0), (8, 0), (0, 12), (8, 12)], [(6, 3), (7, 3), (8, 3), (5, 6), (5, 7), (5, 8), (4, 6), (4, 7), (4, 8)], [(6, 5), (7, 5), (8, 5)]),
    'h': ('blLrR', []), 'i': ('mac', [], [], [(0, y) for y in range(13)] + [(8, y) for y in range(13)]), 'j': ('crR', [(0, 12), (8, 12)], [(0, 9), (1, 9), (2, 9), (0, 8), (1, 8), (2, 8)]),
    'k': None, 'l': ('clL', []), 'm': None, 'n': None, 'o': ('acLlrR', [(0, 0), (8, 0), (0, 12), (8, 12)]), 'p': ('ablLr', [(8, 0), (8, 7)]),
    'q': ('acLlrR', [(0, 0), (8, 0), (0, 12)], [(5, 8), (4, 8), (5, 9), (4, 7)]), 'r': None, 's': ('ablRc', [(0, 0), (8, 0), (0, 7), (8, 5), (0, 12), (8, 12)], [(6, 3), (7, 3), (8, 3), (0, 9), (1, 9), (2, 9)]),
    't': ('am', []), 'u': ('clLrR', [(0, 12), (8, 12)]), 'v': None, 'w': None, 'x': None, 'y': None, 'z': None,
}
# The ones with slanting strokes, drawn out.
DRAWN = {
    '7': '######### ######### ######### ......### .....###. .....###. ....###.. ....###.. ...###... ...###... ..###.... ..###.... ..###....',
    'k': '###...### ###...### ###..###. ###.###.. ######... #####.... ####..... #####.... ######... ###.###.. ###..###. ###...### ###...###',
    'm': '##.....## ###...### ####.#### ######### ######### ###.#.### ###...### ###...### ###...### ###...### ###...### ###...### ###...###',
    'n': '###...### ###...### ####..### ####..### #####.### #####.### ######### ###.##### ###.##### ###..#### ###..#### ###...### ###...###',
    'r': '########. ######### ######### ###...### ###...### ######### ########. #######.. ###.###.. ###..###. ###..###. ###...### ###...###',
    'v': '###...### ###...### ###...### ###...### ###...### ###...### ###...### .###.###. .###.###. .###.###. ..#####.. ..#####.. ...###...',
    'w': '###...### ###...### ###...### ###...### ###...### ###...### ###.#.### ######### ######### ####.#### ####.#### ###...### ##.....##',
    'x': '###...### ###...### ###...### .###.###. .###.###. ..#####.. ...###... ..#####.. .###.###. .###.###. ###...### ###...### ###...###',
    'y': '###...### ###...### ###...### .###.###. .###.###. ..#####.. ..#####.. ...###... ...###... ...###... ...###... ...###... ...###...',
    'z': '######### ######### ######### .....###. .....###. ....###.. ...###... ..###.... .###..... .###..... ######### ######### #########',
}


def paint(name, size, on):
    """White paint wherever {@code on(x, y)} says, a little uneven as a roller leaves it."""
    def one(x, y):
        if not on(x, y):
            return CLEAR
        v = 246 - int(18 * chance(name, 'b', x // 3, y // 2)) - int(12 * chance(name, x, y))
        return (v, v, v, 255)
    return [[one(x, y) for x in range(size)] for y in range(size)]


def slants(s):
    # Five of eight, evenly about 15 (7 of 8): the same after half a turn, so stripes laid the other way round still join.
    return s % 8 in (5, 6, 7, 0, 1)


def glyph(name):
    if name in DRAWN:
        rows = DRAWN[name].split()
        return lambda x, y: 0 <= x - 3 < 9 and 0 <= y - 1 < 13 and rows[y - 1][x - 3] == '#'
    strokes, cut, more, less = (*GLYPHS[name], [], [])[:4]
    texels = {(x, y) for s in strokes for x in range(BARS[s][0], BARS[s][2] + 1) for y in range(BARS[s][1], BARS[s][3] + 1)}
    texels = (texels - set(cut) - set(less)) | set(more)
    return lambda x, y: (x - 3, y - 1) in texels


def lines():
    def mid(v):
        return 6 <= v <= 9

    def pair(v):
        return v in (4, 5, 10, 11)

    def double_corner(x, y):
        return max(4 - x, 4 - y) <= 0 and (x <= 5 or y <= 5) or x >= 10 and y >= 10 and (x <= 11 or y <= 11)

    def band(v):
        return 3 <= v <= 12

    def hazard_corner(x, y):
        if x < 3 or y < 3 or x > 12 and y > 12:
            return False
        return slants(x + y) if x > y else slants(y + 15 - x)
    return {
        'line': lambda x, y: mid(y),
        'dashed_line': lambda x, y: mid(y) and 3 <= x <= 12,
        'line_corner': lambda x, y: mid(y) and x >= 6 or mid(x) and y >= 6,
        'line_tee': lambda x, y: mid(y) or mid(x) and y >= 6,
        'line_cross': lambda x, y: mid(y) or mid(x),
        'double_line': lambda x, y: pair(y),
        'double_corner': double_corner,
        'hazard_stripes': lambda x, y: band(y) and slants(x + y),
        'hazard_corner': hazard_corner,
    }


def arrows():
    def off(x):
        return abs(x - 7.5)

    def head(x, y):
        """Pointing up, its tip at row 1."""
        return 1 <= y <= 7 and off(x) <= y - .5

    def bent(x, y):
        return 9 <= x <= 14 and abs(y - 5.5) <= 14.5 - x or 4 <= y <= 7 and 3 <= x <= 9 or 3 <= x <= 6 and 4 <= y <= 14
    return {
        'arrow': lambda x, y: head(x, y) or 6 <= x <= 9 and 8 <= y <= 14,
        'arrow_right': bent,
        'arrow_left': lambda x, y: bent(15 - x, y),
        'arrow_both_ways': lambda x, y: off(x) <= y - .5 and 1 <= y <= 5 or off(x) <= 14.5 - y and 10 <= y <= 14 or 6 <= x <= 9 and 5 <= y <= 10,
        'chevrons': lambda x, y: 1 <= x <= 14 and (y - int(off(x))) % 8 in (0, 1, 2) and y >= int(off(x)),
    }


def ring(n):
    """A landing circle {@code n} blocks wide: a ring with a tick through it on each side, a dashed ring in it, a cross-hair, and a bracket in each corner."""
    size = 16 * n
    c = (size - 1) / 2
    outer = size / 2 - (1 if n == 1 else 3)
    thick = {1: 2, 2: 3, 3: 3, 4: 4}.get(n, 5)
    half = {1: 1, 2: 1, 3: 2, 4: 2}.get(n, 3)
    small = outer * .52

    def on(x, y):
        dx, dy = abs(x - c), abs(y - c)
        r = math.hypot(dx, dy)
        near, far = min(dx, dy), max(dx, dy)
        if outer - thick < r <= outer:
            return True
        if near < half and (outer * .78 < far <= size / 2 if n > 1 else outer * .6 < far <= outer):
            return True
        if near < half and (0 if n == 1 else half + .6) <= far <= (1 if n == 1 else outer * .3 + half):
            return True
        if n < 3:
            return False
        if small - thick * .6 < r <= small and abs(math.degrees(math.atan2(dy, dx)) - 45) < 27:
            return True
        # The corners: a bracket, its arms a third of a block and more long.
        a, b = size / 2 - .5 - near, size / 2 - .5 - far
        return b < thick * .7 and a < 5 + 2.5 * n
    return on


def signs():
    yellow, black = RAMPS['yellow'], RAMPS['black']

    def ground(name, inside, mark):
        def one(x, y):
            if not inside(x, y):
                return CLEAR
            edge = any(not inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge or mark(x, y):
                return black[2] + (255,)
            return yellow[4 if chance(name, x, y) > .82 else 3] + (255,)
        return [[one(x, y) for x in range(16)] for y in range(16)]

    def square(x, y):
        return 0 <= x <= 15 and 0 <= y <= 15 and not (x in (0, 15) and y in (0, 15))

    def triangle(x, y):
        return 0 <= y <= 14 and abs(x - 7.5) <= .5 + (y + 1) // 2

    def of(*rows):
        return lambda x, y: 0 <= y < 16 and rows[y][x] == '#'

    def trefoil(x, y):
        dx, dy = x - 7.5, y - 7.5
        r, turn = math.hypot(dx, dy), math.degrees(math.atan2(dx, -dy)) % 120
        return r < 1.3 or 2.4 < r < 6.2 and 30 < turn < 90

    def gear(x, y):
        dx, dy = x - 7.5, y - 7.5
        r = math.hypot(dx, dy)
        tooth = min(abs(dx), abs(dy)) < 1.6 and r < 6.2 or abs(abs(dx) - abs(dy)) < 1.6 and r < 6.4
        return r > 1.9 and (r < 4.7 or tooth)
    bolt = of(*'''
................
................
.........##.....
........##......
.......###......
......###.......
.....###........
....########....
.......###......
......###.......
......##........
.....##.........
.....#..........
................
................
................'''.split())
    flame = of(*'''
................
................
.......#........
.......##.......
.......###......
....#.####......
....######.#....
...#######.##...
...##########...
...####.#####...
...###..#####...
....##...###....
.....##.###.....
................
................
................'''.split())
    return {
        'caution': ground('caution', triangle, lambda x, y: x in (7, 8) and (5 <= y <= 9 or y in (11, 12))),
        'high_voltage': ground('high_voltage', square, bolt),
        'radiation': ground('radiation', square, trefoil),
        'fire': ground('fire', square, flame),
        'moving_parts': ground('moving_parts', square, gear),
    }


def pictures():
    out = {name: paint(name, 16, on) for name, on in {**lines(), **arrows()}.items()}
    out.update(signs())
    out.update({'landing_circle_%d' % n: paint('landing_circle_%d' % n, 16 * n, ring(n)) for n in range(1, WIDEST + 1)})
    out.update({name: paint(name, 16, glyph(name)) for name in GLYPHS})
    return out


def icon():
    """The item: a dark stencil card with an arrow cut out of it over a stripe of yellow paint."""
    steel, yellow, iron = RAMPS['metallic'], RAMPS['yellow'], RAMPS['iron']
    arrow = arrows()['arrow']

    def one(x, y):
        if 1 <= x <= 14 and 0 <= y <= 11:
            if x in (1, 14) or y in (0, 11):
                return iron[1] + (255,)
            if arrow(2 * x - 7, 2 * (y - 1) - 3) or 7 <= x <= 8 and 5 <= y <= 9 or 1 <= y - 1 <= 4 and abs(x - 7.5) <= y - 1.5:
                return (246, 244, 236, 255)
            return steel[4 if y == 1 or x == 2 else 2 if y == 10 or x == 13 else 3] + (255,)
        if 12 <= y <= 15:
            return (yellow[4 if y == 12 else 3 if y < 15 else 1] if (x + y) % 6 < 4 else iron[2]) + (255,)
        return CLEAR
    return [[one(x, y) for x in range(16)] for y in range(16)]


def over(ground, px, tint=(255, 255, 255)):
    size = len(px)
    return [[tuple(px[y][x][k] * tint[k] // 255 for k in range(3)) + (255,) if px[y][x][3] else ground[y % 16][x % 16] for x in range(size)] for y in range(size)]


def main(args):
    pics = pictures()
    if args[:1] == ['--sheet']:
        ground = plate('hull_plating', True)
        tiles = [over(ground, px) for name, px in [*pics.items(), ('icon', icon())] if len(px) == 16]
        rows = []
        for i in range(0, len(tiles), 12):
            line = tiles[i:i + 12] + [ground] * (12 - len(tiles[i:i + 12]))
            rows += [sum((t[y] for t in line), []) for y in range(16)]
        for n in (2, 3, 5):
            px = over(ground, pics['landing_circle_%d' % n])
            rows += [row + sum(([*ground[y % 16]] for _ in range(12 - n)), []) for y, row in enumerate(px)]
        with open(args[1], 'wb') as f:
            f.write(png_write([[p for p in row for _ in range(5)] for row in rows for _ in range(5)]))
        return 0
    stale = []
    os.makedirs(OUT, exist_ok=True)
    for path, px in [*((os.path.join(OUT, name + '.png'), px) for name, px in pics.items()), (os.path.join(TEXTURES, 'item/marking.png'), icon())]:
        if args[:1] == ['--check']:
            if not os.path.exists(path) or png_read(open(path, 'rb').read()) != px:
                stale.append(os.path.basename(path))
        else:
            with open(path, 'wb') as f:
                f.write(png_write(px))
    if stale:
        print('not what tools/art/markings/make_markings.py makes: ' + ', '.join(stale) + '; run it')
        return 1
    print('%d marking textures %s' % (len(pics) + 1, 'checked' if args else 'written'))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
