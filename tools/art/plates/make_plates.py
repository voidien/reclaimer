#!/usr/bin/env python3
"""Makes the hull plate textures, drawn from nothing: looks.py has the plates' painters, this file their metals and every smaller piece.

    python3 tools/art/plates/make_plates.py            # writes the textures
    python3 tools/art/plates/make_plates.py --check    # says whether the files are what this makes (exit 1 if not)
    python3 tools/art/plates/make_plates.py --sheet OUT.png   # one picture of them all, five times their size, to look at
    python3 tools/art/plates/make_plates.py --sheets OUT.png  # the same of the joined sheets (NAME_sheet.png and a door's, NAME_door.png), each twice across

Another look of a plate is another ramp here and one run of this script.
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


# The texture: (its painter in looks.py, its ramp, and how much lighter than the painter's own).
PLATES = {
    'light_alloy_plating': (looks.alloy, 'metallic'),
    'hull_plating': (looks.plate, 'andesite'),
    'armored_plating': (looks.armour, 'iron'),
    'plum_hull_plating': (looks.plate, 'plum'),
    'cyan_hull_plating': (looks.plate, 'teal'),
    'pale_hull_plating': (looks.plate, 'white'),
    'dark_hull_plating': (looks.plate, 'black', .4),
    'hazard_plating': (looks.plate, 'yellow'),
}
RAMPS['cyan'] = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in '#1A86A6 #2FC0E0 #5AD8F0 #8BE8F7 #C4F4FD #E6FBFF'.split()]
# Cover Frames, drawn here: a raised rim, a dark well and a brace across it, each in its grade's metal.
FRAMES = {'light_cover_frame': 'metallic', 'cover_frame': 'andesite', 'armored_cover_frame': 'iron'}

# The Plate Carver's icon, drawn here: a letter a texel, each a step of a metal ('.' is nothing).
ITEMS = os.path.join(ROOT, 'src/main/resources/assets/void_reclaimer/textures/item')
INK = {'k': ('iron', 0), 'a': ('metallic', 1), 'b': ('metallic', 3), 'c': ('metallic', 5), 'C': ('cyan', 2), 'x': ('brass', 2), 'y': ('brass', 3), 'z': ('brass', 5),
       'g': ('iron', 3), 'h': ('iron', 5), 'w': ('cyan', 5), 'e': ('cyan', 4)}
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

# The Dome Builder's icon: a ribbed half ball of glass on a brass ring, on a grip.
DOME = '''
................
.....kkkkkk.....
...kkwekkeekk...
..kwweekkeeCek..
..kwekeekeekCk..
.kweekeekeekeCk.
.keekeeekeeekCk.
kkkkkkkkkkkkkkkk
kzyyyyyyyyyyyyxk
.kkkkkkgkkkkkkk.
.....kghggk.....
.....kghggk.....
.....kghggk.....
.....kyyyxk.....
.....kkkkkk.....
................
'''.split()

# The Stencil's: a brass card with an arrow cut right through it, on a dark grip.
STENCIL = '''
....kkkkkkkkkkkk
....kzzzzzzzzzyk
....kzyyy..yyyxk
....kzyy....yyxk
....kzy......yxk
....kzyyy..yyyxk
....kzyyy..yyyxk
....kzyyy..yyyxk
....kzyyyyyyyyxk
....kyxxxxxxxxxk
...kkkkkkkkkkkkk
..khgk..........
.khgk...........
khgk............
kgk.............
.k..............
'''.split()

# Trims, drawn here: strips two texels wide along the four edges and through the middle, each where the block's six models have it (TrimLine).
TRIMS = {'brass_trim_strip': 'brass', 'copper_trim_strip': 'copper'}

def copper_band(px, y):
    """Armored plate's mark: a copper strip three texels high, light on top."""
    for k, step in ((0, 4), (1, 3), (2, 1)):
        px[(y + k) % len(px)] = [RAMPS['copper'][step] + (255,)] * len(px[0])


def stripes(px, plain):
    """Hazard paint: slanting stripes of the yellow plate and the dark one, the rim and the bolts showing through both."""
    return [[px[y][x] if (x + y) % 16 < 8 else plain[y][x] for x in range(len(px[0]))] for y in range(len(px))]


def plate(name, alone):
    """One plate's picture: the face of a block alone, or the sheet of 4 x 4 blocks that repeats over a hull (client/render/JoinedPlateModel)."""
    painter, ramp, *lift = PLATES[name]
    px = painter(RAMPS[ramp], alone, *lift)
    if name == 'armored_plating' and alone is not None:
        for y in (7,) if alone else (15, 47):
            copper_band(px, y)
    if name == 'hazard_plating':
        px = stripes(px, painter(RAMPS['black'], alone, .4))
    return px


def sheets():
    out = {name + '_sheet': plate(name, False) for name in PLATES}
    out.update({name + '_sheet': paint(False) for name, paint in looks.PAINTS.items()})
    out.update(doors())
    return out


def doors():
    """What a Hangar Door wears in each paint (client/render/HangarDoorModel): the same metal with no panel lines, bolts or marks."""
    out = {name + '_door': plate(name, None) for name in PLATES}
    out.update({name + '_door': paint(None) for name, paint in looks.PAINTS.items()})
    return out


def wired(px):
    """The Wired Hull Plate's side: a glowing cable in a channel across the middle, a copper clip on it every eight texels."""
    iron, steel, cyan, copper = (RAMPS[r] for r in ('iron', 'andesite', 'cyan', 'copper'))
    px = [list(row) for row in px]
    for x in range(16):
        clip = x % 8 in (3, 4)
        for y, c in ((5, iron[1]), (6, iron[3]), (7, copper[4 if x % 8 == 3 else 3] if clip else cyan[2]), (8, copper[2 if x % 8 == 3 else 1] if clip else cyan[0]),
                     (9, iron[2]), (10, steel[4])):
            px[y][x] = c + (255,)
    return px


def wired_end(px):
    """Its top and foot: a round socket, a dark collar lit at its lower right, a copper ring and the cable's end in it."""
    iron, steel, cyan, copper = (RAMPS[r] for r in ('iron', 'andesite', 'cyan', 'copper'))
    px = [list(row) for row in px]
    for y in range(3, 13):
        for x in range(3, 13):
            far, low = (x - 7.5) ** 2 + (y - 7.5) ** 2, x + y > 15
            if far < 21:
                px[y][x] = (cyan[2 if x + y < 15 else 1] if far < 1 else copper[3 if low else 4] if far < 5 else iron[0] if far < 9 else iron[3 if low else 1] if far < 15
                            else steel[4 if low else 1]) + (255,)
    return px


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


def engine_bell():
    """The Engine Bell: its wall of cooling tubes, two texels each, the same tubes burnt dark inside, the trim (copper for the lip in the top
    half, brass for the hoops in the bottom one, light at the top of each) and the plate it is mounted on."""
    steel, iron, copper, brass = (RAMPS[r] for r in ('andesite', 'iron', 'copper', 'brass'))

    def wall(x, y):
        burnt = 1 if looks.chance(x // 2, y // 3, 5) < .16 else 0
        return steel[(4, 3, 3, 1)[x % 4] - burnt] if y % 8 else steel[(3, 2, 2, 1)[x % 4]]

    def inside(x, y):
        if looks.chance(x // 2, y // 4, 8) < .1:
            return copper[(1, 0)[x % 2]]
        return iron[(4, 3, 3, 1)[x % 4]] if y % 8 else iron[(3, 2, 2, 1)[x % 4]]

    def trim(x, y):
        metal = copper if y < 8 else brass
        return metal[(4, 3, 3, 3, 2, 2, 2, 1)[y % 8] + (1 if y % 8 < 2 and (x * 7 + y) % 9 == 0 else 0)]

    def mount(x, y):
        if (x % 8, y % 8) in ((2, 2), (5, 5)):
            return steel[4]
        if (x % 8, y % 8) in ((3, 3), (6, 6)):
            return iron[0]
        return iron[2] if x % 16 == 15 or y % 16 == 15 else iron[5 if x % 16 == 0 or y % 16 == 0 else 4 if looks.chance(x, y, 3) < .8 else 3]
    return {name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)]
            for name, one in (('engine_bell', wall), ('engine_bell_inside', inside), ('engine_bell_trim', trim), ('engine_bell_mount', mount))}


def fuel_tank():
    """The Strapped Fuel Tank: a side of its barrel (the middle six texels across are what shows) with a weld at each end, its domes from the lid
    out, and the strap: its edge in the first row, its face in the three under it."""
    white, steel, brass = (RAMPS[r] for r in ('white', 'andesite', 'brass'))

    def side(x, y):
        if y in (0, 15):
            return steel[3]
        step = 4 if x < 6 else 2 if x > 9 else 3
        if y in (1, 14):
            step += 1
        elif looks.chance(x, y // 2, 21) < .12:
            step -= 1
        return white[max(1, min(5, step))]

    def end(x, y):
        if y == 0:
            return steel[4]
        if y < 3:
            return steel[3 if y == 1 else 2]
        return white[4 if y < 6 else 3 if x < 9 else 2]

    def strap(x, y):
        if y % 4 == 0:
            return brass[2]
        if y % 4 == 2 and x in (7, 8):
            return brass[5] if x == 7 else brass[0]
        return brass[(0, 4, 3, 2)[y % 4]]
    return {name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)]
            for name, one in (('strapped_fuel_tank', side), ('strapped_fuel_tank_end', end), ('strapped_fuel_tank_strap', strap))}
def tubes():
    """A station tube's pieces, the tube running left to right: pale plates with a seam and heads, the ribs, a cut end, and the lining inside."""
    white, metal, steel, iron = (RAMPS[r] for r in ('white', 'metallic', 'andesite', 'iron'))

    def plate_(x, y):
        if x in (3, 12) and y % 8 == 3:
            return white[1]
        if x in (4, 13) and y % 8 == 4:
            return white[5]
        if x in (7, 8):
            return white[2 if x == 7 else 4]
        return white[2 if x in (1, 14) else 4 if (x * 5 + y * 11) % 17 == 0 else 3]

    def rib(x, y):
        return metal[(3, 2)[x % 2] if x < 2 else (2, 1)[x % 2] if x > 13 else 3 if (x + y) % 8 else 2]

    def end(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            return steel[2]
        return iron[5] if x % 5 == 0 and y % 5 == 0 else steel[1 if (x + y) % 4 else 0]

    def lining(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            return metal[1]
        if edge == 1:
            return metal[5 if 1 in (x, y) else 3]
        if y in (7, 8):
            return metal[2 if y == 7 else 5]
        return metal[4 if (x * 3 + y * 7) % 13 else 3]
    brass, yellow = RAMPS['brass'], RAMPS['yellow']

    def band(x, y):
        if y in (0, 15) or x in (0, 15):
            return brass[1 if y == 15 or x == 15 else 4]
        if y % 5 == 2 and x in (4, 11):
            return brass[5]
        return brass[3 if (x + y) % 7 else 2]

    def latch(x, y):
        if (x + y) // 4 % 2:
            return yellow[3 if (x + y) % 4 else 4]
        return iron[2 if (x + y) % 4 else 3]
    collar = {'docking_collar_' + name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)] for name, one in (('band', band), ('latch', latch))}
    return collar | {'tube_' + name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)]
            for name, one in (('plate', plate_), ('rib', rib), ('end', end), ('lining', lining))}


def wing():
    """The Folded Solar Wing: its cells (a sheet is half the texture, hinges along top and middle), the sheets' backs, and the brass of its root."""
    blue = [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in '#0B1430 #13224C #1D3470 #2B4C98 #4470BE #9CC2EE'.split()]
    metal, brass = RAMPS['metallic'], RAMPS['brass']

    def cells(x, y):
        row = y % 8
        if row in (0, 7):
            return metal[3 if row == 0 else 2]
        if x % 4 == 0 and x:
            return blue[4]
        if (x * 3 + row * 2) % 11 == 0 and row in (2, 3):
            return blue[5]
        return blue[2 if row < 3 else 1] if row != 4 else blue[3]

    def back(x, y):
        row = y % 8
        if row in (0, 7):
            return metal[2 if row == 0 else 1]
        return metal[1 if x in (3, 4, 11, 12) else 2 if (x + row) % 5 else 3]

    def root(x, y):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            return brass[4 if 0 in (x, y) else 1]
        if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
            return brass[5]
        return brass[2] if y in (7, 8) else brass[3]
    return {'solar_wing_' + name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)] for name, one in (('cells', cells), ('back', back), ('root', root))}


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


def walkways():
    """The Deck Railing's posts and lower rail, and the Hull Rungs: dark steel in upright pairs, lit on the left, a joint at the foot of each post;
    the rungs are bare metal worn bright along the top, a hazard-yellow grip in the middle."""
    iron, steel, yellow = RAMPS['iron'], RAMPS['andesite'], RAMPS['yellow']

    def post(x, y):
        if y in (7, 8):
            return steel[4 if y == 7 else 2]
        if y > 13:
            return steel[(4, 2)[x % 2]] if y == 14 else iron[1]
        return (iron[5], iron[3])[(x + 1) % 2] if (x + y * 3) % 13 else iron[4]

    def rung(x, y):
        middle = 5 <= x <= 10 or 5 <= y <= 10
        return yellow[4 if (x + y) % 2 else 3] if middle else steel[5 if (x + y) % 5 == 0 else 4]
    return {name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)] for name, one in (('deck_railing', post), ('hull_rungs', rung))}


def registry_plate():
    """The Registry Plate's rim, brass lit from above, and its sunk field, near black with a faint brushed grain, so lit letters stand out."""
    brass, iron = RAMPS['brass'], RAMPS['iron']

    def rim(x, y):
        if y in (0, 15) or x in (0, 15):
            along = x if y in (0, 15) else y
            return brass[5 if along % 8 == 4 else 4 if y == 0 or x == 0 else 2]
        return brass[3]

    def field(x, y):
        return iron[1 if (x * 5 + y * 11) % 13 == 0 or y % 8 == 7 and x % 3 else 0]
    return {'registry_plate_rim': [[rim(x, y) + (255,) for x in range(16)] for y in range(16)],
            'registry_plate_field': [[field(x, y) + (255,) for x in range(16)] for y in range(16)]}


def hangar_cradle():
    """The Hangar Cradle: its andesite deck with a dark channel for the lamp down the middle, its side with a brass band, the hazard-striped curb
    round a pad, the brass rail a ship lies on with its dark rubber top, and its lamps (four columns of four: off, ready, moving, parked)."""
    steel, iron, brass, yellow, copper = (RAMPS[r] for r in ('andesite', 'iron', 'brass', 'yellow', 'copper'))
    lamps = ((iron[1], iron[3]), (RAMPS['cyan'][1], RAMPS['cyan'][3]), (yellow[3], yellow[5]), ((0x3F, 0xA8, 0x4E), (0x9A, 0xEE, 0x9C)))

    def deck(x, y):
        if x in (6, 9):
            return iron[2]
        if x in (7, 8):
            return iron[0]
        if x in (0, 15) or y in (0, 15):
            return steel[4 if x == 0 or y == 0 else 1]
        if x in (1, 14) and y in (3, 12):
            return copper[4]
        if x in (2, 5, 10, 13):
            return steel[1]
        return steel[3 if (x * 7 + y * 5) % 9 else 2]

    def side(x, y):
        # The deck's edge is at the top; the side is twelve high, and its picture hangs from the bottom of the texture.
        if y <= 4:
            return steel[5]
        if y in (7, 8, 9):
            return brass[(5 if x % 8 in (3, 4) else 4, 5 if x % 8 in (3, 4) else 3, 1)[y - 7]]
        if y == 15 or y == 10:
            return steel[1]
        return steel[4 if y == 11 else 3 if (x * 5 + y * 3) % 11 else 2]

    def rim(x, y):
        return yellow[4 if x + y & 1 and (x + y) % 8 < 1 else 3] if (x + y) % 8 < 4 else iron[2]

    def rail(x, y):
        # Its top is the texture's first two columns, its flanks the next four, both along the texture's height.
        if x < 2:
            return iron[(3, 2)[x] if y % 4 else 1]
        return brass[(4, 3, 3, 1)[x - 2] if y % 8 != 4 else (5, 4, 2, 1)[x - 2]] if x < 6 else brass[3]

    def lamp(x, y):
        return lamps[x // 4][1 if x % 4 in (1, 2) and y % 4 in (1, 2) else 0]
    return {'hangar_cradle_' + name: [[one(x, y) + (255,) for x in range(16)] for y in range(16)]
            for name, one in (('deck', deck), ('side', side), ('rim', rim), ('rail', rail), ('lamp', lamp))}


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
    """The smaller pieces' block textures, and the three paints with metals of their own."""
    out = {name: frame(RAMPS[ramp]) for name, ramp in FRAMES.items()}
    out.update({name: trim(RAMPS[ramp]) for name, ramp in TRIMS.items()})
    out.update(engine_housing=housing(), engine_housing_end=housing_end())
    out.update(engine_bell())
    out.update(fuel_tank())
    out.update(vent())
    out.update(tubes())
    out.update(wing())
    out.update(registry_plate())
    out.update(walkways())
    out.update(hangar_cradle())
    out.update({name: paint(True) for name, paint in looks.PAINTS.items()})
    return out


def icons():
    out = {name: trim_icon(RAMPS[ramp]) for name, ramp in TRIMS.items()}
    for name, rows in (('plate_carver', CARVER), ('dome_builder', DOME), ('stencil', STENCIL)):
        out[name] = [[(0, 0, 0, 0) if c == '.' else RAMPS[INK[c][0]][INK[c][1]] + (255,) for c in row] for row in rows]
    return out


def pictures():
    out = {name: plate(name, True) for name in PLATES}
    out.update(wired_hull_plate=wired(out['hull_plating']), wired_hull_plate_end=wired_end(out['hull_plating']))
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
