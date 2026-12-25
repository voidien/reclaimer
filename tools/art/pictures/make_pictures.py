#!/usr/bin/env python3
"""Makes the pictures that hang in a cabin, drawn from nothing: the posters and the Wall Screen's calm pictures.

    python3 tools/art/pictures/make_pictures.py            # writes the textures
    python3 tools/art/pictures/make_pictures.py --check    # says whether the files are what this makes (exit 1 if not)
    python3 tools/art/pictures/make_pictures.py --sheet OUT.png   # one picture of them all, five times their size, to look at

A poster is 24 by 32 in the middle of a 32 by 32 texture (two texels to a sixteenth of a block). A screen picture is 96 by 64, and is cut to
the shape of the joined screen from its middle out, so what matters stays in the middle.
"""
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, '..'))
from pngutil import png_read, png_write  # noqa: E402

TEXTURES = os.path.join(HERE, '..', '..', '..', 'src/main/resources/assets/void_reclaimer/textures')
CLEAR = (0, 0, 0, 0)
INK, PAPER, CREAM = '#16181E', '#D2D1CB', '#F6F4EC'
CYAN, NAVY, BRASS, ORANGE, RED, GREEN = '#5AD8F0', '#101826', '#E0B054', '#E8843A', '#B82E2C', '#3F8A44'
# Capitals, three by five: a digit a row, its bits the three texels. M and W are five wide.
GLYPH = {
    'A': '75755', 'C': '74447', 'D': '65556', 'E': '74647', 'G': '74557', 'H': '55755', 'I': '72227', 'K': '55655', 'L': '44447', 'N': '75555', 'O': '75557',
    'P': '75744', 'Q': '75571', 'R': '75655', 'S': '74717', 'T': '72222', 'U': '55557', 'Y': '55722',
}
WIDE = {'M': (17, 27, 21, 17, 17), 'W': (17, 17, 21, 27, 17)}


def rgb(c):
    return c if isinstance(c, tuple) else tuple(int(c[i:i + 2], 16) for i in (1, 3, 5))


def mix(a, b, k):
    k = max(0.0, min(1.0, k))
    return tuple(int(p + (q - p) * k + .5) for p, q in zip(rgb(a), rgb(b)))


def noise(x, y, seed=0):
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65536


class Picture:
    def __init__(self, w, h, ground):
        self.w, self.h, self.px = w, h, [[rgb(ground)] * w for _ in range(h)]

    def dot(self, x, y, c, k=1.0):
        x, y = int(math.floor(x)), int(math.floor(y))
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = mix(self.px[y][x], c, k)

    def rect(self, x, y, w, h, c):
        for v in range(y, y + h):
            for u in range(x, x + w):
                self.dot(u, v, c)

    def rows(self, x, y, rows, ink):
        for v, row in enumerate(rows):
            for u, ch in enumerate(row):
                if ch in ink:
                    self.dot(x + u, y + v, ink[ch])

    def disc(self, x, y, r, c):
        for v in range(int(y - r) - 1, int(y + r) + 2):
            for u in range(int(x - r) - 1, int(x + r) + 2):
                if (u + .5 - x) ** 2 + (v + .5 - y) ** 2 <= r * r:
                    self.dot(u, v, c(u, v) if callable(c) else c)

    def line(self, x0, y0, x1, y1, c, k=1.0):
        n = int(max(abs(x1 - x0), abs(y1 - y0))) or 1
        for i in range(n + 1):
            self.dot(x0 + (x1 - x0) * i / n + .5, y0 + (y1 - y0) * i / n + .5, c, k)

    def words(self, y, text, c):
        """A line of capitals in the middle."""
        x = (self.w + 1 - sum(6 if ch in WIDE else 4 for ch in text)) // 2 + (1 if len(text) == 2 else 0)
        for ch in text:
            n = 5 if ch in WIDE else 3
            for v, bits in enumerate(WIDE.get(ch) or map(int, GLYPH[ch])):
                for u in range(n):
                    if bits >> (n - 1 - u) & 1:
                        self.dot(x + u, y + v, c)
            x += n + 1

    def ball(self, x, y, r, dark, mid, light):
        """A lit ball, the light from the upper left, in bands."""
        def shade(u, v):
            nx, ny = (u + .5 - x) / r, (v + .5 - y) / r
            lit = -.6 * nx - .62 * ny + .5 * math.sqrt(max(0, 1 - nx * nx - ny * ny)) + (.12 if (u + v) % 2 else 0)
            return light if lit > .72 else mid if lit > .28 else mix(dark, mid, .35) if lit > -.05 else dark
        self.disc(x, y, r, shade)


POSTERS = {}
SCREENS = {}


def poster(name, ground):
    def add(draw):
        def make():
            p = Picture(24, 32, ground)
            draw(p)
            # Worn paper: a light rim above and to the left, a dark one below and to the right, a few pale specks.
            for x in range(24):
                p.dot(x, 0, CREAM, .45)
                p.dot(x, 31, INK, .35)
            for y in range(32):
                p.dot(0, y, CREAM, .3)
                p.dot(23, y, INK, .3)
                for x in range(24):
                    if noise(x, y, len(name)) > .93:
                        p.dot(x, y, CREAM, .12)
            side = [CLEAR] * 4
            return [side + [(*c, 255) for c in row] + side for row in p.px]
        POSTERS[name] = make
        return draw
    return add


def screen(name, ground=NAVY):
    def add(draw):
        def make():
            p = Picture(96, 64, ground)
            draw(p)
            return [[(*c, 255) for c in row] for row in p.px]
        SCREENS[name] = make
        return draw
    return add


def stars(p, seed, least, ground=0.25):
    for y in range(p.h):
        for x in range(p.w):
            if noise(x, y, seed) > least:
                p.dot(x, y, CREAM, ground + (1 - ground) * noise(y, x, seed + 1))


@poster('gap', '#D9A020')
def gap(p):
    p.rect(2, 2, 20, 11, INK)
    p.rect(3, 9, 7, 3, PAPER)
    p.rect(14, 9, 7, 3, PAPER)
    p.rows(9, 3, ['..oo', '..oo', '.ooo', 'o.oo', '.o.o', 'o...'], {'o': CREAM})
    p.words(14, 'MIND', INK)
    p.words(20, 'THE', INK)
    p.words(26, 'GAP', INK)


@poster('planet', NAVY)
def planet(p):
    stars(p, 5, .965, .4)

    def ring(front):
        for r in (9.2, 10.2, 11.4):
            for i in range(160):
                a = i * math.pi / 80
                if (math.sin(a) > 0) == front:
                    x, y = r * math.cos(a), r * .28 * math.sin(a)
                    p.dot(12 + x - y * .3, 14 + y + x * .35, BRASS if r != 10.2 else '#96682A')
    ring(False)
    p.ball(12, 14, 6.5, '#5A2A1C', '#C8643A', '#F0A97A')
    ring(True)
    p.rect(4, 27, 16, 1, BRASS)
    p.rect(7, 29, 10, 1, '#96682A')


@poster('hold', '#28626E')
def hold(p):
    p.rect(2, 5, 20, 2, BRASS)
    p.rect(2, 7, 20, 1, '#6E4B1C')
    p.rect(4, 3, 2, 2, BRASS)
    p.rect(18, 3, 2, 2, BRASS)
    p.rows(8, 4, ['.ooooo..', 'oooooooo', 'oxoxoxoo', 'oooooooo', '.ooooooo', '..ooooo.', '..ooooo.', '..rrrrr.', '..ooooo.', '..ooooo.', '..ooooo.', '..ooooo.', '..ooooo.', '..ooooo.'],
           {'o': CREAM, 'x': '#8A949D', 'r': ORANGE})
    p.rect(2, 18, 20, 12, INK)
    p.words(19, 'HOLD', CREAM)
    p.words(25, 'ON', ORANGE)


@poster('greens', '#E4E2DB')
def greens(p):
    p.disc(12, 10, 8, '#B0D872')
    p.rows(6, 3, ['....gg.....', '..gGgggg...', '.gGggGgggg.', '.ggGgggGgg.', 'gggggGggggg', 'gGggwggGggg', '.gggwwgggg.', '..ggGwgGg..', '...gwwgg...', '.....w.....', '....www....', '.....w.....'],
           {'g': GREEN, 'G': '#8CC873', 'w': CREAM})
    p.words(20, 'GROW', '#1F4D27')
    p.words(26, 'GREEN', '#1F4D27')


@poster('seals', '#B0B1AF')
def seals(p):
    p.disc(12, 9, 8, INK)
    p.disc(12, 9, 7, '#5F6A74')
    p.disc(12, 9, 5, INK)
    p.disc(12, 9, 4.4, CYAN)
    p.line(10, 7, 12, 5, CREAM)
    p.line(9, 10, 9, 9, CREAM)
    for i in range(8):
        a = i * math.pi / 4 + .39
        p.dot(12 + 6.1 * math.cos(a), 9 + 6.1 * math.sin(a), BRASS)
    p.rect(1, 18, 22, 13, RED)
    p.words(19, 'CHECK', CREAM)
    p.words(25, 'SEALS', CREAM)


@poster('comet', '#1A2340')
def comet(p):
    for y in range(32):
        p.rect(0, y, 24, 1, mix('#101426', '#38406E', y / 31))
    stars(p, 9, .97, .5)
    for i in range(60):
        k = i / 59
        w = 1 + 5 * k
        for j in range(-6, 7):
            if abs(j) <= w:
                p.dot(7 + 15 * k + j * .55, 20 - 17 * k + j * .55, mix(CYAN, '#6C8CFF', k), (1 - k) * (1 - abs(j) / (w + 1)) * .55)
    p.ball(7, 20, 3.2, '#5AA8C8', '#C4F4FD', '#FFFFFF')
    p.rows(0, 26, ['.........a..............', '...a....aaa......a......', '..aaa..aaaaa....aaa...a.', '.aaaaaaaaaaaa.aaaaaa.aaa', 'aaaaaaaaaaaaaaaaaaaaaaaa', 'aaaaaaaaaaaaaaaaaaaaaaaa'],
           {'a': '#0C0E18'})


@poster('quiet', '#38233F')
def quiet(p):
    p.ball(12, 10, 7.2, '#6E4C7B', '#E4D8B0', '#FFF6D8')
    p.disc(15.4, 8, 6.2, '#38233F')
    for x, y in ((17, 6), (20, 11), (16, 13), (4, 4), (20, 3)):
        p.dot(x, y, CREAM)
    p.words(20, 'QUIET', '#E4D8B0')
    p.rect(3, 27, 18, 1, '#8C6A98')
    p.rect(6, 29, 12, 1, '#53365F')


@poster('up', '#D2D1CB')
def up(p):
    p.rect(2, 2, 20, 11, RED)
    p.rows(7, 3, ['....ww....', '...wwww...', '..wwwwww..', '.wwwwwwww.', '...wwww...', '...wwww...', '...wwww...', '...wwww...', '...wwww...'], {'w': CREAM})
    p.words(14, 'THIS', INK)
    p.words(20, 'WAY', INK)
    p.words(26, 'UP', RED)


@screen('orbits')
def orbits(p):
    stars(p, 21, .99)
    for r, moon, c, size in ((16, .7, '#8BE8F7', 1.4), (25, 2.6, BRASS, 2.0), (36, 5.4, '#D98250', 1.6), (46, 3.9, '#B396BC', 2.2)):
        for i in range(720):
            a = i * math.pi / 360
            p.dot(48 + r * math.cos(a), 32 + r * .62 * math.sin(a), '#2FC0E0', .16)
        for i in range(60):
            a = moon - i * .02
            p.dot(48 + r * math.cos(a), 32 + r * .62 * math.sin(a), c, .7 * (1 - i / 60))
        p.disc(48.5 + r * math.cos(moon), 32.5 + r * .62 * math.sin(moon), size, c)
    p.ball(48, 32, 8.5, '#0F2A32', '#3A8290', '#93CBD1')


@screen('waves')
def waves(p):
    for y in range(64):
        p.rect(0, y, 96, 1, mix('#0C1422', '#152A40', y / 40))
    p.disc(62, 17, 6, '#E4D8B0')
    for i, c in enumerate(['#13283A', '#173A4C', '#1C4E5E', '#28626E', '#3A8290', '#5CA5B0']):
        for x in range(96):
            top = int(22 + i * 6.5 + (3.4 - i * .3) * math.sin(x / (9 + i * 2.2) + i * 1.9) + 1.3 * math.sin(x / 4.1 + i))
            for y in range(top, 64):
                p.dot(x, y, mix(c, '#93CBD1', .5) if y == top else c)


@screen('stars', '#0A0D18')
def nebula(p):
    for y in range(64):
        for x in range(96):
            band = math.exp(-((y - 32 - (x - 48) * .34 + 5 * math.sin(x / 11)) / 11) ** 2)
            grain = .55 + .45 * math.sin(x / 7 + 2 * math.sin(y / 9)) * math.cos(y / 8 - x / 17)
            p.dot(x, y, '#6E4C7B' if (x + 2 * y) % 5 else '#3A8290', int(band * grain * 6 + ((x + y) % 2) * .5) / 6 * .8)
    stars(p, 33, .972)
    for x, y in ((30, 20), (62, 41), (50, 27)):
        p.dot(x, y, '#FFFFFF')
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            p.dot(x + dx, y + dy, '#C4F4FD', .6)


@screen('dawn', '#070A14')
def dawn(p):
    stars(p, 45, .985)
    for y in range(64):
        for x in range(96):
            d = math.hypot(x + .5 - 48, y + .5 - 122) - 88
            near = math.exp(-((x - 60) / 26) ** 2)
            if d < 0:
                k = max(0, 1 + d / 10) * (.35 + .65 * near)
                p.dot(x, y, mix('#0B1C2A', '#3A8290', int(k * 6) / 6))
            elif d < 12:
                k = (1 - d / 12) ** 2 * (.3 + .7 * near)
                p.dot(x, y, mix(CYAN, '#FFE6B0', near * (1 - d / 9)), int(k * 7) / 7)
    p.disc(60, 35, 3, '#FFF6D8')


@screen('chart', '#0B1A24')
def chart(p):
    for x in range(0, 96, 8):
        p.line(x, 0, x, 63, '#28626E', .35)
    for y in range(0, 64, 8):
        p.line(0, y, 95, y, '#28626E', .35)
    for x0, y0, r0 in ((40, 30, 5), (64, 38, 3)):
        for n in range(5):
            r = r0 + n * 4.2
            for i in range(300):
                a = i * math.pi / 150
                w = r * (1 + .16 * math.sin(3 * a + x0) + .08 * math.sin(5 * a))
                p.dot(x0 + 1.25 * w * math.cos(a), y0 + .85 * w * math.sin(a), '#5CA5B0', .75 - n * .13)
    way = [(8, 54), (24, 44), (40, 30), (56, 26), (64, 38), (84, 14)]
    for a, b in zip(way, way[1:]):
        for i in range(0, 20, 2):
            p.dot(a[0] + (b[0] - a[0]) * i / 20, a[1] + (b[1] - a[1]) * i / 20, BRASS)
    for x, y in way:
        p.rect(x - 1, y - 1, 3, 3, BRASS)
        p.dot(x, y, '#0B1A24')


def screen_icon():
    """The Wall Screen in a slot: a thin steel frame with brass corners and the orbits in small. Its own model there is black on black."""
    out = [[CLEAR] * 16 for _ in range(16)]
    for y in range(2, 14):
        for x in range(16):
            edge = x in (0, 15) or y in (2, 13)
            corner = x in (0, 15) and y in (2, 13)
            out[y][x] = (*rgb(BRASS if corner else '#9BA1A8' if edge and (x == 0 or y == 2) else '#6B717A' if edge else NAVY), 255)
    rows = ('...cccccc...', '.cc......co.', 'c....bb....c', 'c...blwb...c', 'c...bbbb...c', 'c....bb....c', '.mc......cc.', '...cccccc...')
    ink = {'c': '#2FA3C4', 'b': '#3A8290', 'l': '#93CBD1', 'w': '#D9F3F5', 'o': '#D98250', 'm': '#B396BC'}
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch in ink:
                out[4 + y][2 + x] = (*rgb(ink[ch]), 255)
    return out


def main(args):
    files = {'block/poster_' + n: make() for n, make in POSTERS.items()}
    files['block/poster_back'] = [[(*mix('#C9C6BC', '#A9A59A', noise(x, y, 3) * .5), 255) for x in range(16)] for y in range(16)]
    files['item/wall_screen'] = screen_icon()
    files.update({'screen/' + n: make() for n, make in SCREENS.items()})
    if args[:1] == ['--sheet']:
        dark, rows = (40, 42, 50, 255), []
        for group, across in (('block/', 8), ('item/', 8), ('screen/', 3)):
            pics = [p for n, p in files.items() if n.startswith(group) and n != 'block/poster_back']
            for at in range(0, len(pics), across):
                line = pics[at:at + across]
                rows += [[c if c[3] else dark for p in line for c in p[y] + [dark] * 6] for y in range(len(line[0]))] + [[dark]] * 6
        wide = max(map(len, rows))
        with open(args[1], 'wb') as f:
            f.write(png_write([[c for c in row + [dark] * (wide - len(row)) for _ in range(5)] for row in rows for _ in range(5)]))
        return 0
    stale = []
    for name, px in files.items():
        path = os.path.join(TEXTURES, name + '.png')
        if args[:1] == ['--check']:
            if not os.path.exists(path) or png_read(open(path, 'rb').read()) != px:
                stale.append(name)
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'wb') as f:
                f.write(png_write(px))
    if stale:
        print('not what tools/art/pictures/make_pictures.py makes: ' + ', '.join(stale) + '; run it')
        return 1
    print('%d pictures %s' % (len(files), 'checked' if args else 'written'))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
