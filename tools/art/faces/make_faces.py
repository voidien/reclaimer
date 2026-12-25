#!/usr/bin/env python3
"""Draws the block faces that waited for an art run, in code (the owner's answer of 2026-12-22: art by code first).

    python3 tools/art/faces/make_faces.py            # writes the textures
    python3 tools/art/faces/make_faces.py --check    # says whether the files are what this makes (exit 1 if not)
    python3 tools/art/faces/make_faces.py --sheet OUT.png   # one picture of them all, five times their size, to look at

One small function a face, or a line in one, with the paint box of `paint.py`. Change a face here, never the picture. Things stay where they
were on the placeholder, because some models take only a part of their face (a hatch's edge, a cable's middle six texels).
"""
import math
import os
import sys

from paint import ALL, CORNERS, Face, TEXTURES, casing, chance, colour, slab_plate, texels

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
from pngutil import png_read, png_write  # noqa: E402

BLOCKS = os.path.join(TEXTURES, 'block')
FACES = {}


def face(*names):
    def keep(make):
        for n in names:
            FACES[n] = make
        return make
    return keep


# Sensors and screens

@face('vessel_sensor', 'sky_sensor', 'survey_scanner')
def sensor(name):
    glass = {'vessel_sensor': 'ember', 'sky_sensor': 'cyan', 'survey_scanner': 'lime'}[name]
    f = casing(name, inner='iron', deep=2.6)
    f.ring(7.5, 7.5, 3.4, 5.6, 'brass' if name != 'sky_sensor' else 'metallic', 2.9)
    f.shade_round(7.5, 7.5, 5.5)
    f.lens(7.5, 7.5, 3.4, glass, 1.6, lit=1.2)
    if name == 'vessel_sensor':  # cross hairs
        for k in (2, 3, 12, 13):
            for x, y in ((k, 7), (k, 8), (7, k), (8, k)):
                f.put(x, y, 'ember', 2.6 if k in (3, 12) else 1.6)
    if name == 'survey_scanner':  # a sweep over the glass
        for x, y in ((8, 7), (9, 6), (10, 5), (9, 7), (10, 6), (10, 7)):
            f.light(x, y, 1.4)
    f.glow(7.5, 7.5, 8, glass, .35)
    return f


@face('hull_camera')
def camera(name):
    f = Face(name, 'andesite', 2.7)
    f.raised()
    f.bolts(((2, 2), (13, 2), (2, 13), (13, 13)))
    f.ring(7.5, 7.5, 4.2, 6.2, 'iron', 2.8)
    f.shade_round(7.5, 7.5, 6.1)
    f.ring(7.5, 7.5, 3.2, 4.2, 'brass', 3)
    f.lens(7.5, 7.5, 3.2, 'glass', 1.6)
    f.put(9, 9, 'cyan', 3)
    f.put(8, 9, 'cyan', 1.5)
    f.put(9, 8, 'cyan', 1.5)
    return f


@face('video_screen')
def screen(name):
    f = Face(name)
    for x, y in texels(ALL):
        f.put(x, y, 'glass', .55 + (.35 if y % 2 else 0) + .5 * max(0, 1 - (x + y) / 14))
    return f


# Machines

@face('matter_extractor_front')
def extractor(name):
    f = casing(name, 'iron', 3.9, 'plum', 1.2)
    f.disc(7.5, 7.5, 5.6, 'iron', 1)
    f.ring(7.5, 7.5, 4.4, 5.7, 'brass', 3)
    f.shade_round(7.5, 7.5, 5.6)
    for x, y in texels((4, 4, 11, 11)):  # the iris: blades round a hole
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if d <= 4.4:
            f.put(x, y, 'teal' if d > 2.4 else 'cyan', (1.1 + .9 * ((dx > 0) == (dy > 0))) if d > 2.4 else 4.4 - d)
    f.bolts(((7, 1), (8, 14), (1, 8), (14, 7)))
    f.glow(7.5, 7.5, 7, 'cyan', .4, 2)
    return f


@face('matter_extractor_side')
def extractor_side(name):
    f = casing(name, 'iron', 3.9, 'plum', 1.4)
    f.plate((2, 6, 13, 8), 'brass', 3)
    f.bolts(((4, 7), (11, 7)), 'brass', 5)
    f.slots((4, 11, 11, 12), step=2)
    return f


@face('matter_extractor_top')
def extractor_top(name):
    f = casing(name, 'iron', 3.9, 'plum', 1.4)
    f.sunk((4, 4, 11, 11), 'iron', 1)
    for y in (5, 7, 9, 11):
        for x in range(4, 12):
            f.put(x, y, 'iron', 4.2 - (x - 4) * .12)
    return f


@face('station_core_side', 'station_anchor_side')
def core_side(name):
    core = name == 'station_core_side'
    f = casing(name, 'andesite' if core else 'brass', 3 if core else 2.3, 'iron' if core else 'oak', 2.4, 'brass')
    band = 'cyan' if core else 'gold'
    for y in (5, 10):
        for x in range(2, 14):
            f.put(x, y, band, 3.4 if x % 4 else 2.2)
            f.light(x, y + 1, -.6)
        f.glow_line((2, y, 13, y), 2, band, .35, 3)
    f.plate((6, 7, 9, 8), 'brass' if not core else 'metallic', 3)
    return f


@face('station_core_top', 'station_anchor_top')
def core_top(name):
    core = name == 'station_core_top'
    f = casing(name, 'andesite' if core else 'brass', 3 if core else 2.3, 'iron' if core else 'oak', 2.4, 'brass')
    band = 'cyan' if core else 'gold'
    f.plate((3, 3, 12, 12), 'metallic' if core else 'brass', 2.4)
    f.sunk((5, 5, 10, 10), 'iron', 1)
    for x, y in texels((4, 4, 11, 11)):
        if x in (4, 11) or y in (4, 11):
            f.put(x, y, band, 3.2 if (x + y) % 5 else 4.2)
    f.disc(7.5, 7.5, 2.3, band, 3.4)
    f.glow(7.5, 7.5, 8, band, .35, 3)
    return f


@face('station_core_bottom', 'station_anchor_bottom')
def core_bottom(name):
    core = name == 'station_core_bottom'
    f = slab_plate(name, 'andesite' if core else 'brass', 2.6 if core else 2.1)
    f.sunk((4, 4, 11, 11), 'iron' if core else 'oak', 2.4)
    f.bolts(((7, 2), (8, 13), (2, 8), (13, 7)))
    return f


@face('airship_envelope')
def envelope(name):
    f = Face(name, 'canvas', 3.4, .5)
    for x, y in texels(ALL):  # the weave
        f.light(x, y, .22 if (x + y) % 2 else -.1)
    f.fill((9, 1, 14, 6), 'canvas', 2.7, .3)
    for x in range(9, 15):
        for y in (0, 7):
            f.put(x, y, 'canvas', .8 if x % 2 else 3)
    for y in range(1, 7):
        for x in (8, 15):
            f.put(x, y, 'canvas', .8 if y % 2 else 3)
    for x in range(16):  # the seam and its stitches
        f.light(x, 9, -.9)
        f.light(x, 8, .5)
        f.put(x, 10, 'leather' if x % 3 == 1 else 'canvas', 2 if x % 3 == 1 else 2.6)
    return f


@face('gondola_hull')
def gondola(name):
    f = Face(name, 'oak', 2.6, .5)
    for y0, y1, joint in ((0, 4, 10), (5, 10, 4), (11, 15, 12)):
        for x in range(16):
            f.light(x, y0, .9)
            f.light(x, y1, -1.3)
        for y in range(y0, y1 + 1):
            f.put(joint, y, 'oak', .7)
            f.light(joint + 1, y, .5)
        for x, y in texels((0, y0 + 1, 15, y1 - 1)):  # the grain runs along
            f.light(x, y, .7 * (chance(name, y, (x + y * 5) // 5) - .5))
    f.bolts(CORNERS + ((8, 2), (6, 7), (2, 7)))
    return f


@face('bio_engine_side')
def bio_side(name):
    f = casing(name, 'brass', 3.1, 'iron', 2.2, 'iron')
    f.bolts(CORNERS, 'brass', 5)
    for x in (4, 9):
        f.bar((x, 2, x + 2, 13), 'green', 2.7)
        for y in (2, 13):
            f.bar((x, y, x + 2, y), 'brass', 3.4, 'y')
        for y in (4 + x // 4, 9 - x // 5):
            f.put(x + 1, y, 'green', 5)
    f.glow_line((4, 3, 11, 12), 2, 'green', .3, 3)
    return f


@face('bio_engine_back')
def bio_back(name):
    f = slab_plate(name, 'brass', 2.9, 'iron')
    f.bolts(CORNERS, 'brass', 5)
    f.ring(7.5, 7.5, 3, 4.6, 'andesite', 3)
    f.shade_round(7.5, 7.5, 4.6)
    f.disc(7.5, 7.5, 3, 'iron', .9, .5)
    f.plate((7, 7, 8, 8), 'andesite', 3.4, .1, .4, 0)
    return f


@face('bio_engine_nozzle')
def bio_nozzle(name):
    f = slab_plate(name, 'brass', 2.9, 'brass')
    f.ring(7.5, 7.5, 5, 6.9, 'iron', 2.8, 1.6)
    f.shade_round(7.5, 7.5, 6.8)
    f.ring(7.5, 7.5, 3.4, 5, 'iron', 1, -1)
    f.disc(7.5, 7.5, 3.4, 'green', 3.2, .3)
    f.disc(7.5, 7.5, 1.6, 'green', 4.8, .2)
    f.glow(7.5, 7.5, 7, 'green', .5, 3)
    return f


@face('charging_pad_top')
def pad_top(name):
    f = casing(name, 'andesite', 2.9, 'iron', 2.4)
    for a, b, metal in ((3, 12, 'copper'), (5, 10, 'copper')):
        for x, y in texels((a, a, b, b)):
            if x in (a, b) or y in (a, b):
                f.put(x, y, metal, 3.6 if x == a or y == a else 2.4)
    for x, y in texels((4, 4, 11, 11)):
        if x in (4, 11) or y in (4, 11):
            f.put(x, y, 'cyan', 2.6 + .8 * ((x + y) % 3 == 0))
    f.plate((7, 7, 8, 8), 'brass', 3.6, .1, .6, 0)
    f.glow(7.5, 7.5, 8, 'cyan', .35, 3)
    return f


@face('charging_pad_side')
def pad_side(name):
    f = Face(name, 'andesite', 2.8)
    for top in (0, 8):  # the pad is the lower half; the upper half is the same strip
        f.raised((0, top, 15, top + 7))
        f.sunk((1, top + 2, 14, top + 5), 'iron', 2)
        for x in range(1, 15):
            f.put(x, top + 3, 'cyan', 3.4 if x % 5 else 1.4)
        f.glow_line((1, top + 3, 14, top + 3), 2, 'cyan', .4, 3)
    return f


@face('heater_side', 'heater_side_heated', 'heater_side_superheated')
def heater(name):
    hot = {'heater_side': None, 'heater_side_heated': 'ember', 'heater_side_superheated': 'cyan'}[name]
    f = casing('heater_side', deep=2.3)
    f.sunk((3, 3, 12, 12), 'iron', 1)
    for y in (4, 7, 10):
        for x in range(4, 12):
            f.put(x, y, hot or 'iron', (4.4 - abs(x - 7.5) * .35) if hot else .2)
            f.put(x, y + 1, hot or 'iron', (2.6 - abs(x - 7.5) * .2) if hot else .6)
        for x in range(3, 13):
            f.put(x, y + 2, 'andesite', 3 if y < 10 else 2.2)
    for x in range(3, 13):
        f.put(x, 3, 'andesite', 3.2)
    if hot:
        f.glow(7.5, 7.5, 8, hot, .4, 3)
    return f


@face('heater_top')
def heater_top(name):
    f = casing(name, deep=2.3)
    f.sunk((4, 4, 11, 11), 'iron', .6)
    for x, y in texels((4, 4, 11, 11)):
        if (x // 2 + y // 2) % 2:
            f.put(x, y, 'andesite', 3.3 if x % 2 == 0 and y % 2 == 0 else 2.4)
    return f


@face('blueprint_printer_side')
def printer(name):
    f = casing(name, 'andesite', 3, 'steelblue', 2.4)
    f.sunk((3, 4, 12, 7), 'iron', .8)
    for x in range(4, 12):
        f.put(x, 5, 'cyan', 3.4 if x in (6, 7) else 1.8)
    f.glow_line((4, 5, 11, 5), 2, 'cyan', .4, 3)
    f.plate((4, 9, 11, 13), 'cell', 3)  # the sheet coming out
    for x, y in ((5, 10), (6, 10), (7, 10), (9, 10), (5, 12), (6, 12), (8, 12), (9, 12), (10, 11), (9, 11)):
        f.put(x, y, 'sky', 5)
    return f


@face('blueprint_printer_top')
def printer_top(name):
    f = casing(name, 'andesite', 3, 'cell', 2.6)
    for x, y in texels((2, 2, 13, 13)):
        if x % 4 == 1 or y % 4 == 1:
            f.light(x, y, .7)
    f.sprite('''
        ..aaaaaaaa..
        .a...a....a.
        .a...a....a.
        .a...aaaaaa.
        .a........a.
        .a..bbb...a.
        .aa.b.b..aa.
        ..a.bbb..a..
        ..aa....aa..
        ....aaaa....''', {'a': ('sky', 5), 'b': ('sky', 4)}, 2, 3)
    f.bar((2, 2, 13, 2), 'brass', 3.2)
    f.bar((2, 13, 13, 13), 'brass', 2.6)
    return f


@face('dust_tank')
def dust_tank(name):
    f = casing(name, deep=2.6)
    f.ring(7.5, 7.5, 4.6, 6, 'brass', 3)
    f.shade_round(7.5, 7.5, 6)
    for x, y in texels(ALL):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if d <= 4.6:
            swirl = (d * 1.3 + math.atan2(dy, dx) * 1.6) % 3
            f.put(x, y, 'canvas' if swirl < 1.2 else 'metallic', (2.6 if swirl < 1.2 else 1.6) + .3 * (dx + dy) / 6)
    f.put(5, 4, 'sky', 5)
    f.put(4, 5, 'sky', 5)
    f.put(5, 5, 'sky', 4)
    f.plate((2, 12, 13, 13), 'copper', 3, .2, .7, 0)
    return f


# Ship fittings

@face('viewport')
def viewport(name):
    f = Face(name)
    for x, y in texels(ALL):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            up = (x < 2 or y < 2) and not (x > 13 or y > 13)
            f.put(x, y, 'andesite', (3.8 if up else 1.6) if edge == 0 else (2 if up else 3.4))
    f.bolts(CORNERS)
    for x, y, v in ((8, 5, 4), (7, 6, 4), (6, 7, 4), (5, 8, 3.4), (12, 9, 3.4), (11, 10, 4), (10, 11, 4), (9, 12, 3.4)):
        f.put(x, y, 'sky', v)
        f.alpha[x, y] = 200
    return f


@face('viewport_frame')
def viewport_frame(name):
    """The steel round a window as strips, laid along whichever edges have a frame (client/render/WindowModel): rows 0 and 1 are the outer and the
    inner texel of a top or left edge, 2 and 3 those of a bottom or right one; four texels of brass at 12, 12 are a corner's rivet."""
    f = Face(name, 'andesite', 2.7, .2)
    for y, v in enumerate((3.8, 2, 1.6, 3.4)):
        for x in range(16):
            f.put(x, y, 'andesite', v + .35 * (chance(name, x // 3, y) - .5))
    for x, y in texels((12, 12, 13, 13)):
        f.put(x, y, 'brass', 4.2)
    return f


@face('viewport_pane_top')
def pane_top(name):
    f = Face(name, 'andesite', 2.8, .2)
    for y in range(16):
        f.put(7, y, 'sky', 3.6)
        f.put(8, y, 'glass', 3)
        f.light(6, y, -1)
        f.light(9, y, .6)
    return f


@face('deck_grating')
def grating(name):
    f = Face(name)
    for x, y in texels(ALL):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            f.put(x, y, 'andesite', 3.2 if x == 0 or y == 0 else 1.6)
        elif y in (5, 10):
            f.put(x, y, 'andesite', 4.2 if x % 3 != 0 else 4.8)
        elif x % 3 == 0:
            f.put(x, y, 'andesite', {0: 3, 1: 2.6}[y % 2] if y not in (6, 11) else 1.6)
    return f


def door_panel(name):
    f = Face(name, 'andesite', 2.9)
    f.raised()
    return f


@face('hull_door_bottom')
def door_bottom(name):
    f = door_panel(name)
    f.sunk((2, 0, 13, 13), 'andesite', 2.3)
    for x in range(2, 14):
        f.put(x, 0, 'andesite', 2.3)
    f.plate((3, 9, 12, 12), 'iron', 3)  # the kick plate and its tread
    for x, y in texels((4, 10, 11, 11)):
        if (x + y) % 3 == 0:
            f.put(x, y, 'andesite', 3.6)
    f.plate((11, 3, 12, 6), 'brass', 3.4, .1, .8)
    f.bolts(((1, 14), (14, 14), (1, 2), (14, 2)))
    return f


@face('hull_door_top')
def door_top(name):
    f = door_panel(name)
    f.sunk((2, 2, 13, 15), 'andesite', 2.3)
    for x, y in texels((4, 3, 11, 11)):
        if x in (4, 11) or y in (3, 11):
            f.put(x, y, 'brass', 3.8 if x == 4 or y == 3 else 2.3)
    f.clear((5, 4, 10, 10))
    for x in range(3, 13):
        f.put(x, 13, 'cyan', 3.2 if x % 4 else 1.8)
    f.glow_line((3, 13, 12, 13), 2, 'cyan', .35, 3)
    f.bolts(((1, 1), (14, 1)))
    return f


@face('pressure_door_bottom')
def pressure_bottom(name):
    """A heavy door's foot: the lower half of its wheel at the top, two dogs a side."""
    f = Face(name, 'andesite', 2.6)
    f.raised()
    f.sunk((2, 0, 13, 13), 'andesite', 2, .3)
    for y in (4, 11):
        for x0 in (0, 13):
            f.plate((x0, y, x0 + 2, y + 1), 'brass', 3.2, .1, .8)
    f.plate((4, 9, 11, 12), 'iron', 2.6)
    for x in range(4, 12):
        f.put(x, 11, 'yellow' if (x // 2) % 2 else 'black', 3.2 if (x // 2) % 2 else 1.4)
    f.ring(7.5, -.5, 3.3, 4.4, 'brass', 3.8)
    for y in range(0, 3):
        f.put(7, y, 'brass', 3.4)
        f.put(8, y, 'brass', 2.6)
    for x in (4, 5, 10, 11):
        f.put(x, 0, 'brass', 2.8)
    f.bolts(((1, 14), (14, 14)))
    return f


@face('pressure_door_top')
def pressure_top(name):
    """Its head: a round window in a bolted ring, and the upper half of the wheel."""
    f = Face(name, 'andesite', 2.6)
    f.raised()
    f.sunk((2, 2, 13, 15), 'andesite', 2, .3)
    for y in (4, 11):
        for x0 in (0, 13):
            f.plate((x0, y, x0 + 2, y + 1), 'brass', 3.2, .1, .8)
    f.ring(7.5, 5.5, 2, 3.9, 'iron', 3)
    for x, y in ((7, 2), (8, 2), (4, 5), (4, 6), (11, 5), (11, 6), (7, 9), (8, 9)):
        f.put(x, y, 'brass', 4)
    f.clear((6, 4, 9, 7))
    f.ring(7.5, 15.5, 3.3, 4.4, 'brass', 3.8)
    for y in range(13, 16):
        f.put(7, y, 'brass', 3.8)
        f.put(8, y, 'brass', 3)
    for x in (4, 5, 10, 11):
        f.put(x, 15, 'brass', 3.6)
    for x in (6, 9):
        f.put(x, 15, 'brass', 3.2)
    f.bolts(((1, 1), (14, 1)))
    return f


@face('blast_door')
def blast(name):
    """A blast door's armour: two heavy ribs across that run on into the next block's, a hazard band between them."""
    f = Face(name, 'andesite', 2.2)
    for y0 in (1, 10):
        for x in range(16):
            for k, v in enumerate((4, 3.2, 3, 2.8, 1.5)):
                f.put(x, y0 + k, 'andesite', v)
        for x in (3, 12):
            f.put(x, y0 + 2, 'brass', 4)
            f.put(x, y0 + 3, 'iron', 1.4)
    for y in (7, 8):
        for x in range(16):
            striped = (x + y) % 8 < 4
            f.put(x, y, 'yellow' if striped else 'black', (3.4 if y == 7 else 2.6) if striped else 1.4)
    for y in (0, 6, 9, 15):
        for x in range(16):
            f.light(x, y, -.7)
    return f


@face('hull_hatch')
def hatch(name):
    f = casing(name, v=2.9, deep=2.2)
    for k in range(3, 13):
        for x, y in ((k, k), (k, 15 - k)):
            f.put(x, y, 'andesite', 3.8 if x + y < 15 or x > 7 and y < 8 else 3.2)
            f.light(x, y + 1, -.7)
    f.disc(7.5, 7.5, 2.2, 'brass', 3.2)
    f.put(7, 7, 'iron', 1)
    f.put(8, 8, 'iron', 2)
    f.plate((6, 12, 9, 12), 'cyan', 3, .1, .6)
    return f


@face('sliding_hatch')
def sliding(name):
    f = Face(name, 'andesite', 2.5)
    for y in range(16):
        k = y % 4
        for x in range(1, 15):
            f.light(x, y, (1.3, .5, -.1, -1.3)[k])
        for x in (0, 15):
            f.put(x, y, 'yellow' if y % 4 < 2 else 'black', 3.4 if y % 4 < 2 else 1.6)
        f.put(7, y, 'cyan', 3 if y % 4 else 1.8)
        f.put(8, y, 'iron', 1)
    f.glow_line((7, 0, 7, 15), 2, 'cyan', .3, 3)
    return f


@face('iris_hatch')
def iris(name):
    f = Face(name, 'iron', 2.6)
    f.raised()
    for x, y in texels((1, 1, 14, 14)):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if d <= 7.4:
            turn = ((math.atan2(dy, dx) + d * .16) / (2 * math.pi) * 8) % 1
            n = int(((math.atan2(dy, dx) + d * .16) / (2 * math.pi) * 8) % 8)
            f.put(x, y, 'andesite', (3.4 if n % 2 else 2.5) - (1.1 if turn < .22 else 0) + (.7 if turn > .8 else 0) - (.8 if d > 6.6 else 0))
    f.disc(7.5, 7.5, 1, 'cyan', 2.6, .4)
    f.bolts(CORNERS)
    return f


@face('iris_blade')
def blade(name):
    f = Face(name, 'andesite', 2.7, .25)
    for x in range(16):
        f.put(x, 0, 'cyan', 2 if x == 0 else 3.4)
        f.light(x, 1, .9)
        f.light(x, 2, -.7)
        f.light(x, 15, -.6)
    for y in range(2, 16):
        f.put(0, y, 'iron', 2.4)
        f.light(1, y, .8)
        f.light(5, y, -.8)
        f.light(6, y, .5)
        f.light(11, y, -.8)
        f.light(12, y, .5)
    return f


@face('hull_frame')
def frame(name):
    f = Face(name, 'iron', 3.4, .3)
    for y in range(16):
        for x, v in ((0, 3.6), (1, 3.9), (2, 2.9), (3, 1.7), (12, 3.6), (13, 3.9), (14, 2.9), (15, 1.7)):
            f.put(x, y, 'andesite', v + .3 * (chance(name, x, y) - .5))
        f.light(4, y, -1.1)
        f.light(11, y, .6)
    f.bolts([(7, y) for y in (1, 5, 9, 13)])
    return f


@face('hull_frame_end')
def frame_end(name):
    f = Face(name, 'iron', 1.6, .3)
    f.plate((0, 0, 15, 3), 'andesite', 3)
    f.plate((0, 12, 15, 15), 'andesite', 3)
    f.plate((6, 3, 9, 12), 'andesite', 3)
    for x in range(6, 10):
        f.put(x, 3, 'andesite', 3)
        f.put(x, 12, 'andesite', 3)
    f.bolts(((2, 1), (13, 1), (2, 13), (13, 13)))
    return f


@face('hull_truss')
def truss(name):
    f = Face(name)
    for k in range(2, 14):
        for x, y, v in ((k, k, 3), (k + 1, k, 3.6), (15 - k, k, 2.6), (14 - k, k, 3.4)):
            f.put(x, y, 'andesite', v)
    for x, y in texels(ALL):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            up = (x < 2 or y < 2) and not (x > 13 or y > 13)
            f.put(x, y, 'andesite', (3.8 if up else 1.6) if edge == 0 else (2.4 if up else 3.2))
    f.bolts(CORNERS)
    f.disc(7.5, 7.5, 1.6, 'brass', 3.2)
    return f


@face('gravity_generator_face', 'gravity_generator_face_lit')
def gravity(name):
    lit = name.endswith('lit')
    f = casing('gravity_generator_face', 'andesite', 2.9, 'iron', 2.2)
    f.disc(7.5, 7.5, 6, 'iron', 1)
    f.ring(7.5, 7.5, 4.9, 6.2, 'andesite', 3)
    f.shade_round(7.5, 7.5, 6)
    f.lens(7.5, 7.5, 4.8, 'violet', 1.2 if not lit else 3, lit=0 if not lit else 2)
    for box in ((7, 0, 8, 2), (7, 13, 8, 15), (0, 7, 2, 8), (13, 7, 15, 8)):
        f.plate(box, 'brass', 3.2, .1, .7, .4)
    if lit:
        f.glow(7.5, 7.5, 9, 'violet', .55, 4)
    return f


@face('gravity_generator_side')
def gravity_side(name):
    f = slab_plate(name, 'andesite', 2.8)
    f.sunk((0, 5, 15, 10), 'iron', 1.4)
    for x in range(16):  # the windings
        for y in range(5, 11):
            f.put(x, y, 'violet', (2.6, 3.4, 2, .6)[x % 4] + (.5 if y == 6 else 0) - (.8 if y in (5, 10) else 0))
    return f


@face('gravity_generator_back')
def gravity_back(name):
    f = slab_plate(name, 'andesite', 2.5, 'brass', ((2, 2), (13, 2), (2, 13), (13, 13)))
    f.sunk((5, 5, 10, 10), 'andesite', 1.9)
    return f


@face('artificial_mass', 'artificial_mass_lit')
def mass(name):
    lit = name.endswith('lit')
    f = Face('artificial_mass', 'iron', 3.6)
    f.raised()
    f.sunk((2, 5, 13, 10), 'iron', 1)
    for x in range(2, 14):
        for y in range(6, 10):
            f.put(x, y, 'violet', ((1.5 if (x + y) % 2 else .8) if not lit else (3.9 if (x + y) % 2 else 2.4) - abs(x - 7.5) * .14))
    for box in ((1, 1, 3, 2), (12, 1, 14, 2), (1, 13, 3, 14), (12, 13, 14, 14)):
        f.plate(box, 'brass', 3, .1, .8)
    f.slots((5, 2, 10, 3), step=2)
    f.slots((5, 12, 10, 13), step=2)
    if lit:
        f.glow_line((2, 6, 13, 9), 3, 'violet', .5, 4)
    return f


@face('hull_lamp', 'hull_lamp_on')
def lamp(name):
    on = name.endswith('on')
    f = casing('hull_lamp', v=2.9, deep=2)
    f.sunk((3, 3, 12, 12), 'iron', 1)
    for x, y in texels((4, 4, 11, 11)):
        d = max(abs(x - 7.5), abs(y - 7.5))
        f.put(x, y, 'cyan' if on else 'plumgrey', (5 - .25 * d) if on else 1.7 + .5 * ((x + y) < 11) + .25 * (x % 3 == 0))
    if not on:
        for x, y in ((5, 6), (6, 5), (5, 5)):
            f.light(x, y, 1.4)
    if on:
        for x, y in texels((4, 4, 11, 11)):
            if x in (7, 8) and 5 <= y <= 10:
                f.put(x, y, 'cyan', 5)
        f.glow(7.5, 7.5, 11, 'cyan', .5, 4)
    return f


@face('light_strip', 'light_strip_on')
def strip(name):
    on = name.endswith('on')
    f = Face('light_strip', 'andesite', 2.8)
    f.raised()
    f.sunk((1, 5, 14, 10), 'iron', 1)
    for x, y in texels((1, 6, 14, 9)):
        f.put(x, y, 'cyan' if on else 'plumgrey', (5 if y in (7, 8) else 4.2) if on else (2 if y == 6 else 1.5) + .3 * (x % 5 == 0))
    f.bolts(((2, 2), (13, 2), (2, 13), (13, 13)))
    if on:
        f.glow_line((1, 6, 14, 9), 5, 'cyan', .6, 4)
    return f


@face('nav_light', 'nav_light_on', 'nav_light_flash')
def nav_lens(name, lit=False):
    """A Nav Light's glass, in white for a dye to colour: only its middle five texels show."""
    lit = lit or name.endswith('on')
    f = Face('nav_light')
    for x, y in texels(ALL):
        d = math.hypot(x - 7.5, y - 7.5)
        f.put(x, y, 'silver', max(3.6, 5.2 - .35 * d) if lit else max(.6, 2.2 - .3 * d) + .5 * (x + y < 13))
    return f


@face('alarm_light', 'alarm_light_on')
def alarm_glass(name, at=None):
    """An Alarm Light's glass, in white for a dye to colour: four columns wide a side, one side after another. Lit, the beam is on side `at` and falls off round it."""
    f = Face('alarm_light')
    for x, y in texels(ALL):
        ribs = .35 * (y % 4 == 3)
        if name == 'alarm_light':
            f.put(x, y, 'silver', 1.5 + .5 * (x % 4 == 1) - ribs)
        else:
            off = abs((x - ((at or 0) * 4 + 1.5) + 8) % 16 - 8)
            f.put(x, y, 'silver', max(2.4, 5.3 - .5 * off) - ribs)
    return f


@face('nav_light_foot')
def nav_foot(name):
    """The foot's top from 4 to 12, its edge below, and the brass collar in the corner."""
    f = Face(name, 'andesite', 2.8)
    f.raised((4, 4, 11, 11))
    f.bolts(((4, 4), (11, 4), (4, 11), (11, 11)), 'iron', 3.4)
    for x, y in texels((0, 0, 5, 5)):
        f.put(x, y, 'brass', 3.6 - .25 * y)
    return f


@face('wired_conduit')
def conduit(name):
    f = Face(name, 'iron', 2.8, .3)
    f.raised(by=.6)
    for x in range(16):
        for y, v in ((6, 2.4), (7, 4), (8, 3.1), (9, 1.4)):
            f.put(x, y, 'copper' if y in (7, 8) else 'iron', v if x % 4 != 3 or y in (6, 9) else v - .9)
    for y in range(16):
        for x, v in ((6, 2.4), (7, 4), (8, 3.1), (9, 1.4)):
            if y not in (7, 8):
                f.put(x, y, 'copper' if x in (7, 8) else 'iron', v if y % 4 != 3 or x in (6, 9) else v - .9)
    f.plate((6, 6, 9, 9), 'brass', 3.4, .1, 1)
    f.bolts(((2, 2), (13, 2), (2, 13), (13, 13)))
    return f


@face('storage_link_cable')
def cable(name):
    f = Face(name)
    for x, y in texels(ALL):
        k = (x + y) % 6
        j = (x - y) % 6
        f.put(x, y, 'cyan' if k == 0 else 'iron', 2.6 if k == 0 else (4.4 if k == 1 else 3.2 if j else 2.2))
    for k in range(16):
        for x, y in ((k, 0), (k, 15), (0, k), (15, k)):
            f.put(x, y, 'iron', 1)
    return f


@face('storage_label', 'storage_label_overflow')
def label(name):
    rim = 'brass' if name.endswith('overflow') else 'cyan'
    f = Face('storage_label', 'iron', 3.2, .25)
    f.raised()
    for x, y in texels((1, 1, 14, 14)):
        if x in (1, 14) or y in (1, 14):
            f.put(x, y, rim, 2.4 if x == 1 or y == 1 else 1.4)
    f.sunk((3, 3, 12, 12), 'iron', 1.8, .2)
    f.bolts(CORNERS, rim, 4.6)
    return f


@face('hull_battery')
def battery(name):
    f = casing(name, 'andesite', 2.8, 'iron', 1.2)
    for x in (3, 7, 11):
        f.bar((x, 3, x + 2 - (x == 11), 9), 'brass', 3)
        f.put(x + 1, 2, 'metallic', 4.4)
        f.bar((x, 5, x + 2 - (x == 11), 6), 'copper', 2.7, 'y')
    f.sunk((3, 11, 12, 12), 'iron', .4)
    for x in range(3, 13):
        for y in (11, 12):
            f.put(x, y, 'green' if x < 10 else 'iron', (4 if y == 11 else 3) if x % 3 != 2 or x > 9 else 1)
    f.glow_line((3, 11, 9, 12), 2, 'green', .3, 3)
    return f


@face('spinner_side')
def spinner(name):
    f = casing(name, 'andesite', 2.8, 'iron', .8)
    for y in (3, 12):  # the spool's two ends
        f.bar((3, y, 12, y), 'brass', 3.4)
    for y in range(4, 12):  # carbon thread on it, wound a little crosswise and fuller in the middle
        for x in range(3 + (y in (4, 11)), 13 - (y in (4, 11))):
            f.put(x, y, 'plum', (2.6, 1.3, .6)[(y * 2 + x // 4) % 3] + 1 - abs(x - 7) * .16)
    for x in (6, 7):  # the light along the spool
        for y in range(4, 12, 2):
            f.light(x, y, .9)
    f.put(12, 8, 'cyan', 3.6)  # the eye the thread runs through
    f.put(12, 7, 'brass', 4)
    f.put(12, 9, 'brass', 2.6)
    f.glow(12, 8, 2.6, 'cyan', .35, 3)
    return f


@face('spinner_end')
def spinner_end(name):
    f = casing(name, 'andesite', 2.8, 'andesite', 2)
    f.disc(7.5, 7.5, 5, 'brass', 2.8)
    f.shade_round(7.5, 7.5, 5)
    f.ring(7.5, 7.5, 2.2, 3.4, 'iron', 2.4)
    f.disc(7.5, 7.5, 2.2, 'iron', .4, dome=0)
    for x, y in ((7, 3), (8, 12), (3, 8), (12, 7)):
        f.put(x, y, 'iron', 1)
    return f


@face('jump_drive')
def jump(name):
    f = casing(name, 'andesite', 2.8, 'iron', 1.8)
    f.ring(7.5, 7.5, 3.6, 5.2, 'violet', 2.5)
    f.shade_round(7.5, 7.5, 5.1)
    f.disc(7.5, 7.5, 3.6, 'violet', .6, .3)
    f.disc(7.5, 7.5, 2.3, 'violet', 4.4, .4)
    f.disc(7.5, 7.5, 1, 'violet', 5, 0)
    for box in ((7, 2, 8, 3), (7, 12, 8, 13), (2, 7, 3, 8), (12, 7, 13, 8)):
        f.plate(box, 'brass', 3.4, .1, .6, .3)
    f.glow(7.5, 7.5, 7.5, 'violet', .45, 4)
    return f


# Shields, rails and the probe

@face('pylon_stone', 'shield_pylon')
def pylon(name):
    f = Face(name, 'stone', 2.8, .5)
    for y in (0, 15):
        for x in range(16):
            f.put(x, y, 'steelblue', 3.6 if y == 0 else 1.8)
    for x in range(16):
        f.light(x, 1, -.9)
        f.light(x, 14, .5)
    if name == 'pylon_stone':
        for x in range(16):
            f.put(x, 7, 'steelblue', 3.8)
            f.put(x, 8, 'steelblue', 2)
            f.light(x, 9, -.9)
            f.light(x, 6, .5)
    else:
        f.ring(7.5, 7.5, 3, 4.8, 'steelblue', 3.2)
        f.shade_round(7.5, 7.5, 4.7)
        f.disc(7.5, 7.5, 3, 'iron', .8, .4)
        f.plate((7, 7, 8, 8), 'andesite', 3.6, .1, .5, 0)
    return f


@face('cargo_railgun')
def railgun(name):
    f = casing(name, 'andesite', 3, 'steelblue', 2)
    for x in (3, 11):
        f.bar((x, 1, x + 1, 14), 'copper', 3.4)
        for y in (3, 8, 12):
            f.put(x, y, 'brass', 4.8)
    f.plate((5, 5, 10, 10), 'andesite', 3.2)
    f.sunk((6, 6, 9, 9), 'iron', .3, .1)
    f.put(9, 9, 'cyan', 2)
    return f


@face('railgun_catcher')
def catcher(name):
    f = casing(name, 'andesite', 3, 'brass', 1.5)
    f.plate((3, 3, 12, 12), 'leather', 3, .4)  # the padding
    f.sunk((5, 5, 10, 10), 'iron', .4, .1)
    for k in (4, 7, 8, 11):
        for x, y in ((k, 3), (k, 12), (3, k), (12, k)):
            f.light(x, y, -.9)
    return f


@face('probe_capsule')
def capsule(name):
    f = Face(name, 'white', 2.8, .5)
    for k in range(16):
        f.light(8, k, -1.5)
        f.light(9, k, .5)
        f.light(k, 7, -1.5)
        f.light(k, 8, .5)
    f.bolts([(x, y) for x in (2, 6, 11, 14) for y in (2, 13)], 'andesite', 1.4)
    for x, y in texels((0, 8, 15, 15)):  # scorched from below
        f.light(x, y, -.34 * (y - 7) * (.6 + .8 * chance(name, 'burn', x // 2)))
    f.rusty(5)
    f.stains(4)
    return f


@face('probe_launcher')
def launcher(name):
    f = casing(name, deep=2)
    f.ring(7.5, 7.5, 3.6, 5.6, 'brass', 3)
    f.shade_round(7.5, 7.5, 5.5)
    f.disc(7.5, 7.5, 3.6, 'iron', .4, -.6)
    f.ring(7.5, 7.5, 2, 2.9, 'iron', 1.4, -.8)
    for x, y in ((7, 2), (8, 2), (7, 13), (8, 13), (2, 7), (2, 8), (13, 7), (13, 8)):
        f.put(x, y, 'yellow', 3.4)
    return f


# Hull paints

@face('paint_fugitive_rust')
def paint_rust(name):
    f = Face(name, 'rust', 2.8, 1)
    for x in range(16):
        f.light(x, 7, -1.2)
        f.light(x, 8, .7)
    f.rusty(9, 'rust', 4)
    f.stains(6, by=-1)
    f.bolts([(x, y) for x in (2, 13) for y in (2, 10)], 'rust', 4.6)
    return f


@face('paint_ark_white')
def paint_white(name):
    f = Face(name, 'white', 3.8, .25)
    for k in range(16):
        f.light(7, k, -1.8)
        f.light(8, k, .8)
        f.light(k, 7, -1.8)
        f.light(k, 8, .8)
    f.bolts([(x, y) for x in (2, 13) for y in (2, 13)], 'white', 2)
    return f


@face('paint_mind_black')
def paint_black(name):
    f = Face(name, 'black', 1.8, .4)
    for y in (4, 11):
        for x in range(16):
            f.put(x, y, 'cyan', 1.2 if x % 8 != 3 else 3)
            f.light(x, y + 1, -.6)
        f.glow_line((0, y, 15, y), 2, 'cyan', .2, 1)
    for x, y in ((3, 5), (3, 6), (3, 7), (11, 10), (11, 9), (11, 8)):
        f.put(x, y, 'cyan', 1)
    return f


@face('paint_hazard_stripes')
def paint_hazard(name):
    f = Face(name, 'yellow', 3.4, .4)
    for x, y in texels(ALL):
        if (x + y) % 8 < 4:
            f.put(x, y, 'black', 2.4 + .5 * (chance(name, x, y) - .5))
        elif (x + y) % 8 == 4:
            f.light(x, y, .6)
    f.stains(3, by=-.6)
    return f


# Wrecks and relics

def old_hull(name):
    f = Face(name, 'andesite', 2.4, .9)
    for x in range(16):
        f.light(x, 7, -1.4)
        f.light(x, 8, .7)
    f.bolts([(x, y) for x in (2, 7, 13) for y in (2, 10)], 'andesite', 4)
    f.stains(6)
    f.rusty(5)
    return f


@face('relic_hull')
def relic_hull(name):
    return old_hull(name)


# A wreck's wall is hundreds of these side by side, so the block has four faces and the game picks one for each place: the rust of a single
# face stood in the same corner of every block, like wallpaper (the look of 2026-12-23).
@face('relic_hull_plain', 'relic_hull_worn', 'relic_hull_patched')
def relic_hull_more(name):
    f = Face(name, 'andesite', 2.4, .9)
    for x in range(16):
        f.light(x, 7, -1.4)
        f.light(x, 8, .7)
    f.bolts([(x, y) for x in (2, 7, 13) for y in (2, 10)], 'andesite', 4)
    f.stains({'relic_hull_plain': 3, 'relic_hull_worn': 9, 'relic_hull_patched': 5}[name])
    if name == 'relic_hull_patched':
        f.plate((3, 9, 12, 14), 'andesite', 3)
        f.bolts([(4, 10), (11, 10), (4, 13), (11, 13)], 'andesite', 4.4)
        f.rusty(2)
    return f


@face('relic_seat')
def seat(name):
    f = Face(name, 'leather', 2.7, .7)
    for x in range(16):
        f.put(x, 0, 'andesite', 3.4)
        f.put(x, 15, 'andesite', 1.6)
        f.light(x, 1, -.8)
        f.light(x, 7, -1.2)
        f.light(x, 8, .8)
    for x in (5, 10):
        f.put(x, 4, 'leather', .6)
        f.put(x, 11, 'leather', .6)
        for dx, dy in ((-1, 0), (1, 0), (0, 1)):
            f.light(x + dx, 4 + dy, -.6)
            f.light(x + dx, 11 + dy, -.6)
    f.line(((12, 9), (13, 11), (12, 13)), 'leather', .4)
    f.put(13, 12, 'canvas', 3)
    f.line(((2, 3), (3, 5)), 'leather', .6)
    return f


@face('relic_casing')
def relic_casing(name):
    f = Face(name, 'void', 2.6, .4)
    for k in range(16):
        for a in (3, 12):
            f.put(a, k, 'cyan', 0)
            f.put(k, a, 'cyan', 0)
            f.light(a + 1, k, .5)
            f.light(k, a + 1, .5)
    for x in (3, 12):
        for y in (3, 12):
            f.put(x, y, 'cyan', 1.4)
    f.tints.append((lambda x, y: .45 if x in (3, 12) or y in (3, 12) else 0, (12, 20, 36)))
    return f


@face('relic_array')
def relic_array(name):
    f = Face(name, 'void', 2.4, .3)
    for i in range(5):
        for j in range(4):
            x, y = 1 + i * 3, 1 + j * 4
            f.put(x, y, 'teal', 3)
            f.put(x + 1, y, 'teal', 1.8)
            f.put(x, y + 1, 'teal', 1.8)
            f.put(x + 1, y + 1, 'teal', 1)
            f.light(x + 2, y + 1, -.8)
            f.light(x + 1, y + 2, -.8)
    f.put(4, 5, 'cyan', 3)
    f.line(((10, 9), (11, 10)), 'void', .4)
    return f


@face('engine_assembly')
def engine(name):
    f = casing(name, 'andesite', 2.8, 'andesite', 1.6)
    f.disc(7.5, 7.5, 5.6, 'iron', 1)
    f.ring(7.5, 7.5, 4.4, 5.8, 'copper', 2.9)
    f.shade_round(7.5, 7.5, 5.7)
    for x, y in texels((3, 3, 12, 12)):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if 1.4 < d <= 4.4:
            f.put(x, y, 'andesite', .8 + 2.4 * (((math.atan2(dy, dx) + d * .12) / (2 * math.pi) * 8) % 1))
    f.disc(7.5, 7.5, 1.4, 'brass', 3.2)
    f.rusty(3)
    f.stains(3)
    return f


@face('reactor_housing')
def reactor(name):
    f = casing(name, 'andesite', 2.8, 'moss', 2.4)
    for y in (2, 13):
        for x in range(3, 13):
            f.put(x, y, 'yellow' if (x + y) % 4 < 2 else 'black', 3.2 if (x + y) % 4 < 2 else 1.6)
    f.plate((5, 4, 10, 11), 'iron', 3.2)
    f.sunk((6, 5, 9, 10), 'green', 1.4, .2)
    for y in range(5, 11):
        for x in (7, 8):
            f.put(x, y, 'green', 4.2 - abs(y - 7.5) * .5)
    f.glow(7.5, 7.5, 7, 'green', .45, 3)
    return f


@face('cargo_crane')
def crane(name):
    f = Face(name, 'iron', 1.6, .3)
    for k in range(16):  # the lattice behind two rails
        for a in (0, 8):
            x, y = (a + k) % 16, k
            if 2 <= x <= 13:
                f.put(x, y, 'yellow', 3.2)
                f.light(x, y + 1, -.6)
    for x0 in (0, 13):
        for y in range(16):
            for d, v in ((0, 4), (1, 3.3), (2, 2.1)):
                f.put(x0 + d, y, 'yellow', v + .5 * (chance(name, x0 + d, y) - .5))
    for y in (0, 8):
        for x in range(16):
            f.put(x, y, 'yellow', 3.8)
            f.light(x, y + 1, -.8)
    f.bolts([(x, y) for x in (1, 14) for y in (3, 11)], 'iron', 2)
    f.rusty(4)
    f.stains(4)
    return f


@face('relic_smashed_instruments')
def instruments(name):
    f = Face(name, 'andesite', 2.1, .6)
    f.raised(by=.6)
    for i, (cx, cy) in enumerate(((4, 4), (11, 4), (4, 11), (11, 11))):
        f.disc(cx, cy, 2.9, 'brass', 2.3)
        f.disc(cx, cy, 2, 'glass' if i % 3 else 'paper', 1 if i % 3 else 1.6, -.4)
        f.line(((cx, cy), (cx + (1, -1, 0, 1)[i], cy - (1, 1, 2, 0)[i])), 'red', 3.2)
    for x, y in ((6, 2), (5, 3), (2, 5), (10, 5), (9, 6), (12, 3), (13, 2), (3, 12), (2, 13), (5, 10), (12, 12), (13, 13)):
        f.put(x, y, 'sky', 4.4 if (x + y) % 2 else 3)
    for x, y in ((7, 14), (9, 14), (8, 8), (1, 8), (14, 7)):
        f.put(x, y, 'sky', 4)
    return f


@face('relic_pod_cradle')
def cradle(name):
    f = old_hull(name)
    f.ring(7.5, 7.5, 4.2, 5.6, 'andesite', 3)
    f.shade_round(7.5, 7.5, 5.5)
    f.disc(7.5, 7.5, 4.2, 'iron', .5, -.5)
    for box in ((6, 0, 9, 3), (6, 12, 9, 15), (0, 6, 3, 9), (12, 6, 15, 9)):
        f.plate(box, 'brass', 2.4, .4)
    return f


@face('relic_cargo_rack')
def rack(name):
    f = Face(name, 'iron', .9, .3)
    for y in (0, 5, 10, 15):
        for x in range(16):
            f.put(x, y, 'andesite', 3.4 if y else 3)
            f.light(x, y + 1, -.6)
    for x in (0, 15):
        for y in range(16):
            f.put(x, y, 'andesite', 3 if x == 0 else 1.8)
    for x0, y0, x1, y1 in ((9, 1, 13, 4), (2, 6, 5, 9), (6, 7, 8, 9), (10, 12, 13, 14)):
        f.plate((x0, y0, x1, y1), 'leather', 3)
        for y in range(y0, y1 + 1):
            f.put((x0 + x1) // 2, y, 'andesite', 3.4)
    f.rusty(3)
    return f


@face('relic_crossed_chart')
def chart(name):
    f = Face(name, 'paper', 3.2, .4)
    f.raised(by=1.2)
    for x, y in texels((1, 1, 14, 14)):
        if x % 5 == 2 or y % 5 == 2:
            f.light(x, y, -.5)
    for cx, cy, r, crossed in ((4, 4, 2.4, True), (11, 3, 1.5, True), (12, 10, 2.4, True), (5, 11, 1.5, False)):
        f.ring(cx, cy, r - .9, r + .1, 'steelblue', 1.6, .2)
        f.put(cx, cy, 'steelblue', 2.4)
        if crossed:
            k = round(r)
            f.line(((cx - k, cy - k), (cx + k, cy + k)), 'red', 3)
            f.line(((cx - k, cy + k), (cx + k, cy - k)), 'red', 2.6)
    for x, y in ((8, 7), (9, 13), (2, 8), (14, 6), (7, 1)):
        f.put(x, y, 'steelblue', 1)
    return f


@face('wreck_nav_light')
def nav(name, lit=False):
    f = old_hull(name)
    f.disc(7.5, 7.5, 5.5, 'iron', 2)
    f.ring(7.5, 7.5, 4, 5.4, 'andesite', 2.8)
    f.lens(7.5, 7.5, 4, 'green', 3.2 if lit else 1.1, lit=1.5 if lit else 0)
    if lit:
        f.glow(7.5, 7.5, 9, 'green', .45, 4)
    return f


@face('wreck_emergency_light')
def emergency(name):
    f = old_hull(name)
    f.disc(7.5, 7.5, 5.5, 'iron', 1.6)
    f.lens(7.5, 7.5, 4.6, 'red', 2.8, lit=1.8)
    for x in (4, 7, 10):  # the grille over it, one bar broken
        for y in range(2, 14):
            if not (x == 10 and 5 <= y <= 8):
                f.put(x, y, 'andesite', 3 if y < 8 else 2)
    f.glow(7.5, 7.5, 9, 'red', .4, 4)
    return f


@face('wreck_sparks')
def sparks(name):
    f = old_hull(name)
    f.sprite('''
        ....kkkkkk....
        ..kkkkkkkkkk..
        .kkkkkkkkkkkk.
        .kkkkkkkkkkkk.
        ..kkkkkkkkkkk.
        .kkkkkkkkkkk..
        ..kkkkkkkkk...
        ....kkkkkk....''', {'k': ('iron', .5)}, 1, 4)
    f.line(((2, 6), (6, 8), (9, 7)), 'copper', 3.4)
    f.line(((13, 9), (10, 9), (8, 10)), 'red', 2.4)
    f.line(((3, 9), (5, 10), (6, 9)), 'iron', 4)
    for x, y, v in ((9, 7, 5), (10, 6, 4), (11, 7, 3), (8, 9, 4.6), (9, 5, 3), (7, 9, 3), (10, 8, 4), (12, 5, 3)):
        f.put(x, y, 'gold', v)
    f.glow(9.5, 7.5, 5, 'gold', .4, 4)
    return f


def two_halves(name):
    f = old_hull('relic_hull')
    for y in range(16):
        for x, v in ((6, None), (7, .3), (8, .3), (9, None)):
            if v is None:
                f.light(x, y, -.9 if x == 6 else .9)
            else:
                f.put(x, y, 'iron', v)
    return f


@face('wreck_door')
def wreck_door(name):
    f = two_halves(name)
    f.plate((5, 6, 10, 9), 'iron', 3.4)
    f.sunk((6, 7, 9, 8), 'red', 1.3, .1)
    f.put(6, 7, 'red', 2.6)
    return f


@face('wreck_door_inside')
def wreck_door_inside(name):
    f = two_halves(name)
    for x in (3, 11):
        f.bar((x, 4, x + 1, 11), 'brass', 2.8)
        for y in (4, 11):
            f.put(x, y, 'iron', 3.6)
            f.put(x + 1, y, 'iron', 2)
        for y in range(5, 12):
            f.light(x + 2, y, -.9)
    return f


@face('relic_locker')
def locker(name):
    f = Face(name, 'rust', 3, .8)
    f.raised()
    for x0 in (2, 8):
        f.sunk((x0, 2, x0 + 5, 13), 'rust', 2.5, .7)
    f.slots((3, 4, 6, 7), v=.6, step=2)
    f.slots((9, 4, 12, 7), v=.6, step=2)
    f.plate((6, 8, 9, 11), 'andesite', 3)
    f.put(7, 9, 'iron', .6)
    f.put(8, 10, 'iron', .6)
    f.stains(4)
    return f


@face('relic_core')
def relic_core(name):
    f = casing(name, 'void', 3.8, 'void', 2, None)
    f.sunk((4, 4, 11, 11), 'void', .6, .1)
    f.sprite('''
        ...aa...
        ..abba..
        .abccda.
        abccddda
        abcdddea
        .addeea.
        ..aeea..
        ...aa...''', {'a': ('teal', 2), 'b': ('cyan', 4.6), 'c': ('cyan', 3.4), 'd': ('cyan', 2), 'e': ('cyan', .6)}, 4, 4)
    f.glow(7.5, 7.5, 8, 'cyan', .4, 2)
    return f


@face('monolith_stone')
def monolith(name):
    f = Face(name, 'void', 2.2, .35)
    for x, y in texels(ALL):
        f.light(x, y, .9 * (chance(name, x, y // 7) - .5))
    return f


@face('data_monolith', 'data_monolith_lit')
def data(name):
    lit = name.endswith('lit')
    f = monolith('monolith_stone')
    paths = (((3, 15), (3, 9), (5, 7), (5, 0)), ((8, 15), (8, 12), (7, 11), (7, 4), (9, 2), (9, 0)), ((12, 15), (12, 6), (11, 5), (11, 0)))
    for path in paths:
        f.line(path, 'violet' if lit else 'void', 3.8 if lit else 4)
    for x, y in ((3, 11), (5, 4), (7, 8), (12, 10), (9, 1), (11, 3), (14, 7), (1, 5)):
        f.put(x, y, 'violet' if lit else 'void', 5)
        f.light(x + 1, y, 1.4)
    if lit:
        f.glow_line((3, 0, 12, 15), 2, 'violet', .3, 2)
        f.tints.append((lambda x, y: .25, (72, 42, 128)))
    return f


# Rock: the four finished rocks with what is in them, and its shadow on the rock

ROCK_RAMPS = {k: [tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) for h in v.split()] for k, v in {
    'carbon': '#151322 #1C192C #25223A #322C58 #3E347A #5546A4', 'ice': '#74C6C2 #8AD8D1 #9FE3DB #B4EDE4 #D3F7EF #F0FFFB',
    'metallic': '#606266 #787A7D #8E9092 #A6A8A9 #C8CACB #F6F8F8', 'silicate': '#85481F #A2582C #B86A3A #C97A48 #DA9160 #EFB07C'}.items()}
# Two layers of lumps (how many, how tall, how sharp), how strongly the light falls, the grain, the middle step, how flat the lumps lie, how dark
# the cracks are, and the seed, picked by eye.
ROCKS = {'carbon': ((7, 1, 1.2), (16, .6, 1), 1.5, .3, 1.25, 1, .9, 0), 'ice': ((6, 1, 1.6), (14, .45, 1), 1.05, .1, 2.2, 1, .45, 0),
         'metallic': ((7, 1, 1), (20, .5, 1), 1.15, .35, 2, 1, .7, 1), 'silicate': ((8, 1, 1), (18, .6, 1), 1.15, .3, 2.3, 1.5, .7, 0)}
_ROCK = {}


# What glints in the plain rock, not under an ore: (across, down, how far along the ramp), light at the top left and its shadow beside it.
GLINTS = {'carbon': ((4, 2, 4.6), (11, 6, 4.6), (2, 10, 4.6), (9, 13, 4.6), (14, 1, 4)), 'silicate': (),
          'ice': ((2, 5, 5), (9, 1, 5), (8, 13, 5)), 'metallic': ((3, 3, 5), (10, 10, 5), (12, 2, 5), (6, 13, 5), (1, 9, 5))}


def rock_colour(kind, v):
    v = min(5, max(0, round(v * 3) / 3))
    k = min(4, int(v))
    a, b = ROCK_RAMPS[kind][k:k + 2]
    return tuple(round(a[c] * (1 - v + k) + b[c] * (v - k)) for c in range(3))


def stone(kind):
    """Broken rock that repeats every 16 texels: lumps with cracks between them, as a height map lit from the top left."""
    if kind in _ROCK:
        return _ROCK[kind]
    *layers, strong, grain, base, flat, crack, seed = ROCKS[kind]

    def away(px, py, sx, sy):
        return math.hypot((px - sx + 8) % 16 - 8, ((py - sy + 8) % 16 - 8) * flat)

    def spots(layer, n):
        """`n` places, each the farthest of eight tries from the ones before it."""
        out = []
        for i in range(n):
            tries = [(chance(seed, kind, layer, i, t, 'x') * 16, chance(seed, kind, layer, i, t, 'y') * 16) for t in range(8)]
            out.append(max(tries, key=lambda p: min([away(*p, *q) for q in out] or [0])))
        return out
    at = [spots(k, layer[0]) for k, layer in enumerate(layers)]

    def height(x, y):
        z = 0
        for k, (n, tall, sharp) in enumerate(layers):
            wide = 16 / math.sqrt(n)
            near, other, *_ = sorted(away(x, y, *spot) / wide + .2 * chance(kind, k, 'r', q) for q, spot in enumerate(at[k]))
            z += tall * min(1, (other - near) * sharp * 1.6) ** .7 * wide / 4 - tall * near * .8
        return z
    high = [[height(x, y) for x in range(16)] for y in range(16)]
    mean = sum(map(sum, high)) / 256

    def one(x, y):
        z = high[y][x]
        slope = (z - high[y - 1][x - 1]) * .7 + (z - high[y - 1][x]) * .35 + (z - high[y][x - 1]) * .35
        v = base + strong * max(-1, min(1.2, slope)) + crack * .55 * (z - mean) + (chance(kind, 'g', x, y) - .5) * 2 * grain
        return rock_colour(kind, v)
    _ROCK[kind] = [[one(x, y) for x in range(16)] for y in range(16)]
    return _ROCK[kind]


def rock(name, of):
    f = Face(name)
    f.base = stone(of)
    for x, y in texels(ALL):
        f.at[y][x] = ('rgb', f.base[y][x])
    return f


@face(*('asteroid_' + k for k in ROCKS))
def asteroid(name):
    kind = name[9:]
    f = rock(name, kind)
    for x, y, v in GLINTS[kind]:
        for dx, dy, by in ((0, 0, 0), (1, 0, 1), (0, 1, 1), (1, 1, 2.2)) if kind != 'ice' else ((0, 0, .8), (1, -1, 0), (2, -2, .8)):
            f.at[(y + dy) % 16][(x + dx) % 16] = ('rgb', rock_colour(kind, v - by))
    return f


def set_in(f, places, shapes, ramp, v=3):
    """Lumps set in the rock: dark rock at their lower right, a light edge on themselves at the upper left."""
    def dim(x, y, by):
        x, y = x % 16, y % 16
        if f.at[y][x][0] == 'rgb':
            f.at[y][x] = ('rgb', tuple(round(c * by) for c in f.at[y][x][1]))

    for n, (ox, oy, k) in enumerate(places):
        shape = [(x, y, c) for y, row in enumerate(shapes[k].split()) for x, c in enumerate(row) if c != '.']
        solid = {(x, y) for x, y, _ in shape}
        for x, y, _ in shape:
            for dx, dy, by in ((1, 0, .7), (0, 1, .62), (1, 1, .62), (-1, 0, .84), (0, -1, .84)):
                if (x + dx, y + dy) not in solid:
                    dim(ox + x + dx, oy + y + dy, by)
        for x, y, c in shape:
            f.at[(oy + y) % 16][(ox + x) % 16] = (ramp, v + {'a': 2, 'b': 1, 'c': 0, 'd': -1, 'e': -2}[c])
    return f


LUMPS = ('.ab. abcd bccd .dd.', 'ab. bcd .de', 'abc bcd', 'ab bd')
SHARDS = ('..ab .abc abcd bcde .de.', '.ab abc bcd cd.', 'ab bc cd', 'ab cd')
NUGGETS = ('.ab. abbc bccd', 'ab. bcd .cd', 'ab bd', 'a. bd')
SPECKS = ('.a. abc .c.', 'ab bd', 'a d', 'ab')
SPREAD = ((1, 1, 0), (9, 0, 1), (6, 5, 2), (12, 5, 0), (1, 8, 1), (8, 9, 0), (4, 12, 2), (13, 11, 1), (6, 1, 3), (3, 6, 3), (12, 14, 3))
LOOSE = ((2, 2, 0), (10, 1, 1), (13, 5, 2), (6, 6, 1), (1, 9, 1), (10, 9, 0), (5, 12, 0), (14, 13, 2), (7, 1, 3), (3, 6, 3), (8, 14, 3))
ORES = {
    'coal': ('carbon', LUMPS, 'andesite', 1.3, LOOSE), 'copper': ('silicate', LUMPS, 'copper', 3.2, LOOSE), 'gold': ('metallic', NUGGETS, 'gold', 3.2, LOOSE),
    'iron': ('metallic', LUMPS, 'leather', 3.4, LOOSE), 'lead': ('carbon', LUMPS, 'steelblue', 2.6, LOOSE), 'lithium': ('ice', SHARDS, 'pink', 3, LOOSE),
    'nickel': ('metallic', SPECKS, 'lime', 3, SPREAD), 'platinum': ('metallic', NUGGETS, 'sky', 4, SPREAD), 'quartz': ('metallic', SHARDS, 'white', 3.6, SPREAD),
    'redstone': ('metallic', SPECKS, 'red', 3, SPREAD), 'void_alloy': ('metallic', SHARDS, 'violet', 2.7, LOOSE), 'zinc': ('silicate', NUGGETS, 'teal', 4, LOOSE),
}


@face(*('asteroid_%s_ore' % k for k in ORES))
def ore(name):
    of, shapes, ramp, v, places = ORES[name[9:-4]]
    f = set_in(rock(name, of), places, shapes, ramp, v)
    if name == 'asteroid_copper_ore':  # its green, which is what shows on the red rock
        for x, y in texels(ALL):
            at, c = f.at[y][x]
            if at == ramp and (c <= 3 and chance(name, x, y) < .85):
                f.at[y][x] = ('teal', c + 1.4)
    if name in ('asteroid_redstone_ore', 'asteroid_void_alloy_ore'):
        for x, y, _ in places[:8]:
            f.glow(x + 1, y + 1, 3, ramp, .3, 3)
    return f


GEMS = {'silicate': ('canvas', 4), 'ice': ('sky', 3.4), 'carbon': ('violet', 3), 'metallic': ('silver', 4)}  # each near its dust kind's colour (CrystalTintTest)


@face(*('rich_asteroid_' + k for k in GEMS))
def rich(name):
    k = name[14:]
    f = set_in(rock(name, k), ((0, 0, 0), (8, 1, 0), (4, 5, 1), (12, 6, 0), (0, 9, 1), (7, 10, 0), (3, 13, 2), (13, 13, 1), (5, 1, 2), (10, 7, 3)), SHARDS, *GEMS[k])
    for x, y in ((2, 2), (10, 3), (9, 12)):
        f.glow(x, y, 5, GEMS[k][0], .3, 4)
    return f


@face(*('crystal_' + k for k in GEMS))
def crystal(name):
    ramp, v = GEMS[name[8:]]
    v -= .4
    f = Face(name)
    for x0, top, wide in ((3, 9, 3), (11, 9, 3), (7, 2, 3), (1, 13, 1), (15, 12, 1)):
        for y in range(top, 16):
            w = 1 if y < top + 2 or wide == 1 else 3
            for k in range(w):
                f.put(x0 + k + (wide == 3 and w == 1), y, ramp, v + ((1.4, .1, -1.3)[k] if w == 3 else 1) + (.8 if y == top else 0) - (y - top) * .05)
        for y in range(top + 4, 15, 4):
            f.light(x0 + 1, y, 1)
            f.light(x0 + 2, y + 1, .8)
    for x, y, d in ((5, 7, 0), (5, 8, 1), (10, 12, 0)):  # chips on the tall one's sides
        f.put(x + (1 if x == 5 else 0), y, ramp, v + 1 - d)
    return f


@face('dense_core')
def dense(name):
    f = Face(name, 'void', 3.4, 1.1)
    f.line(((0, 6), (3, 5), (6, 8), (9, 7), (12, 10), (15, 9)), 'violet', 3)
    f.line(((6, 8), (5, 12), (7, 15)), 'violet', 2)
    f.line(((9, 7), (10, 3), (8, 0)), 'violet', 2)
    for x, y in ((6, 8), (9, 7), (3, 5), (12, 10)):
        f.put(x, y, 'violet', 4.4)
    for x, y in texels(ALL):
        if f.at[y][x][0] == 'void' and f.at[y - 1][x] and f.at[y - 1][x][0] == 'violet':
            f.light(x, y, -1.4)
    f.glow(7.5, 7.5, 8, 'violet', .3, 2)
    return f


# Yards, tugs and launchers

@face('repair_bay')
def repair_bay(name):
    f = casing(name, 'andesite', 3, 'copper', 2.2)
    f.sprite('''
        .kkk..kkk.
        kaak..kbbk
        kabk..kbck
        kabbkkbbck
        .kabbbbck.
        ..kkabkk..
        ...kabk...
        ...kabk...
        ...kabk...
        ...kbck...
        ....kk....''', {'k': ('iron', 1), 'a': ('metallic', 4.6), 'b': ('metallic', 3.4), 'c': ('metallic', 2)}, 3, 2)
    f.put(12, 12, 'green', 4.6)
    f.glow(12, 12, 2.5, 'green', .4, 3)
    return f


@face('repair_bay_frame')
def repair_frame(name):
    f = Face(name, 'iron', 1.2, .2)
    for k in range(2, 14):
        for x, y, v in ((k, k, 2.8), (k + 1, k, 3.4), (15 - k, k, 2.4), (14 - k, k, 3.2)):
            f.put(x, y, 'copper', v)
            f.light(x, y + 1, 0)
    for x, y in texels(ALL):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            up = (x < 2 or y < 2) and not (x > 13 or y > 13)
            f.put(x, y, 'copper', (3.9 if up else 1.6) if edge == 0 else (2.4 if up else 3.2))
    f.bolts(CORNERS)
    f.plate((6, 6, 9, 9), 'andesite', 3)
    return f


@face('asteroid_tug_face')
def tug(name):
    f = casing(name, 'andesite', 3, 'iron', 1.4)
    f.ring(7.5, 7.5, 4.4, 6, 'rust', 3.6)
    f.shade_round(7.5, 7.5, 6)
    f.disc(7.5, 7.5, 4.4, 'iron', .6, -.4)
    for box in ((6, 2, 9, 5), (6, 10, 9, 13), (2, 6, 5, 9), (10, 6, 13, 9)):  # the jaws
        f.plate(box, 'yellow', 3)
    for x, y in ((7, 5), (8, 10), (5, 8), (10, 7)):
        f.put(x, y, 'iron', 4.4)
    return f


@face('asteroid_tug_side')
def tug_side(name):
    f = casing(name, 'andesite', 3, 'rust', 2.8)
    for x in range(16):
        for y in range(6, 10):
            on = (x + y) % 6 < 3
            f.put(x, y, 'yellow' if on else 'black', (3.6 if on else 2) - (y - 6) * .3)
        f.light(x, 10, -.7)
    return f


@face('asteroid_tug_back')
def tug_back(name):
    f = slab_plate(name, 'andesite', 2.7, 'brass', ((3, 3), (12, 3), (3, 12), (12, 12)))
    f.sunk((5, 5, 10, 10), 'rust', 2.6)
    return f


@face('kinetic_drive_base_side')
def drive_side(name):
    f = casing(name)
    f.disc(7.5, 7.5, 5, 'iron', 1)
    for x, y in texels(ALL):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        tooth = (math.atan2(dy, dx) / (2 * math.pi) * 8 + .25) % 1 < .5
        if d <= (4.9 if tooth else 3.8):
            f.put(x, y, 'brass', 3.1 - 1.2 * (dx + dy) / 6.5)
    f.shade_round(7.5, 7.5, 4.6)
    f.disc(7.5, 7.5, 1.6, 'iron', 1.2, .6)
    return f


@face('kinetic_drive_base_end')
def drive_end(name):
    f = casing(name)
    f.ring(7.5, 7.5, 2.8, 4.3, 'brass', 3)
    f.shade_round(7.5, 7.5, 4.2)
    f.disc(7.5, 7.5, 2.8, 'iron', .7, -.3)
    f.plate((7, 7, 8, 8), 'andesite', 3.4, .1, .6, 0)
    return f


@face('launch_controller_front')
def controller(name):
    f = casing(name)
    f.sunk((3, 3, 12, 7), 'glass', 1)
    f.line(((4, 6), (6, 5), (8, 4), (11, 4)), 'cyan', 3)
    for x in range(4, 12, 2):
        f.put(x, 6, 'cyan', 1)
    f.disc(10.5, 10.5, 2.3, 'brass', 3)
    f.disc(10.5, 10.5, 1.4, 'red', 3.4)
    for x, y, ramp in ((4, 9, 'green'), (6, 9, 'gold'), (4, 11, 'metallic'), (6, 11, 'metallic')):
        f.put(x, y, ramp, 4)
        f.light(x, y + 1, -1)
    f.glow_line((4, 4, 11, 6), 2, 'cyan', .2, 3)
    return f


@face('launch_controller_side')
def controller_side(name):
    f = casing(name)
    f.bar((3, 6, 12, 8), 'iron', 3.2)
    for x in (3, 7, 11):
        f.plate((x, 5, x + 1, 9), 'brass', 3, .1, .7)
    return f


@face('launch_controller_top')
def controller_top(name):
    f = casing(name)
    f.slots((4, 4, 11, 12), step=3)
    return f


@face('magnetic_barrel_nozzle')
def nozzle(name):
    f = slab_plate(name, 'andesite', 2.8)
    f.ring(7.5, 7.5, 5.4, 6.8, 'copper', 3)
    f.shade_round(7.5, 7.5, 6.7)
    f.ring(7.5, 7.5, 4.2, 5.4, 'iron', 1.6)
    f.ring(7.5, 7.5, 3, 4.2, 'copper', 2.4)
    f.disc(7.5, 7.5, 3, 'iron', .3, -.3)
    f.put(9, 9, 'cyan', 1)
    return f


@face('payload_chamber')
def payload(name):
    f = casing(name)
    for y in (2, 12):
        f.bar((2, y, 13, y + 1), 'copper', 3.3)
    f.plate((4, 5, 11, 10), 'iron', 3.6)
    f.sunk((5, 6, 10, 9), 'iron', 2.2)
    f.plate((9, 7, 10, 8), 'brass', 3.6, .1, .6, 0)
    f.put(5, 6, 'cyan', 3)
    return f


# Panels and dishes: a slab's side uses the lower half of its face

@face('solar_panel_top')
def solar(name):
    f = Face(name, 'andesite', 3.4, .2)
    f.raised()
    for i in range(3):
        for j in range(3):
            x0, y0 = 1 + i * 5, 1 + j * 5
            for x, y in texels((x0, y0, x0 + 3, y0 + 3)):
                k = x - x0 + y - y0
                f.put(x, y, 'cell', 2.2 + (.9 if k == 2 else 0) + (.4 if k < 2 else 0) - .35 * ((i + j) % 2) - (.4 if k > 4 else 0))
            f.put(x0, y0, 'cell', 4.4)
    return f


@face('solar_panel_side', 'swarm_dish_side')
def panel_side(name):
    f = Face(name, 'andesite', 2.8)
    for top in (0, 8):
        f.raised((0, top, 15, top + 7))
        for x in range(1, 15):
            if name == 'swarm_dish_side':
                f.put(x, top + 3, 'gold', 3.2)
                f.light(x, top + 4, -.9)
            else:
                f.put(x, top + 3, 'iron', 1.8)
                f.light(x, top + 4, .6)
        f.bolts(((2, top + 5), (13, top + 5)))
    return f


@face('solar_panel_bottom', 'swarm_dish_bottom')
def panel_bottom(name):
    f = slab_plate(name, 'andesite', 2.6)
    f.sunk((4, 4, 11, 11), 'andesite', 2)
    if name == 'swarm_dish_bottom':
        f.bolts(((7, 2), (8, 13), (2, 8), (13, 7)))
    return f


@face('swarm_dish_top')
def dish(name):
    f = slab_plate(name, 'andesite', 2.8)
    f.ring(7.5, 7.5, 5.8, 7, 'metallic', 3.4)
    f.disc(7.5, 7.5, 5.8, 'metallic', 2.6, -1.4)  # hollow: dark where the light comes from
    f.ring(7.5, 7.5, 3.2, 3.9, 'metallic', 2, -.8)
    f.disc(7.5, 7.5, 1.6, 'gold', 3.8)
    f.glow(7.5, 7.5, 4.5, 'gold', .35, 4)
    return f


# Ground, dust and cracks

@face('helm_particle')
def helm(name):
    return Face(name, 'moss', 2.6, 1.1)


@face('ashen_slag')
def slag(name):
    f = Face(name, 'slag', 2.8, 1.5)
    f = set_in(as_rgb(f), LOOSE[:9], LUMPS, 'slag', 3.4)
    for x, y in ((4, 9), (12, 3), (9, 13)):
        f.put(x, y, 'ember', 1.8)
    return f


def as_rgb(f):
    """The face with its colours settled, so `set_in` can shade it as it shades rock."""
    g = Face(f.name)
    for y, row in enumerate(f.rows()):
        for x, p in enumerate(row):
            g.at[y][x] = ('rgb', p[:3])
    return g


CRACKS = {
    'wear_crack_1': '''
        ................ ................ ................ ..12............ ..2112.......... ...2212......... .....212........ ......12........
        ......212....... .......2........ ................ ................ ................ ................ ................ ................''',
    'wear_crack_2': '''
        ................ ................ ................ ..12......12.... ..2112...12..... ...2212112...... .....2122....... ......12........
        ......212....... .......2112..... ........2212.... ..........2..... ...........12... ...........2112. ...........122.. ...........2....''',
    'wear_crack_3': '''
        ................ .............12. .12........112.. .212......122... ..2112...12.12.. ...2212112..2112 .....2122....22. ......12........
        ..112.212....112 ..2211221121122. ....22..12122... .......12.2..... .....112...12... ....122....212.. ...12.......212. ...2.........212''',
}


@face(*CRACKS)
def crack(name):
    f = Face(name)
    for y, row in enumerate(CRACKS[name].split()):
        for x, c in enumerate(row):
            if c != '.':
                f.put(x, y, 'iron', .6 if c == '1' else 1.2)
                f.alpha[x, y] = 255 if c == '1' else 160
    return f


# Earth

@face('portal_frame')
def portal_frame(name):
    f = casing(name, 'andesite', 3, 'andesite', 2.2)
    for x, y in texels((3, 3, 12, 12)):
        if x in (3, 12) or y in (3, 12):
            f.put(x, y, 'brass', 3.9 if x == 3 or y == 3 else 2.4)
    f.sunk((4, 4, 11, 11), 'sky', 1.8, .3)
    for x, y in texels((4, 4, 11, 11)):
        if (x + y) % 6 in (0, 1):
            f.light(x, y, 1.6)
    f.glow(7.5, 7.5, 8, 'sky', .25, 4)
    return f


@face('atmospheric_portal')
def portal(name):
    f = Face(name)
    for x, y in texels(ALL):
        wave = math.sin((x + 2.2 * math.sin(y * math.pi / 8)) * math.pi / 4) + .7 * math.sin((y - x) * math.pi / 8)
        f.put(x, y, 'sky', 2.2 + wave * .9)
        f.alpha[x, y] = 130 + round(wave) * 10
    return f


@face('terraforming_spire')
def spire(name):
    f = casing(name, 'brass', 3, 'andesite', 2.1, 'brass')
    f.bolts(CORNERS, 'brass', 5)
    for x in (3, 12):
        f.bar((x, 2, x, 13), 'copper', 3)
    f.plate((5, 4, 10, 11), 'brass', 3)
    f.sunk((6, 5, 9, 10), 'green', 3.4, .1, .4)
    for x, y in texels((7, 6, 8, 9)):
        f.put(x, y, 'green', 5)
    f.glow(7.5, 7.5, 9, 'green', .45, 4)
    return f


# What shines on a window's glass: the sum of x and y of each slanting streak on a sheet of 4 x 4 blocks, and where along x it is there.
STREAKS = ((13, (3, 11), (22, 33), (44, 57)), (16, (6, 11), (27, 34), (50, 56)), (45, (0, 8), (14, 25), (36, 46)), (48, (18, 26), (40, 45), (58, 63)))


def glass_sheets():
    """The glass of the windows, each a sheet of 4 x 4 blocks that repeats, so a wide window is one pane: clear, and white to be tinted with a dye."""
    clear = [[(0, 0, 0, 0)] * 64 for _ in range(64)]
    tinted = [[(236, 240, 244, 118)] * 64 for _ in range(64)]
    for total, *runs in STREAKS:
        for a, b in runs:
            for x in range(a, b + 1):
                y = (total - x) % 64
                clear[y][x] = colour('sky', 3.4 if x in (a, b) else 4) + (200,)
                tinted[y][x] = (255, 255, 255, 150 if x in (a, b) else 178)
    return {'viewport_glass_sheet': clear, 'viewport_tinted_sheet': tinted}


def pictures():
    out = {name: make(name).rows() for name, make in FACES.items()}
    out.update(glass_sheets())
    out['wreck_nav_light'] += nav('wreck_nav_light', True).rows()  # its second frame
    out['nav_light_flash'] += nav_lens('nav_light_flash', True).rows()  # dark, then lit
    for at in (1, 2, 3):
        out['alarm_light_on'] += alarm_glass('alarm_light_on', at).rows()  # the beam goes round
    return out


def sheet(pics, path, scale=5, across=16):
    names, gap = list(pics), (58, 60, 68, 255)
    lines = [names[i:i + across] for i in range(0, len(names), across)]
    out = []
    for line in lines:
        for y in range(17):
            row = []
            for n in line + [None] * (across - len(line)):
                px = [gap] * 16 if n is None or y == 16 else [p if p[3] else gap for p in pics[n][y][:16]]
                row += [p for p in px + [gap] for _ in range(scale)]
            out += [row] * scale
    with open(path, 'wb') as f:
        f.write(png_write(out))
    for i, line in enumerate(lines):
        print(i + 1, ' '.join(line))


def write(pics, folder, check, what, script):
    stale = []
    for name, px in pics.items():
        path = os.path.join(folder, name + '.png')
        if check:
            try:
                same = png_read(open(path, 'rb').read()) == px
            except (OSError, ValueError):
                same = False
            if not same:
                stale.append(name)
        else:
            with open(path, 'wb') as f:
                f.write(png_write(px))
    if stale:
        print('not what %s makes: %s; run it' % (script, ', '.join(stale)))
        return 1
    print('%d %s %s' % (len(pics), what, 'checked' if check else 'written'))
    return 0


def main(args):
    pics = pictures()
    if args[:1] == ['--sheet']:
        sheet(pics, args[1])
        return 0
    return write(pics, BLOCKS, args[:1] == ['--check'], 'block faces', 'tools/art/faces/make_faces.py')


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
