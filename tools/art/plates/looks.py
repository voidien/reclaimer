"""The hull plates' painters. make_plates.py writes what they draw: each a 16 x 16 face for a block alone, a sheet of 4 x 4 blocks for
joined plates, and the same with no panel lines or bolts for a hangar door. The three called steel, freighter and brass are the paints after the looks the owner liked in the style test of 2026-12-22 (Working steel, Worn freighter, Brass
age), with metals of their own; alloy, plate and armour draw every other plate, in the metal they are given (make_plates.py, RAMPS).

A picture is made of light: every texel names a metal of its look and a place along that metal's six steps, and only the last step turns
it into a colour.
"""
STEPS = 4
METALS = {
    'steel': {'s': '#33383E #4B525A #646C75 #7F8890 #9CA4AB #C0C6CB', 'a': '#5A4206 #8A660A #C09212 #E8B81E #F8D452 #FFEDA0'},
    'freighter': {'s': '#2C2F28 #43473B #5B6050 #757A66 #919580 #B0B39F', 'd': '#14130F #201F1A #2E2C26 #3E3B33 #514D44 #6A655A',
                  'c': '#4A3A26 #665236 #846C49 #A2885F #BFA67C #D8C49F', 'x': '#33160C #552615 #7C3A1E #A4522B #C27143 #DD9A6E'},
    'brass': {'s': '#3A2412 #57391C #7A5228 #9E6E38 #C08F4E #E0B878', 'd': '#120D0A #1E1611 #2D221B #3F3128 #554438 #6F5C4D',
              'a': '#5A3C0E #865C16 #B78322 #DFA934 #F4CB62 #FFEBA8'},
    'tread': {'s': '#1C1F23 #2A2E33 #3C4147 #535960 #737A81 #9AA1A7', 'a': '#4A3209 #7A5711 #AF801A #DDA728 #EFC24A #FAE08C'},
    'padded': {'s': '#4A3828 #6A5238 #8C6F4D #AD8F69 #C9AE88 #E2CDAA', 'd': '#120D0A #1E1611 #2D221B #3F3128 #554438 #6F5C4D',
               'a': '#5A3C0E #865C16 #B78322 #DFA934 #F4CB62 #FFEBA8'},
    'container': {'s': '#3A1612 #59241C #7C3427 #9A4632 #B45E45 #CE8467', 'x': '#1F1512 #3A2620 #57392C #75503C #94694F #B58B6C',
                  'd': '#120D0A #1E1611 #2D221B #3F3128 #554438 #6F5C4D'},
    'heat_tile': {'s': '#07080A #101216 #1B1E24 #282C34 #3A404A #59616D', 'w': '#1E1C1B #33302E #4B4744 #68635E #878178 #A8A196'},
}
METALS = {look: {k: [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in v.split()] for k, v in metals.items()} for look, metals in METALS.items()}
# Panels on a sheet, in blocks: (across, down, wide, high). One that leaves the sheet comes back in on the other side.
ALONE = ((0, 0, 1, 1),)
WIDE = ((0, 0, 4, 2), (2, 2, 4, 2))
MIXED = ((0, 0, 2, 2), (2, 0, 1, 1), (3, 0, 1, 2), (2, 1, 1, 1), (0, 2, 1, 1), (1, 2, 3, 1), (0, 3, 3, 1), (3, 3, 1, 1))
BRICK = ((0, 0, 2, 1), (2, 0, 2, 1), (1, 1, 2, 1), (3, 1, 2, 1), (0, 2, 2, 1), (2, 2, 2, 1), (1, 3, 2, 1), (3, 3, 2, 1))


def chance(a, b, seed):
    """The same number from 0 to 1 for the same three."""
    h = (a * 374761393 + b * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = (h ^ (h >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFFFFFF) / 4294967296


def noise(u, v, cell, size, seed):
    """Smooth noise from 0 to 1 in cells of `cell` texels, which repeats every `size` texels."""
    n = max(1, round(size / cell))
    x, y = u * n / size, v * n / size
    i, j = int(x), int(y)
    f, g = (t * t * (3 - 2 * t) for t in (x - i, y - j))

    def at(a, b):
        return chance(a % n, b % n, seed)
    return (at(i, j) * (1 - f) + at(i + 1, j) * f) * (1 - g) + (at(i, j + 1) * (1 - f) + at(i + 1, j + 1) * f) * g


class Picture:
    def __init__(self, metals, size, light):
        self.metals, self.size = metals, size
        self.texels = [[['s', light] for _ in range(size)] for _ in range(size)]

    def at(self, u, v):
        return self.texels[v % self.size][u % self.size]

    def put(self, u, v, metal, light):
        self.at(u, v)[:] = [metal, light]

    def add(self, u, v, light):
        self.at(u, v)[1] += light

    def seam(self, u, v, w, h, metal, light):
        """A panel's top and left edge; the next panel's are its other two."""
        for x in range(w):
            self.put(u + x, v, metal, light)
        for y in range(h):
            self.put(u, v + y, metal, light)

    def bevel(self, u, v, w, h, inset, lit, dark):
        for x in range(inset, w - inset):
            self.add(u + x, v + inset, lit)
            self.add(u + x, v + h - 1 - inset, dark)
        for y in range(inset + 1, h - 1 - inset):
            self.add(u + inset, v + y, lit * .7)
            self.add(u + w - 1 - inset, v + y, dark * .7)

    def blotch(self, by, cell, seed, metal=None):
        for v in range(self.size):
            for u in range(self.size):
                if metal in (None, self.at(u, v)[0]):
                    self.add(u, v, (noise(u, v, cell, self.size, seed) - .5) * 2 * by)

    def grain(self, by, seed):
        for v in range(self.size):
            for u in range(self.size):
                n = chance(u, v, seed)
                self.add(u, v, by if n > .88 else -by if n < .12 else 0)

    def rows(self):
        def colour(metal, light):
            ramp = self.metals[metal]
            v = min(5, max(0, round(light * STEPS) / STEPS))
            k = min(4, int(v))
            return tuple(round(ramp[k][c] + (ramp[k + 1][c] - ramp[k][c]) * (v - k)) for c in range(3)) + (255,)
        return [[colour(*texel) for texel in row] for row in self.texels]


def laid(alone, sheet):
    """How the panels lie: one on a block alone, the sheet's own over a hull, and none at all (alone is None) on a hangar door, one plain surface."""
    return ALONE if alone else () if alone is None else sheet


def panels(of):
    return [(n, *(16 * i for i in panel)) for n, panel in enumerate(of)]


def steel(alone):
    """A shipyard's: broad plain steel, a crisp bevel, a bolt near each corner and one line of yellow marks."""
    p = Picture(METALS['steel'], 16 if alone else 64, 2.9)
    for _, u, v, w, h in panels(laid(alone, WIDE)):
        p.seam(u, v, w, h, 's', .6)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, 1.6, -1.1)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 1, .5, -.4)
        for y in range(5, h - 4) if w > 32 else ():
            p.add(u + 31, v + y, -.9)
            p.add(u + 32, v + y, .5)
        for x in (4, 27, 36, w - 5) if w > 32 else (4, w - 5):
            for y in (4, h - 5):
                p.put(u + x, v + y, 's', 4.6)
                p.put(u + x + 1, v + y, 's', 1.6)
                p.put(u + x, v + y + 1, 's', 1.4)
    if alone is False:
        for x in range(38, 48):
            for y in (24, 25, 26):
                p.put(x, y, 'a' if y == 25 else 's', (2.4 if x % 2 else 3) if y == 25 else 1.6)
    p.blotch(.35, 16, 4, 's')
    p.blotch(.2, 5, 7, 's')
    return p.rows()


def freighter(alone):
    """A hauler forty years in service: olive paint, odd patches, stains under the bolts, and rust where the paint has gone."""
    p = Picture(METALS['freighter'], 16 if alone else 64, 2.6)
    for n, u, v, w, h in panels(laid(alone, MIXED)):
        metal, light = {3: ('c', 2.2), 6: ('d', 3.6)}.get(n, ('s', 2.6 + (0, .4, -.4, 0, .3, -.2, 0, .3)[n]))
        for y in range(h):
            for x in range(w):
                p.put(u + x, v + y, metal, light)
        p.seam(u, v, w, h, 'd', .8)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, .9, -.9)
        for x in range(3, w - 1, 5):
            for y in (3, h - 3):
                p.add(u + x, v + y, 1.7)
                p.add(u + x, v + y + 1, -1.2)
                if y == 3 and chance(u + x, v + y, 3) < .45:
                    for k in range(2, 2 + round(chance(x, y + v, 4) * 7)):
                        p.add(u + x, v + y + k, -.6)
    p.blotch(.6, 8, 4)
    p.grain(.5, 6)
    for v in range(p.size):
        for u in range(p.size):
            edge = min(u % 16, 15 - u % 16, v % 16, 15 - v % 16) < 2
            # Alone, the same chips lie on every block, so there are few and none at the rim, where they would make a line along the hull.
            bare = noise(u, v, 4, 16, 9) * .72 + chance(u, v, 5) * .28 - (1 if edge else 0) if alone else noise(u, v, 7, 64, 21) * .72 + chance(u, v, 5) * .28 + (.05 if edge else 0)
            if bare > .8:
                p.put(u, v, 'x', 1.6 + chance(u, v, 2) * 1.4)
            elif bare > .755:
                p.put(u, v, 'c', 2.8)
    return p.rows()


def brass(alone):
    """Create's workshop turned all the way up: bronze plate in courses, with rows of bright rivets."""
    p = Picture(METALS['brass'], 16 if alone else 64, 2.3)
    for n, u, v, w, h in panels(laid(alone, BRICK)):
        for y in range(h):
            for x in range(w):
                p.add(u + x, v + y, (0, -.4, .3, -.2, .2, -.3, .1, 0)[n])
        p.seam(u, v, w, h, 'd', 1)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, 1.2, -.9)
        for x in range(4, w - 1, 6 if w > 16 else 7):
            for y in (3, h - 4):
                p.put(u + x, v + y, 'a', 4.4)
                p.put(u + x, v + y + 1, 'd', 1.8)
    p.blotch(.55, 9, 4, 's')
    p.grain(.25, 6)
    return p.rows()


def tread(alone):
    """A deck's floor: dark plate with raised bars, two one way and two the other, worn bright on top; seams every other block."""
    p = Picture(METALS['tread'], 16 if alone else 64, 2.1)
    p.blotch(.3, 12, 4, 's')
    for v in range(p.size):
        for u in range(p.size):
            # A cell of eight holds one slanting bar, five long and two wide; the next cell's slants the other way.
            x, y, other = u % 8, v % 8, (u // 8 + v // 8) % 2
            along, across = (x + y - 7, x - y) if other else (x - y, x + y - 7)
            if abs(along) <= 4 and across in (0, 1):
                p.put(u, v, 's', 4.5 if across == 0 else 3.6)
            elif abs(along - 1) <= 4 and across == 2:
                p.put(u, v, 's', .7)
    for _, u, v, w, h in panels(laid(alone, SQUARE)):
        p.seam(u, v, w, h, 's', .5)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, .9, -.6)
    return p.rows()


def padded(alone):
    """A cabin's wall: tan cushions, eight texels each, a brass button where four meet, a dark frame round a panel."""
    p = Picture(METALS['padded'], 16 if alone else 64, 3)
    for v in range(p.size):
        for u in range(p.size):
            x, y = u % 8, v % 8
            edge = min(x, y, 7 - x, 7 - y)
            p.add(u, v, (-1.3 if edge == 0 else 0 if edge == 1 else .5) + (.7 if y in (1, 2) else -.4 if y == 6 else 0) * (edge > 0))
    p.blotch(.25, 10, 4)
    for _, u, v, w, h in panels(laid(alone, SQUARE)):
        p.seam(u, v, w, h, 'd', 1.6)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, .5, -.4)
        for y in range(v + 8, v + h, 8):
            for x in range(u + 8, u + w, 8):
                for i, j, metal, light in ((-1, -1, 'a', 4.6), (0, -1, 'a', 3), (-1, 0, 'a', 2.6), (0, 0, 'd', 1.6)):
                    p.put(x + i, y + j, metal, light)
    return p.rows()


def container(alone):
    """A freight container's wall: red ribs pressed upright into the sheet, four texels each, worn to primer near the seams."""
    p = Picture(METALS['container'], 16 if alone else 64, 3)
    rib = (.9, .2, -.9, -.2)  # lit, going in, the hollow, coming out
    for v in range(p.size):
        for u in range(p.size):
            p.add(u, v, rib[u % 4])
    p.blotch(.35, 14, 3, 's')
    for _, u, v, w, h in panels(laid(alone, SQUARE)):
        for x in range(u, u + w):
            for y, light in ((v + 1, 3.9), (v + h - 1, 2.2)):  # the rails top and bottom, flat across the ribs
                p.put(x, y, 's', light)
            if chance(x, v, 5) < .22:  # paint gone where the rail was knocked
                p.put(x, v + h - 1, 'x', 2.6)
                if chance(x, v, 6) < .5:
                    p.put(x, v + h - 2, 'x', 2.1)
        p.seam(u, v, w, h, 'd', 1.4)
    return p.rows()


def heat_tile(alone):
    """A heat shield: black glassy tiles eight texels across, laid as bricks with thin gaps, some newer than others and a few baked pale."""
    p = Picture(METALS['heat_tile'], 16 if alone else 64, 2)
    for v in range(p.size):
        for u in range(p.size):
            row = v // 8
            x, y = (u + 4 * (row % 2)) % p.size, v % 8
            tile = x // 8
            x %= 8
            # Alone, the same four tiles lie on every block, so they are nearly of one tone and none is baked.
            tone = chance(tile, row, 31)
            metal, light = 's', 2.2 + (tone - .5) * (.5 if alone else 1.3)
            if not alone and tone > .93:
                metal, light = 'w', 1.5
            if x == 0 or y == 0:
                metal, light = 's', .15
            elif y == 1:
                light += 1.1 if x < 7 else .5
            elif x == 1:
                light += .6
            elif y == 7 or x == 7:
                light -= .6
            p.put(u, v, metal, light)
    p.blotch(.35, 11, 5)
    p.grain(.18, 6)
    return p.rows()


LONG = ((0, 0, 3, 1), (3, 0, 1, 1), (0, 1, 1, 1), (1, 1, 3, 1), (0, 2, 2, 1), (2, 2, 2, 1), (0, 3, 1, 1), (1, 3, 3, 1))
SQUARE = ((0, 0, 2, 2), (2, 0, 2, 2), (1, 2, 2, 2), (3, 2, 2, 2))


def bolt(p, u, v, lit, dark):
    """A round head, lit from the top left, with its shadow on the plate."""
    p.put(u, v, 's', lit)
    p.add(u + 1, v, dark * .5)
    p.add(u, v + 1, dark * .5)
    p.add(u + 1, v + 1, dark)


def alloy(ramp, alone):
    """Light Alloy: thin skin, smooth and pale, in long sheets with a fine sheen and flush rivets along the ends."""
    p = Picture({'s': ramp}, 16 if alone else 64, 3.5)
    for n, u, v, w, h in panels(laid(alone, LONG)):
        for y in range(h):
            for x in range(w):
                p.add(u + x, v + y, (0, .3, .22, -.12, -.2, .15, .28, -.05)[n] + .3 - .045 * y)
        p.seam(u, v, w, h, 's', 1.3)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, .8, -.55)
        for y in (4, h - 5):
            for x in (3, w - 3):
                p.add(u + x, v + y, -.75)
                p.add(u + x, v + y + 1, .3)
    p.blotch(.14, 16, 3, 's')
    return p.rows()


def plate(ramp, alone, lift=0):
    """The Hull Plate and its paints: brick courses with a crisp bevel, a bolt in each corner, and soft wear that gathers at the lower edge."""
    p = Picture({'s': ramp}, 16 if alone else 64, 2.75 + lift)
    for n, u, v, w, h in panels(laid(alone, BRICK)):
        for y in range(h):
            for x in range(w):
                p.add(u + x, v + y, (0, -.22, .2, -.1, .14, -.18, .08, -.05)[n] - (.3 if y > h - 5 else 0) * noise(u + x, v + y, 4, p.size, 11) * 2)
        p.seam(u, v, w, h, 's', .35)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, 1.35, -1)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 1, .3, -.3)
        for x in (4, w - 4):
            for y in (4, h - 4):
                bolt(p, u + x, v + y, 4.4, -1.1)
    p.blotch(.3, 13, 4, 's')
    p.blotch(.18, 4, 7, 's')
    return p.rows()


def armour(ramp, alone):
    """The Armored Plate: thick dark iron with a wide chamfer, a second step inside it and big studs."""
    p = Picture({'s': ramp}, 16 if alone else 64, 2.3)
    for _, u, v, w, h in panels(laid(alone, SQUARE)):
        p.seam(u, v, w, h, 's', .2)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 0, 2.2, -1.4)
        p.bevel(u + 1, v + 1, w - 1, h - 1, 1, 1.3, -.9)
        if w > 16:
            p.bevel(u + 1, v + 1, w - 1, h - 1, 5, -1, .9)
        for x in (4, w - 5) if w < 17 else (8, w - 9):
            for y in (4, h - 5) if w < 17 else (8, h - 9):
                for i, j, light in ((0, 0, 5), (1, 0, 3.8), (0, 1, 3.8), (1, 1, 2)):
                    p.put(u + x + i, v + y + j, 's', light)
                p.add(u + x + 2, v + y + 1, -1)
                p.add(u + x + 1, v + y + 2, -1)
                p.add(u + x + 2, v + y + 2, -1)
    p.blotch(.35, 11, 5, 's')
    p.grain(.16, 6)
    return p.rows()


PAINTS = {'steel_hull_plating': steel, 'freighter_hull_plating': freighter, 'brass_hull_plating': brass, 'tread_plating': tread, 'padded_plating': padded, 'container_plating': container,
          'heat_tile_plating': heat_tile}
