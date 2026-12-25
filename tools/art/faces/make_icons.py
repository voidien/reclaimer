#!/usr/bin/env python3
"""Draws the item icons in code: those that waited for an art run, and those an art service had made (the owner's answers of 2026-12-22: art by code
first, icons too).

    python3 tools/art/faces/make_icons.py            # writes the icons
    python3 tools/art/faces/make_icons.py --check    # says whether the files are what this makes (exit 1 if not)
    python3 tools/art/faces/make_icons.py --sheet OUT.png   # one picture of them all, five times their size, to look at

A small function an icon, with the paint box of `paint.py` on an empty picture; `outline` then draws the dark line round it, so a thing stays
a texel clear of the edge. Change an icon here, never the picture.
"""
import math
import os
import sys

from make_faces import sheet, write
from paint import ALL, Face, TEXTURES, chance, texels

ITEMS = os.path.join(TEXTURES, 'item')
HUD = os.path.join(TEXTURES, 'gui/sprites/hud')
ICONS = {}


def icon(*names):
    def keep(make):
        for n in names:
            ICONS[n] = make
        return make
    return keep


class Icon(Face):
    def tool(self, *parts):
        """A tool held up to the right: parts (from, to, half its width, ramp, step) along it, 0 at the lower left and 15 at the upper right."""
        for a0, a1, w, ramp, v in parts:
            for x, y in texels(ALL):
                along, across = (x - y + 15) / 2, (x + y - 15) / 2
                if a0 <= along < a1 and abs(across) <= w:
                    t = (across + w + .5) / (2 * w + 1)
                    self.put(x, y, ramp, v + 1.2 * (1 - 2.3 * abs(t - .3)) - (.5 if along + .5 >= a1 or along < a0 + .5 else 0))
        return self

    def outline(self, ramp='iron', v=.7):
        for x, y in texels(ALL):
            if self.at[y][x] is None and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and self.at[y + dy][x + dx] and self.at[y + dy][x + dx][0] != 'line'
                                             for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                self.at[y][x] = ('line', (ramp, v))
        for x, y in texels(ALL):
            if self.at[y][x] and self.at[y][x][0] == 'line':
                self.at[y][x] = self.at[y][x][1]
        return self

    def spark(self, x, y, ramp='cyan', v=5):
        """A loose light: no outline round it, so it is put on after the outline."""
        self.put(x, y, ramp, v)
        return self


# Slates, cards and chips

@icon('planetary_grid')
def planetary_grid(name):
    f = Icon(name)
    f.plate((1, 1, 14, 14), 'andesite', 3, by=.8)
    for i in range(4):
        for j in range(4):
            x, y = 2 + i * 3, 2 + j * 3
            green = (i, j) in ((0, 0), (0, 1), (1, 1), (0, 2), (2, 3), (1, 0))
            f.fill((x, y, x + 2, y + 2), 'iron', 1, .1)
            f.fill((x, y, x + 1, y + 1), 'green' if green else 'leather', 3 if green else 2.4, .3)
            f.put(x, y, 'green' if green else 'leather', 4 if green else 3.4)
    return f.outline()


@icon('sensor_card', 'feed_card')
def card(name):
    f = Icon(name)
    f.plate((1, 3, 14, 12), 'iron', 3.4, by=.8)
    for x in range(3, 13):
        f.put(x, 11, 'gold', 3.4 if x % 2 else 2)
        f.put(x, 10, 'gold', 4 if x % 2 else 2.4)
    if name == 'sensor_card':
        f.line(((3, 7), (5, 5), (8, 5), (9, 7), (12, 7)), 'cyan', 2.4)
        for x, y in ((3, 7), (8, 5), (12, 7)):
            f.put(x, y, 'cyan', 4.6)
    else:
        f.ring(7.5, 6.5, 1.6, 2.9, 'metallic', 3)
        f.disc(7.5, 6.5, 1.6, 'glass', 1.4, -1)
        f.put(7, 6, 'cyan', 4)
        f.put(12, 5, 'red', 4)
    return f.outline()


@icon('signal_mapper')
def mapper(name):
    f = Icon(name)
    f.plate((1, 2, 14, 13), 'brass', 3, by=.9)
    f.sunk((3, 4, 12, 11), 'glass', .8, .1)
    for x, y in texels((3, 4, 12, 11)):
        if x % 3 == 2 or y % 3 == 0:
            f.put(x, y, 'cyan', .9)
    for x, y in ((5, 6), (10, 5), (8, 9)):
        f.put(x, y, 'cyan', 5)
        f.put(x + 1, y, 'cyan', 2.4)
        f.put(x, y + 1, 'cyan', 2.4)
    return f.outline()


@icon('circuit')
def circuit(name):
    f = Icon(name)
    f.plate((1, 2, 14, 13), 'green', 1.9, by=.7)
    for path in (((3, 4), (3, 11), (6, 11)), ((12, 4), (12, 11), (9, 11)), ((5, 3), (10, 3))):
        f.line(path, 'gold', 3.4)
    for x, y in ((3, 4), (12, 4), (5, 3), (10, 3)):
        f.put(x, y, 'gold', 4.6)
    f.plate((5, 5, 10, 9), 'iron', 2.6, by=.8)
    for x in (5, 7, 9):
        f.put(x, 10, 'metallic', 4)
        f.put(x, 4, 'metallic', 4)
    f.put(6, 6, 'metallic', 4)
    return f.outline()


@icon('cortex', 'hud_link', 'hud_link_mk2')
def chip(name):
    board, core = {'cortex': ('green', 'cyan'), 'hud_link': ('steelblue', 'cyan'), 'hud_link_mk2': ('plum', 'pink')}[name]
    f = Icon(name)
    for k in (4, 7, 10):  # its pins
        for x, y, v in ((k, 1, 4), (k, 2, 3), (k + 1, 13, 2.6), (k + 1, 14, 2), (1, k, 4), (2, k, 3), (13, k + 1, 2.6), (14, k + 1, 2)):
            f.put(x, y, 'metallic', v)
    f.plate((3, 3, 12, 12), board, 2, by=.8)
    f.sunk((5, 5, 10, 10), 'iron', 1.2, .1)
    f.fill((6, 6, 9, 9), core, 3, 0)
    f.fill((7, 7, 8, 8), core, 5, 0)
    f.put(6, 6, core, 4.4)
    if name != 'cortex':  # the visor bar
        for x in range(3, 13):
            f.put(x, 3, 'cyan' if name == 'hud_link' else 'pink', 4.4 if x % 9 else 3)
            if name == 'hud_link_mk2':
                f.put(x, 4, 'pink', 2.4)
    return f.outline()


# Cores

def rays(f, n, r0, r1, ramp, v, turn=0., wide=.34):
    """Vanes or teeth round the middle."""
    for x, y in texels(ALL):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        t = ((math.atan2(dy, dx) / (2 * math.pi) + turn) * n) % 1
        if r0 < d <= r1 and min(t, 1 - t) < wide:
            f.put(x, y, ramp, v - .8 * (dx + dy) / (1.4 * d) + (.8 if d > r1 - 1 else 0))


@icon('solar_core_mk1', 'solar_core_mk2', 'solar_core_mk3', 'solar_core_mk4')
def solar(name):
    mk = int(name[-1])
    f = Icon(name)
    n, r1 = {1: (4, 6.2), 2: (8, 6.6), 3: (8, 6.9), 4: (12, 7.1)}[mk]
    rays(f, n, 3.5, r1, 'cell', 3.2, 0 if mk != 1 else .125, .3 if mk < 4 else .28)
    if mk > 1:
        rays(f, n, 5.2, r1, 'gold' if mk != 3 else 'metallic', 3.4, .5 / n, .16)
    f.ring(7.5, 7.5, 2.4, 4.6, {1: 'gold', 2: 'gold', 3: 'metallic', 4: 'iron'}[mk], {1: 2.8, 2: 3, 3: 3, 4: 3.6}[mk])
    if mk > 2:
        f.ring(7.5, 7.5, 2.4, 3.3, 'gold', 3)
    f.disc(7.5, 7.5, 2.4, 'gold', {1: 4, 2: 4.4, 3: 4.8, 4: 5}[mk], .3)
    f.fill((7, 7, 8, 8), 'gold' if mk < 4 else 'white', 5, 0)
    f.outline()
    f.glow(7.5, 7.5, 5, 'gold', .1 * mk, 5)
    return f


@icon('core_mk3', 'core_mk4')
def core(name):
    dark = name.endswith('4')
    f = Icon(name)
    rays(f, 8, 4.5, 7, 'brass' if not dark else 'andesite', 3, 0, .24)
    if dark:
        rays(f, 8, 5, 6.6, 'cyan', 3, .0625, .12)
    f.ring(7.5, 7.5, 3.6, 5.8, 'metallic' if not dark else 'iron', 3 if not dark else 3.4)
    f.ring(7.5, 7.5, 2.8, 3.8, 'copper' if not dark else 'cyan', 2.8 if not dark else 2.2)
    f.disc(7.5, 7.5, 2.8, 'cyan', 3.6, .8)
    f.fill((7, 7, 8, 8), 'cyan', 5, 0)
    f.put(6, 6, 'cyan', 5)
    f.outline()
    f.glow(7.5, 7.5, 6, 'cyan', .3 if not dark else .45, 4)
    return f


@icon('core_mk1', 'core_mk2')
def first_core(name):
    """As their models: one worn gear with bars over the eye, then a steel gear with a brass one on it."""
    worn = name.endswith('1')
    f = Icon(name)
    rays(f, 8, 4.5, 6.9 if worn else 7, 'iron' if worn else 'andesite', 3.6 if worn else 3, 0, .24)
    f.ring(7.5, 7.5, 3.4, 5.7, 'iron' if worn else 'andesite', 3.4 if worn else 2.8)
    f.ring(7.5, 7.5, 2.8, 3.9, 'andesite' if worn else 'brass', 3.2)
    if not worn:
        rays(f, 8, 3.7, 4.9, 'brass', 3, .0625, .24)
    f.disc(7.5, 7.5, 2.8, 'cyan', 3 if worn else 3.6, .8)
    if worn:
        for x, y in ((3, 4), (4, 3), (12, 10), (11, 11), (12, 11), (7, 1), (2, 9)):
            if f.at[y][x]:
                f.put(x, y, 'rust', 2.8)
        for y in range(5, 11):
            f.put(6, y, 'iron', 1.6)
            f.put(9, y, 'iron', 1.2)
    else:
        f.fill((7, 7, 8, 8), 'cyan', 5, 0)
    f.outline()
    f.glow(7.5, 7.5, 5, 'cyan', .18 if worn else .25, 4)
    return f


@icon('data_core')
def data_core(name):
    f = Icon(name)
    f.plate((3, 3, 12, 12), 'glass', 1.6, by=1)
    f.sprite('..cb.. .cba.. cbaab. .baaab ..baa. ...b..', {'a': ('cyan', 4), 'b': ('cyan', 2), 'c': ('cyan', 1)}, 5, 5)
    for x0, y0 in ((2, 2), (11, 2), (2, 11), (11, 11)):
        f.plate((x0, y0, x0 + 2, y0 + 2), 'andesite', 3, by=.8)
    for k in range(5, 11):
        for x, y, v in ((k, 2, 3.6), (k, 13, 1.8), (2, k, 3.4), (13, k, 1.8)):
            f.put(x, y, 'andesite', v)
    f.put(12, 3, 'rust', 3)
    f.put(3, 12, 'rust', 2.4)
    f.outline()
    f.glow(7.5, 7.5, 6, 'cyan', .3, 3)
    return f


@icon('data_shard')
def data_shard(name):
    f = Icon(name)
    f.sprite('''
        ..........a...
        .........aab..
        ........aabb..
        .......acbbd..
        ......acbbbd..
        .....accbbd...
        ....accbbbd...
        ...accbbbdd...
        ...acbbbbd....
        ..accbbbdd....
        ..acbbbdd.....
        ..abbbdd......
        ...bddd.......
        ....d.........''', {'a': ('cyan', 3.6), 'b': ('void', 4), 'c': ('steelblue', 2.4), 'd': ('void', 2)}, 1, 1)
    f.put(8, 7, 'cyan', 3)
    f.put(7, 10, 'cyan', 2)
    return f.outline()


@icon('minds_eye')
def eye(name):
    f = Icon(name)
    f.ring(7.5, 7.5, 4.8, 6.6, 'brass', 3)
    f.disc(7.5, 7.5, 4.8, 'iron', 1, -1)
    f.ring(7.5, 7.5, 2.4, 3.2, 'iron', 2.6, -.6)
    f.fill((7, 7, 8, 8), 'cyan', 3.4, 0)
    f.put(5, 5, 'sky', 4)
    f.put(6, 4, 'sky', 3)
    f.outline()
    f.glow(7.5, 7.5, 3.6, 'cyan', .5, 2)
    return f


# Canisters and boxes standing up

def canister(f, box, ramp, v=3, cap='brass', bands=()):
    x0, y0, x1, y1 = box
    f.bar(box, ramp, v, 'y')
    for y in (y0, y1):
        f.bar((x0, y, x1, y), cap, 3.2 if y == y0 else 2.4, 'y')
    f.bar((x0 + 2, y0 - 1, x1 - 2, y0 - 1), cap, 3.4, 'y')
    for y, band, step in bands:
        f.bar((x0, y, x1, y), band, step, 'y')
    return f


@icon('dust_compressor_mk1', 'dust_compressor_mk2', 'dust_compressor_mk3')
def compressor(name):
    mk = int(name[-1])
    f = Icon(name)
    box = {1: (3, 5, 12, 13), 2: (3, 3, 12, 13), 3: (2, 2, 13, 13)}[mk]
    bands = {1: ((9, 'brass', 3.4),), 2: ((5, 'brass', 3.6), (11, 'brass', 3.6)), 3: ((4, 'cyan', 3), (7, 'cyan', 3), (10, 'cyan', 3))}[mk]
    canister(f, box, {1: 'andesite', 2: 'metallic', 3: 'iron'}[mk], {1: 2.8, 2: 2.6, 3: 3}[mk], 'brass' if mk < 3 else 'andesite', bands)
    if mk == 2:  # the gauge
        f.ring(7.5, 7.5, 1.3, 2.4, 'brass', 3)
        f.disc(7.5, 7.5, 1.3, 'white', 4, 0)
        f.put(8, 7, 'red', 3)
    f.outline()
    if mk == 3:
        f.glow_line((2, 4, 13, 10), 1, 'cyan', .2, 3)
    return f


@icon('storage_mk1')
def barrel(name):
    f = Icon(name)
    f.bar((6, 1, 9, 1), 'copper', 3.2, 'y')
    f.bar((4, 2, 11, 2), 'iron', 3.4, 'y')
    f.bar((3, 3, 12, 13), 'andesite', 2.8, 'y')
    for y in (4, 12):
        f.bar((3, y, 12, y), 'rust', 3, 'y')
    f.sunk((5, 6, 9, 10), 'iron', 2.2)
    f.put(10, 8, 'brass', 4.4)
    f.put(10, 9, 'brass', 3)
    f.put(6, 7, 'cyan', 4)
    f.outline()
    return f


@icon('storage_mk2')
def barrels(name):
    f = Icon(name)
    f.bar((6, 1, 9, 1), 'copper', 3.2, 'y')
    f.bar((2, 2, 13, 3), 'iron', 3.2, 'y')
    for x in (1, 8):
        f.bar((x, 4, x + 6, 13), 'brass', 3, 'y')
        for y in (5, 12):
            f.bar((x, y, x + 6, y), 'copper', 3, 'y')
        f.sunk((x + 2, 7, x + 4, 10), 'iron', 1)
        for y in range(8 if x == 1 else 9, 11):
            f.fill((x + 2, y, x + 4, y), 'cyan', 3.8, 0)
    f.put(7, 6, 'iron', 1)
    f.outline()
    return f


@icon('filter_cartridge')
def cartridge(name):
    f = Icon(name)
    canister(f, (4, 3, 11, 13), 'white', 3, 'andesite')
    for y in range(5, 12):
        for x in range(4, 12):
            f.put(x, y, 'paper', (3.8 if x % 2 else 2.2) - (x - 4) * .12)
    f.bar((4, 9, 11, 10), 'green', 2.6, 'y')
    return f.outline()


@icon('ark_cell')
def ark_cell(name):
    f = Icon(name)
    canister(f, (3, 3, 12, 13), 'white', 2.7, 'andesite', ((6, 'andesite', 2.4), (10, 'andesite', 2.4)))
    f.put(5, 1, 'andesite', 3)
    f.put(10, 1, 'andesite', 3)
    f.put(7, 8, 'green', 5)
    f.put(8, 8, 'green', 3)
    f.stains(4, by=-.9)
    f.put(10, 12, 'rust', 3)
    f.put(11, 5, 'rust', 3)
    return f.outline()


@icon('power_cell')
def power_cell(name):
    f = Icon(name)
    canister(f, (4, 3, 11, 13), 'metallic', 2.5, 'andesite')
    f.bar((4, 6, 11, 10), 'cyan', 3, 'y')
    for y in (8, 10):
        f.bar((4, y, 11, y), 'cyan', 1.8, 'y')
    f.outline()
    f.glow_line((4, 6, 11, 10), 2, 'cyan', .25, 4)
    return f


@icon('shield_cell')
def shield_cell(name):
    f = Icon(name)
    canister(f, (3, 4, 12, 13), 'iron', 3.2, 'andesite')
    f.bar((3, 7, 12, 9), 'sky', 3.6, 'y')
    f.bar((3, 8, 12, 8), 'sky', 4.8, 'y')
    f.outline()
    f.glow_line((3, 8, 12, 8), 3, 'sky', .35, 4)
    return f


@icon('seed_vault')
def seed_vault(name):
    f = Icon(name)
    canister(f, (3, 3, 12, 13), 'metallic', 2.8, 'andesite')
    f.sprite('.ab..ab bbb.bbc .bbbbc. ...c... ...c... ..ccc..', {'a': ('green', 4), 'b': ('green', 3), 'c': ('green', 1.6)}, 4, 5)
    for x, y in ((4, 4), (11, 6), (5, 11), (10, 12), (4, 9)):
        f.put(x, y, 'sky', 5)
    return f.outline()


@icon('cargo_hold')
def cargo_hold(name):
    f = Icon(name)
    f.plate((1, 2, 14, 13), 'andesite', 2.8, .6)
    for x in (4, 7, 10):
        for y in range(3, 13):
            f.light(x, y, -1)
            f.light(x + 1, y, .7)
    for x0, y0 in ((1, 2), (12, 2), (1, 11), (12, 11)):
        f.plate((x0, y0, x0 + 2, y0 + 2), 'rust', 2.8, .8, .6)
    f.plate((6, 6, 9, 9), 'brass', 3, by=.6)
    f.put(7, 8, 'iron', .4)
    f.put(8, 8, 'iron', .4)
    return f.outline()


@icon('uplink_module')
def uplink(name):
    f = Icon(name)
    f.plate((2, 8, 13, 13), 'andesite', 3, by=.8)
    f.sunk((4, 10, 9, 11), 'iron', 1.4, .1)
    f.put(11, 11, 'cyan', 4.6)
    f.plate((7, 6, 8, 7), 'iron', 3.6, by=.3)
    f.sprite('''
        b.........c
        abb.....bcd
        .abbbbbbcd.
        ...bccddd..''', {'a': ('brass', 5), 'b': ('brass', 4), 'c': ('brass', 3), 'd': ('brass', 2)}, 2, 2)
    f.put(7, 2, 'brass', 4)
    f.put(7, 1, 'cyan', 4)
    return f.outline()


@icon('toxic_air_filter')
def air_filter(name):
    f = Icon(name)
    f.plate((2, 3, 13, 12), 'brass', 3, by=.9)
    f.disc(5, 6, 2, 'green', 3, -1)
    f.put(4, 5, 'green', 5)
    f.disc(11, 6, 1.5, 'green', 3, -1)
    f.put(10, 5, 'green', 5)
    f.sunk((4, 9, 11, 12), 'iron', 1, .1)
    for x in (5, 7, 9, 11):
        for y in range(9, 13):
            f.put(x, y, 'andesite', 3.2 - (y - 9) * .3)
    return f.outline()


@icon('tractor_beam')
def tractor(name):
    f = Icon(name)
    f.tool((1, 5, 1.5, 'andesite', 2.8), (4, 8, 2.5, 'brass', 2.8), (8, 9, 3, 'copper', 3), (9, 10, 2.5, 'iron', 2.4), (10, 11, 3, 'copper', 3), (11, 12, 2, 'cyan', 3.6))
    f.outline()
    f.glow(12, 3, 5, 'cyan', .5, 4)
    return f.spark(14, 1).spark(14, 4, v=3).spark(11, 1, v=3)


@icon('rcs_jets')
def jets(name):
    f = Icon(name)
    for x0, y0, sx, sy in ((1, 1, 1, 1), (12, 1, -1, 1), (1, 12, 1, -1), (12, 12, -1, -1)):
        f.plate((x0, y0, x0 + 2, y0 + 2), 'andesite', 3, by=.8)
        f.put(x0 + (0 if sx > 0 else 2), y0 + (0 if sy > 0 else 2), 'ember', 3.6)
        f.put(x0 + 1, y0 + 1, 'iron', 1)
    f.plate((4, 4, 11, 11), 'brass', 3, by=.9)
    f.sunk((6, 6, 9, 9), 'iron', 1.4, .1)
    f.put(7, 7, 'cyan', 4)
    f.put(8, 8, 'cyan', 2)
    return f.outline()


# Plates and sheets

def armour(f, box, ramp, v, rivets):
    x0, y0, x1, y1 = box
    f.plate(box, ramp, v, by=.9)
    f.bolts(((x0 + 1, y0 + 1), (x1 - 1, y0 + 1), (x0 + 1, y1 - 1), (x1 - 1, y1 - 1)), rivets, 4.4)


@icon('hull_plating_mk1')
def plating1(name):
    f = Icon(name)
    f.plate((2, 2, 13, 13), 'brass', 3, by=.9)
    armour(f, (3, 3, 12, 12), 'andesite', 2.8, 'brass')
    return f.outline()


@icon('hull_plating_mk2')
def plating2(name):
    f = Icon(name)
    armour(f, (1, 1, 10, 10), 'andesite', 2.4, 'brass')
    armour(f, (5, 5, 14, 14), 'metallic', 2.6, 'andesite')
    return f.outline()


@icon('hull_plating_mk3')
def plating3(name):
    f = Icon(name)
    f.plate((1, 1, 14, 14), 'iron', 3.4, by=1)
    for k in range(2, 14):
        f.put(k, 5, 'cyan', 2.6)
        f.put(k, 10, 'cyan', 2.6)
        f.light(k, 6, .6)
        f.light(k, 11, .6)
    for y in range(6, 10):
        f.put(7, y, 'cyan', 2)
    f.bolts(((2, 2), (13, 2), (2, 13), (13, 13), (4, 8), (11, 8)), 'andesite', 4.6)
    f.outline()
    f.glow_line((2, 5, 13, 10), 1, 'cyan', .2, 3)
    return f


@icon('plate')
def plate(name):
    f = Icon(name)
    armour(f, (2, 2, 13, 13), 'metallic', 2.5, 'metallic')
    f.line(((5, 9), (9, 5)), 'metallic', 3.6)
    f.line(((6, 10), (10, 6)), 'metallic', 3.2)
    return f.outline()


def leaning(f, ramp, v, thick=1, rows=(3, 12), slant=1):
    """A thin sheet seen at a slant: a leaning square with a lit face and a dark lower edge."""
    y0, y1 = rows
    for y in range(y0, y1 + 1):
        x0 = 1 + (y1 - y) * slant // 3
        for x in range(x0, x0 + 11):
            f.put(x, y, ramp, v + .9 * (1 - (x - x0 + y - y0) / 12))
    for d in range(1, thick + 1):
        for x in range(1, 12):
            f.put(x, y1 + d, ramp, v - 1.6)


@icon('silicon_carbide_coating')
def coating(name):
    f = Icon(name)
    leaning(f, 'moss', 3.4, 1)
    for x, y in texels(ALL):
        if f.at[y][x] and chance(name, x, y) < .3:
            f.light(x, y, -.8 if (x + y) % 2 else .7)
    return f.outline()


@icon('micro_alloy_sheet')
def alloy_sheet(name):
    f = Icon(name)
    for y in range(3, 14):
        bend = round(1.6 * math.sin((y - 3) / 10 * math.pi))
        for x in range(2 + bend, 12 + bend):
            f.put(x, y, 'metallic', 3 + 1.5 * math.sin((x + y) * .75))
    for x in range(10, 14):  # the curled corner
        f.put(x, 3, 'metallic', 5)
        f.put(x, 4, 'metallic', 1.4)
    return f.outline()


@icon('schematic')
def schematic(name):
    f = Icon(name)
    f.plate((3, 3, 12, 12), 'cell', 3, by=.4)
    for y in (5, 7, 9):
        for x in range(4, 12):
            if chance(name, x, y) < .7:
                f.put(x, y, 'sky', 4)
    f.line(((5, 5), (5, 10), (9, 10)), 'sky', 4.6)
    f.bar((1, 1, 14, 3), 'cell', 3.6)
    f.put(1, 2, 'cell', 1)
    f.put(14, 2, 'cell', 1)
    f.bar((2, 12, 13, 14), 'cell', 3)
    for x in (5, 8, 11):  # frayed
        f.at[14][x] = None
    return f.outline()


@icon('wafer_mould')
def mould(name):
    f = Icon(name)
    f.plate((1, 3, 14, 12), 'andesite', 3, by=1)
    f.disc(7.5, 7.5, 3.8, 'iron', 2.8, -1.4)
    f.ring(7.5, 7.5, 3.8, 4.5, 'andesite', 3.8, -.6)
    for x in (2, 13):
        for y in (4, 11):
            f.put(x, y, 'brass', 4)
    for x in range(1, 15):
        f.put(x, 13, 'andesite', 1.2)
    return f.outline()


# Nozzles and drives

def bell(f, rows, ramp, v):
    """A bell seen from the side: (row, its left column) and the same on the right."""
    for y, x0 in rows:
        f.bar((x0, y, 15 - x0, y), ramp, v, 'y')


@icon('afterburner')
def afterburner(name):
    f = Icon(name)
    f.plate((5, 1, 10, 3), 'andesite', 3, by=.7)
    bell(f, ((4, 5), (5, 5), (6, 4), (7, 4), (8, 3), (9, 3), (10, 2), (11, 2)), 'brass', 3)
    f.bar((2, 6, 13, 6), 'brass', 1.6, 'y')
    f.at[6][2] = f.at[6][3] = f.at[6][12] = f.at[6][13] = None
    for x in range(3, 13):
        f.put(x, 12, 'ember', 4.8 - abs(x - 7.5) * .5)
    for x in range(5, 11):
        f.put(x, 13, 'ember', 3.4 - abs(x - 7.5) * .5)
    f.outline()
    f.glow(7.5, 12, 6, 'ember', .4, 4)
    return f


@icon('runaway_thruster')
def runaway(name):
    f = Icon(name)
    f.plate((5, 1, 10, 2), 'iron', 3.6, by=.6)
    bell(f, ((3, 5), (4, 4), (5, 4), (6, 3), (7, 3), (8, 2), (9, 2), (10, 1), (11, 1), (12, 1)), 'andesite', 2)
    f.rusty(8)
    f.line(((5, 5), (6, 7), (5, 9), (7, 11), (6, 12)), 'ember', 3.4)
    for x in range(3, 13):
        f.put(x, 13, 'ember', 3.4 - abs(x - 7.5) * .4)
    f.outline()
    f.glow(6, 11, 6, 'ember', .4, 3)
    return f


@icon('ion_drive')
def ion_drive(name):
    f = Icon(name)
    f.tool((1, 3, 2, 'brass', 3), (3, 9, 2, 'andesite', 3), (9, 10, 2.5, 'brass', 3), (10, 12, 1.5, 'violet', 3.6))
    f.outline()
    f.glow(12, 3, 5, 'violet', .5, 4)
    return f.spark(14, 1, 'violet').spark(13, 1, 'violet', 3.6).spark(14, 2, 'violet', 3.6)


@icon('light_ion_drive')
def light_ion(name):
    f = Icon(name)
    f.disc(9.5, 9, 4.8, 'brass', 2.6)
    f.disc(8, 8, 5, 'brass', 3)
    f.disc(6.5, 7, 5, 'andesite', 3.2)
    f.disc(6.5, 7, 3.8, 'iron', 1, -.8)
    for x, y in texels((3, 4, 10, 10)):
        if x % 2 and y % 2 == 0 and math.hypot(x - 6.5, y - 7) < 3.8:
            f.put(x, y, 'cyan', 4)
    f.outline()
    f.glow(6.5, 7, 5, 'cyan', .25, 3)
    return f


# Tools held up to the right

@icon('portal_igniter')
def igniter(name):
    f = Icon(name)
    f.tool((1, 5, 1, 'leather', 3), (5, 9, 1.5, 'brass', 3), (9, 10, 2, 'brass', 2.6))
    f.ring(11.5, 3.5, 1.3, 3.1, 'sky', 3.6)
    f.outline()
    f.spark(11, 3, 'sky').spark(12, 4, 'sky').spark(12, 3, 'sky').spark(11, 4, 'sky')
    f.glow(11.5, 3.5, 5, 'sky', .4, 5)
    return f


@icon('heavy_salvage_tool')
def salvage(name):
    f = Icon(name)
    f.tool((0, 4, 1, 'iron', 3.4), (4, 10, 2.5, 'rust', 3.2), (6, 7, 3, 'brass', 3), (10, 11, 2, 'andesite', 3))
    for d in (0, 1, 2, 3):  # the two jaws
        f.put(10 + d, 2 + (d == 0) - (d == 3) * 1, 'metallic', 3.6)
        f.put(13 - (d == 0) + (d == 3) * 1, 5 - d + 3 - 3 + (d == 0), 'metallic', 2.6)
    f.outline()
    f.spark(12, 3, 'ember').spark(13, 2, 'ember').spark(12, 2, 'ember', 4)
    f.glow(12.5, 2.5, 5, 'ember', .55, 4)
    return f


@icon('salvage_tool')
def saw(name):
    """The toothed wheel of its model on a copper arm; the Heavy one has jaws and an arc."""
    f = Icon(name)
    f.tool((1.5, 3.5, 1.5, 'andesite', 3), (3, 4.5, 2, 'brass', 3), (4.5, 9, 1, 'copper', 3.2))
    cx, cy = 10.5, 5
    for x, y in texels(ALL):
        dx, dy = x - cx, y - cy
        d, t = math.hypot(dx, dy), (math.atan2(dy, dx) / (2 * math.pi) * 8) % 1
        if d <= 3.7 or (d <= 4.7 and t < .5):
            f.put(x, y, 'metallic' if d > 3.7 else 'ember' if d > 2.9 else 'iron', (3.6 if d > 3.7 else 4 if d > 2.9 else 3.4) - .25 * (dx + dy) / 2)
    f.disc(cx, cy, 1.1, 'brass', 4, .3)
    f.outline()
    f.glow(cx, cy, 5.4, 'ember', .16, 4)
    return f


@icon('cutting_torch')
def torch(name):
    f = Icon(name)
    f.tool((0, 4, 1, 'leather', 3), (4, 9, 1, 'andesite', 3), (4.5, 5.5, 2, 'brass', 3.4), (9, 10.5, 1.5, 'brass', 3))
    f.put(5, 12, 'copper', 3)
    f.put(6, 12, 'copper', 2)
    f.outline()
    for x, y, v in ((11, 4, 3), (12, 4, 3.4), (11, 3, 3.6), (12, 3, 5), (13, 2, 5), (14, 1, 4), (13, 3, 3), (12, 2, 3.4), (14, 2, 2.6), (13, 1, 2.8)):
        f.put(x, y, 'cyan', v)
    f.glow(12.5, 2.5, 4, 'cyan', .3, 4)
    return f


@icon('mining_laser')
def laser(name):
    f = Icon(name)
    f.tool((1, 5, 2, 'brass', 3), (5, 11, 1, 'andesite', 3.2), (7, 8, 1.5, 'brass', 3.4), (9, 10, 1.5, 'brass', 3.4), (11, 12, 1, 'red', 4))
    f.outline()
    f.glow(12, 3, 4, 'red', .5, 4)
    return f.spark(13, 2, 'red').spark(14, 1, 'red', 4)


@icon('ore_prospector')
def prospector(name):
    f = Icon(name)
    f.tool((1, 5, 1.5, 'iron', 3.6), (5, 9, 2, 'brass', 3), (9, 10, 1.5, 'copper', 3), (10, 13, 1, 'teal', 4.4))
    f.outline()
    f.put(12, 2, 'teal', 5)
    f.glow(12, 3, 4, 'teal', .4, 5)
    return f


@icon('repair_arm')
def arm(name):
    f = Icon(name)
    f.plate((1, 12, 7, 14), 'andesite', 3, by=.8)
    for k in range(6):
        for d, v in ((0, 4), (1, 3), (2, 1.8)):
            f.put(3 + d + k // 3, 11 - k, 'brass', v)
    for k in range(7):
        for d, v in ((0, 4), (1, 2.4)):
            f.put(6 + k, 5 - k // 3 + d, 'brass', v)
    f.disc(5, 5, 1.8, 'andesite', 3.2)
    f.put(5, 5, 'iron', 1)
    f.put(13, 4, 'iron', 3)
    f.put(13, 5, 'iron', 2)
    f.put(12, 5, 'metallic', 4)
    f.outline()
    f.spark(13, 7).spark(12, 8, v=4).spark(14, 8, v=4).spark(13, 9, v=3)
    f.glow(13, 7.5, 3.4, 'cyan', .4, 4)
    return f


@icon('relic_scanner')
def relic_scanner(name):
    f = Icon(name)
    f.tool((1, 8, 1, 'iron', 3.6), (2, 3, 1.5, 'andesite', 3))
    f.disc(10.5, 4.5, 3.6, 'andesite', 2.8)
    f.disc(11, 4, 2.6, 'iron', 1.8, -1)
    f.put(12, 3, 'ember', 5)
    f.put(11, 3, 'ember', 3.4)
    f.put(12, 4, 'ember', 3)
    f.outline()
    f.glow(12, 3, 3, 'ember', .3, 4)
    return f


# Masts, dishes and struts

def dish(f, x0, y0, ramp='brass'):
    """A dish turned up to the right, nine texels across."""
    f.sprite('''
        ab.......
        abb......
        .bbc....e
        .bbcc..ee
        ..bccdeec
        ...bccdc.
        ....bbcd.
        ......cdd''', {'a': (ramp, 4.6), 'b': (ramp, 3.4), 'c': (ramp, 2.2), 'd': (ramp, 1.4), 'e': ('metallic', 3.6)}, x0, y0)


@icon('dust_sensor')
def dust_sensor(name):
    f = Icon(name)
    f.plate((4, 6, 13, 14), 'andesite', 3, by=.9)
    f.bar((1, 9, 3, 12), 'copper', 3, 'y')
    f.fill((1, 10, 1, 11), 'iron', .6, 0)
    for x, y in ((6, 5), (6, 4), (11, 5), (11, 4), (12, 3)):  # the feelers
        f.put(x, y, 'iron', 4)
    f.ring(8.5, 10, 2.4, 4, 'brass', 3.2)
    f.disc(8.5, 10, 2.4, 'cyan', 3.4, .8)
    f.fill((8, 10, 9, 10), 'iron', .8, 0)
    for x, y in ((5, 3), (12, 2), (12, 1), (5, 2)):
        f.put(x, y, 'cyan', 4.6)
    f.outline()
    f.glow(8.5, 10, 4, 'cyan', .2, 4)
    return f


@icon('nanite_swarm')
def nanites(name):
    f = Icon(name)
    f.plate((4, 13, 11, 14), 'iron', 3, by=.8)
    f.bar((6, 12, 9, 12), 'andesite', 3, 'y')
    f.sprite('''
        abbbbbbbbc
        .bbbbbbcc.
        ..bbbccc..''', {'a': ('brass', 4.6), 'b': ('brass', 3.4), 'c': ('brass', 2.2)}, 3, 9)
    f.outline()
    for x, y in ((5, 8), (8, 7), (11, 6), (3, 5), (7, 4), (10, 3), (5, 2), (13, 3), (8, 0)):  # specks, silver and lit by turns
        lit = (x + y) % 2
        f.put(x, y, 'cyan' if lit else 'metallic', 5 if lit else 4.4)
        if (x * 3 + y) % 5 < 2:
            f.put(x + 1, y, 'cyan' if lit else 'metallic', 3.4 if lit else 3)
    f.glow(8, 9, 5, 'cyan', .3, 4)
    return f


@icon('storm_scanner')
def storm(name):
    f = Icon(name)
    f.plate((4, 12, 11, 14), 'andesite', 3, by=.8)
    f.bar((6, 9, 9, 11), 'brass', 3, 'y')
    f.sprite('''
        ab..........bc
        abb........bcd
        .abbbbbbbbbcd.
        ..abbbbbbccd..
        ....bbbccd....''', {'a': ('brass', 4.8), 'b': ('brass', 3.4), 'c': ('brass', 2.4), 'd': ('brass', 1.6)}, 1, 5)
    f.outline()
    for x, y, v in ((9, 0, 4), (8, 1, 5), (7, 2, 5), (8, 2, 4), (9, 3, 5), (8, 4, 5), (7, 5, 4), (8, 3, 5)):
        f.put(x, y, 'cyan', v)
    f.glow(8, 3, 4, 'cyan', .3, 4)
    return f


@icon('range_module')
def range_module(name):
    f = Icon(name)
    f.plate((4, 12, 11, 14), 'brass', 2.8, by=.8)
    f.bar((7, 4, 8, 11), 'brass', 3.2, 'y')
    f.bar((5, 8, 10, 8), 'cyan', 3, 'y')
    f.bar((5, 10, 10, 10), 'cyan', 3, 'y')
    f.disc(7.5, 3, 1.3, 'cyan', 4.4, .6)
    f.outline()
    for x, y, v in ((3, 2, 3), (3, 3, 3), (3, 4, 3), (12, 2, 3), (12, 3, 3), (12, 4, 3), (1, 1, 2), (0, 2, 2), (0, 3, 2), (0, 4, 2), (1, 5, 2),
                    (14, 1, 2), (15, 2, 2), (15, 3, 2), (15, 4, 2), (14, 5, 2)):
        f.put(x, y, 'cyan', v)
    return f


@icon('deflector')
def deflector(name):
    f = Icon(name)
    f.plate((5, 11, 10, 14), 'andesite', 2.8, by=.8)
    f.disc(7.5, 6.5, 5.6, 'metallic', 2.4, -1.4)
    f.ring(7.5, 6.5, 4.8, 5.7, 'andesite', 3.4)
    f.ring(7.5, 6.5, 2.4, 3.3, 'cyan', 3.2, .6)
    f.disc(7.5, 6.5, 1.2, 'brass', 3.6)
    f.outline()
    f.glow(7.5, 6.5, 6, 'cyan', .3, 4)
    return f


@icon('landing_module')
def landing(name):
    f = Icon(name)
    f.plate((4, 1, 11, 4), 'andesite', 3, by=.8)
    f.bar((6, 5, 9, 8), 'metallic', 2.8, 'y')
    f.bar((5, 7, 10, 7), 'brass', 3, 'y')
    f.line(((4, 5), (3, 9)), 'iron', 3.6)
    f.line(((11, 5), (12, 9)), 'iron', 2.6)
    f.plate((2, 10, 13, 12), 'brass', 3, by=.9)
    f.slots((6, 2, 9, 3), step=2)
    f.outline()
    for x, v in ((6, 2.6), (7, 4), (8, 4), (9, 2.6)):
        f.put(x, 14, 'ember', v)
    return f


@icon('thruster_mk1')
def thruster1(name):
    f = Icon(name)
    f.plate((4, 1, 11, 2), 'iron', 3, by=.6)
    f.bar((5, 3, 10, 5), 'andesite', 3, 'y')
    f.bar((4, 6, 11, 6), 'iron', 2.4, 'y')
    bell(f, ((7, 5), (8, 5), (9, 4), (10, 4), (11, 3)), 'copper', 3)
    f.bar((12, 2, 12, 5), 'copper', 3)
    f.rusty(6)
    for x in range(5, 11):
        f.put(x, 12, 'cyan', 4.6 - abs(x - 7.5) * .5)
    f.outline()
    f.glow(7.5, 12, 4, 'cyan', .35, 4)
    return f


@icon('thruster_mk2')
def thruster2(name):
    f = Icon(name)
    f.plate((4, 1, 11, 3), 'andesite', 3.2, by=.7)
    f.bar((5, 4, 10, 4), 'copper', 3.4, 'y')
    bell(f, ((5, 4), (6, 4), (7, 3), (8, 3), (9, 2), (10, 2)), 'brass', 3)
    f.bar((1, 11, 14, 11), 'iron', 2.6, 'y')
    for x in (2, 13):
        f.bar((x, 2, x, 6), 'copper', 3)
    for x in range(3, 13):
        f.put(x, 12, 'cyan', 5 - abs(x - 7.5) * .5)
    for x in range(5, 11):
        f.put(x, 13, 'cyan', 3.6 - abs(x - 7.5) * .5)
    f.outline()
    f.glow(7.5, 12, 6, 'cyan', .4, 4)
    return f


@icon('cogwheel_crown')
def crown(name):
    f = Icon(name)
    for x in (2, 13):  # the cogs at its sides, seen edge on
        f.bar((x, 4, x, 9), 'brass', 2.6, 'y')
    for x in (4, 11):
        f.bar((x, 5, x, 9), 'brass', 3.2, 'y')
        f.put(x, 4, 'copper', 3.8)
    f.disc(7.5, 6.5, 2.9, 'brass', 3.4, 1.2)
    for x, y in ((7, 3), (8, 3), (5, 4), (10, 4)):
        f.put(x, y, 'brass', 4)
    f.bar((2, 10, 13, 12), 'brass', 3, 'y')
    f.bar((3, 13, 12, 13), 'iron', 2.4, 'y')
    for x, y in ((7, 6), (8, 6), (7, 7), (8, 7)):
        f.put(x, y, 'cyan', 4.8 if x == 7 and y == 6 else 4)
    return f.outline()


@icon('running_lights')
def lights(name):
    f = Icon(name)
    f.plate((1, 6, 14, 11), 'iron', 2.8, by=.7)
    f.bar((2, 7, 13, 10), 'brass', 3, 'y')
    for x in (1, 14):
        f.bar((x, 7, x, 10), 'copper', 3.2, 'y')
    for x0, x1, y in ((3, 4, 7), (6, 9, 6), (11, 12, 7)):
        f.fill((x0, y, x1, y + 3 if x1 - x0 > 1 else y + 2), 'cyan', 4.2, .2)
        f.put(x0, y, 'sky', 5)
    f.outline()
    f.glow(7.5, 8, 6, 'cyan', .4, 5)
    return f


@icon('hull_door')
def door(name):
    f = Icon(name)
    f.plate((4, 0, 11, 15), 'andesite', 2.8, by=.9)
    f.sunk((5, 1, 10, 7), 'andesite', 2.2, .2)
    for x, y in texels((6, 2, 9, 5)):
        f.put(x, y, 'glass', 2.4 + .5 * (x + y < 10))
    f.put(6, 2, 'sky', 5)
    for x in range(5, 11):
        f.put(x, 8, 'cyan', 3.2)
    f.sunk((5, 10, 10, 14), 'andesite', 2.2, .2)
    for x, y in ((6, 13), (8, 13), (7, 12), (9, 12)):
        f.put(x, y, 'iron', 2)
    f.put(10, 11, 'brass', 4.4)
    f.put(10, 10, 'brass', 3.4)
    return f.outline()


@icon('pressure_door')
def pressure_door(name):
    f = Icon(name)
    f.plate((4, 0, 11, 15), 'andesite', 2.5, by=.9)
    f.sunk((5, 1, 10, 14), 'andesite', 2, .2)
    for x, y in ((6, 1), (7, 1), (8, 1), (9, 1), (5, 2), (10, 2), (5, 3), (10, 3), (5, 4), (10, 4), (6, 5), (7, 5), (8, 5), (9, 5)):
        f.put(x, y, 'iron', 3.4 if y < 3 else 2.4)
    for x, y in texels((6, 2, 9, 4)):
        f.put(x, y, 'glass', 2.4 + .5 * (x + y < 10))
    f.put(6, 2, 'sky', 5)
    for x, y in ((6, 7), (7, 7), (8, 7), (9, 7), (5, 8), (10, 8), (5, 9), (10, 9), (5, 10), (10, 10), (6, 11), (7, 11), (8, 11), (9, 11)):
        f.put(x, y, 'brass', 4.2 if y < 9 else 3)
    for x, y in ((7, 8), (8, 9), (7, 10), (6, 9), (7, 9)):
        f.put(x, y, 'brass', 2.6)
    for x in (4, 11):
        for y in (3, 12):
            f.put(x, y, 'brass', 3.8)
    return f.outline()


@icon('helper_drone')
def drone(name):
    f = Icon(name)
    for x0 in (0, 10):  # rotors
        for k in range(6):
            f.put(x0 + k, 3, 'brass', 4 if k < 3 else 2.8)
        f.put(x0 + 2 + (x0 > 0), 4, 'iron', 3)
        f.line(((x0 + 2 + (x0 > 0), 5), (5 if x0 == 0 else 10, 6)), 'andesite', 3)
    f.plate((4, 5, 11, 10), 'andesite', 3, by=.9)
    f.sunk((6, 7, 9, 8), 'cyan', 3.4, 0, .4, 0)
    f.put(6, 7, 'cyan', 5)
    f.bar((4, 9, 11, 9), 'brass', 3, 'y')
    for path in (((6, 11), (4, 12), (5, 14)), ((9, 11), (11, 12), (10, 14))):  # the claw
        f.line(path, 'brass', 3)
    return f.outline()


@icon('helm')
def helm(name):
    f = Icon(name)
    f.plate((3, 9, 12, 14), 'andesite', 2.6, by=.8)
    f.plate((1, 6, 14, 10), 'brass', 3, by=.9)
    f.sunk((5, 7, 10, 9), 'glass', 1.4, 0)
    f.line(((5, 9), (7, 8), (10, 7)), 'cyan', 4)
    for x in (2, 12):  # its levers
        f.put(x, 5, 'iron', 3)
        f.put(x, 4, 'iron', 3.4)
        f.put(x, 3, 'iron', 3.4)
        f.disc(x + .5, 1.8, 1, 'red' if x == 2 else 'copper', 3.6)
    f.slots((5, 12, 10, 13), step=2)
    return f.outline()


@icon('cloud_collector')
def collector(name):
    f = Icon(name)
    bell_rows = ((1, 1), (2, 1), (3, 2), (4, 2), (5, 3), (6, 4), (7, 4), (8, 5), (9, 5))
    bell(f, bell_rows, 'andesite', 2.8)
    f.bar((1, 1, 14, 1), 'metallic', 3.4, 'y')
    for x in range(3, 13):
        f.put(x, 2, 'iron', 1 if x % 2 else 2)
    f.bar((6, 10, 9, 14), 'brass', 3, 'y')
    f.bar((5, 12, 10, 12), 'brass', 3.6, 'y')
    return f.outline()


@icon('gravimeter')
def gravimeter(name):
    f = Icon(name)
    f.plate((3, 12, 12, 14), 'brass', 2.8, by=.8)
    f.bar((3, 3, 4, 11), 'andesite', 3, 'y')
    f.bar((3, 1, 12, 2), 'andesite', 3.4)
    f.put(3, 1, 'brass', 4.6)
    f.put(12, 1, 'brass', 3.6)
    for y in (3, 4, 5):
        f.put(10, y, 'metallic', 4 if y % 2 else 2.6)
    f.disc(9.8, 7.8, 2.3, 'iron', 3.4, 1.4)
    f.put(9, 7, 'metallic', 4)
    return f.outline()


@icon('swarm_uplink')
def swarm(name):
    f = Icon(name)
    f.plate((2, 12, 8, 14), 'andesite', 2.8, by=.8)
    f.bar((4, 10, 5, 11), 'metallic', 2.8, 'y')
    dish(f, 1, 3)
    f.outline()
    f.disc(12, 3, 1.4, 'gold', 4.6, .4)
    for x, y in ((9, 1), (11, 0), (14, 1), (15, 4), (13, 6), (10, 5)):
        f.put(x, y, 'cyan', 4)
    f.glow(12, 3, 3.4, 'gold', .3, 5)
    return f


@icon('mag_boots')
def boots(name):
    f = Icon(name)
    f.plate((4, 1, 9, 10), 'andesite', 3, by=.8)
    f.plate((4, 7, 13, 11), 'andesite', 2.8, by=.8)
    for y in (7, 8, 9):
        f.light(9, y, .8)
    f.bar((4, 5, 9, 6), 'brass', 3, 'y')
    f.plate((3, 12, 14, 13), 'violet', 3, 0, .8)
    for x in range(3, 15, 3):
        f.put(x, 12, 'violet', 4.8)
    f.outline()
    f.glow_line((3, 12, 14, 13), 2, 'violet', .3, 4)
    return f


@icon('survey_probe')
def survey_probe(name):
    f = Icon(name)
    f.disc(7.5, 7.5, 6.6, 'iron', 3.2)
    f.ring(7.5, 7.5, 2.4, 4.4, 'violet', 4, .8)
    f.disc(7.5, 7.5, 2.4, 'iron', 0, 0)
    for x, y in ((3, 3), (12, 3), (3, 12), (12, 12)):
        f.put(x, y, 'brass', 4.4)
        f.light(x + 1, y, -.6)
    f.put(5, 5, 'violet', 5)
    f.outline()
    f.glow(7.5, 7.5, 6, 'violet', .25, 4)
    return f


# Rings

@icon('launcher_coil')
def coil(name):
    f = Icon(name)
    f.ring(7.5, 7.5, 2.6, 6.6, 'copper', 3)
    for x, y in texels(ALL):
        dx, dy = x - 7.5, y - 7.5
        if 2.6 < math.hypot(dx, dy) <= 6.6 and (math.atan2(dy, dx) / (2 * math.pi) * 12) % 1 < .34:
            f.light(x, y, -1.5)
    f.ring(7.5, 7.5, 2.4, 3.2, 'iron', 2.4)
    for box in ((6, 1, 9, 2), (6, 13, 9, 14)):
        f.plate(box, 'iron', 3.4, by=.6)
    return f.outline()


@icon('compact_gyro', 'gyro_stabiliser')
def gyro(name):
    small = name == 'compact_gyro'
    f = Icon(name)
    r = 5.4 if small else 6.6
    f.ring(7.5, 7.5, r - 1.7, r, 'brass', 3)
    if small:
        f.bar((3, 7, 12, 8), 'andesite', 3)
        f.disc(7.5, 7.5, 2.4, 'metallic', 2.8)
        f.put(7, 7, 'cyan', 5)
        f.put(8, 8, 'cyan', 2.6)
    else:
        f.bar((7, 2, 8, 13), 'andesite', 3, 'y')
        for x, y in texels((3, 5, 12, 10)):  # the flywheel, seen from its edge
            if math.hypot((x - 7.5) / 4.6, (y - 7.5) / 2.6) <= 1:
                f.put(x, y, 'metallic', 3.4 - .5 * (y - 7.5) - .15 * (x - 7.5))
        for x in range(4, 12):
            f.put(x, 8, 'iron', 3 if x % 2 else 2)
        f.plate((6, 0, 9, 1), 'brass', 3.4, by=.4)
        f.plate((6, 14, 9, 15), 'brass', 2.4, by=.4)
    return f.outline()


@icon('ion_shield_upgrade')
def shield_upgrade(name):
    f = Icon(name)
    for box in ((7, 1, 8, 2), (7, 13, 8, 14), (1, 7, 2, 8), (13, 7, 14, 8)):
        f.plate(box, 'copper', 3.2, 0, .5)
    f.ring(7.5, 7.5, 3.6, 5.4, 'brass', 3)
    f.ring(7.5, 7.5, 1.6, 3.6, 'cyan', 3, .8)
    for x, y in ((5, 7), (7, 5), (10, 8), (8, 10)):
        f.put(x, y, 'cyan', 5)
    f.disc(7.5, 7.5, 1.6, 'iron', 1, 0)
    f.outline()
    f.glow(7.5, 7.5, 6, 'cyan', .25, 4)
    return f


@icon('ion_shielding')
def shielding(name):
    f = Icon(name)
    for y in range(3, 13):
        f.bar((5, y, 10, y), 'cyan', 3.8 if y % 2 else 2, 'y')
    for x in (2, 6, 9, 13):  # the cage
        for y in range(2, 14):
            f.put(x, y, 'brass', 3.8 if x < 8 else 2.6)
    for y0, v in ((1, 3.4), (13, 2.6)):
        f.bar((2, y0, 13, y0 + 1), 'brass', v)
    f.line(((14, 6), (14, 13)), 'copper', 3)
    f.outline()
    f.glow(7.5, 7.5, 5, 'cyan', .25, 4)
    return f


@icon('wreck_finder')
def finder(name):
    f = Icon(name)
    f.ring(7.5, 7.5, 4.9, 6.6, 'brass', 3)
    f.disc(7.5, 7.5, 4.9, 'iron', 1.4, -.8)
    for x, y in ((7, 3), (8, 12), (3, 8), (12, 7)):
        f.put(x, y, 'brass', 3.4)
    for x, y, r, v in ((8, 7, 'ember', 3.4), (9, 6, 'ember', 4), (10, 5, 'ember', 5), (9, 5, 'ember', 3), (10, 6, 'ember', 2.6),
                       (7, 8, 'metallic', 3.4), (6, 9, 'metallic', 3), (5, 10, 'metallic', 2.4)):
        f.put(x, y, r, v)
    return f.outline()


@icon('exotic_matter')
def exotic(name):
    f = Icon(name)
    for x, y in texels(ALL):
        dx, dy = x - 7.5, y - 7.5
        d = math.hypot(dx, dy)
        if 4.4 < d <= 6.6:
            f.put(x, y, 'cyan' if dx - dy < 0 else 'violet', 3.6 + .8 * math.sin(math.atan2(dy, dx) * 3) - (1.4 if d > 5.8 else 0))
        elif d <= 4.4:
            swirl = math.sin(math.atan2(dy, dx) * 2 + d * 1.5)
            f.put(x, y, 'violet' if swirl > .7 else 'void', 1.4 if swirl > .7 else 1)
    f.outline('void', 1)
    f.put(6, 6, 'violet', 3)
    f.glow(7.5, 7.5, 7, 'violet', .15, 4)
    return f


# Materials and scrap

@icon('probe_casing')
def casing(name):
    f = Icon(name)
    bell(f, ((1, 7), (2, 6), (3, 5)), 'andesite', 3)
    f.bar((5, 4, 10, 12), 'iron', 3.4, 'y')
    f.bar((5, 5, 10, 5), 'brass', 3.2, 'y')
    f.sunk((7, 7, 8, 10), 'iron', .4, 0)
    for k in range(3):  # fins
        for y in range(10 + k, 14):
            f.put(4 - k, y, 'andesite', 3.4 - k * .3)
            f.put(11 + k, y, 'andesite', 2.2 - k * .3)
    f.bar((6, 13, 9, 13), 'andesite', 2, 'y')
    return f.outline()


@icon('relic_scrap')
def scrap(name):
    f = Icon(name)
    f.sprite('''
        ......aab.....
        ....aabbbb....
        .aaabbcbbbbb..
        abbbbccbbcbbb.
        .bbccb..bbccbb
        ..bbb....bbcbb
        ..bbbb..bbbbc.
        .abbcbbbbbcc..
        abbccbbccc....
        .bbbccc.......
        ...cc.........''', {'a': ('andesite', 3.6), 'b': ('andesite', 2.4), 'c': ('andesite', 1.2)}, 1, 2)
    f.rusty(14, v=3)
    return f.outline()


@icon('motor')
def motor(name):
    f = Icon(name)
    f.bar((2, 4, 10, 12), 'andesite', 2.8, 'x')
    for x in (4, 5, 7, 8):
        for y in range(5, 12):
            f.put(x, y, 'copper', (4.2 if y < 8 else 3.2 if y < 10 else 1.8) - (0 if x % 3 == 1 else .8))
    f.bar((10, 5, 11, 11), 'brass', 3, 'x')
    f.bar((12, 7, 14, 9), 'metallic', 3, 'x')
    f.plate((3, 13, 5, 13), 'iron', 3, 0, 0)
    f.plate((8, 13, 10, 13), 'iron', 3, 0, 0)
    return f.outline()


@icon('superconductor')
def superconductor(name):
    f = Icon(name)
    f.tool((2, 13, 1.5, 'white', 4), (3, 4, 2, 'cyan', 3), (5, 6, 2, 'cyan', 3), (7, 8, 2, 'cyan', 3), (9, 10, 2, 'cyan', 3), (11, 12, 2, 'cyan', 3))
    f.outline()
    for x, y in ((3, 4), (2, 5), (4, 5), (3, 6), (3, 5), (12, 11), (13, 12), (11, 12), (12, 13), (12, 12), (14, 7), (7, 14)):
        f.put(x, y, 'sky', 5 if (x, y) in ((3, 5), (12, 12)) else 4)
    return f


def heap(f, ramp, v, seed):
    for y in range(6, 14):
        half = (y - 5) * .85 + .6
        for x in range(1, 15):
            if abs(x - 7.5) <= half:
                f.put(x, y, ramp, v + 2.4 * (chance(seed, x, y) - .5) + .9 * (1 - (x - 7.5 + y - 6) / 7))


@icon('metallic_grains')
def grains(name):
    f = Icon(name)
    heap(f, 'metallic', 2.4, name)
    for x, y in ((4, 11), (8, 8), (11, 12), (6, 12), (7, 10)):  # single grains
        f.put(x, y, 'metallic', 5)
        f.put(x + 1, y + 1, 'metallic', .8)
    f.outline()
    return f


@icon('void_alloy')
def void_alloy(name):
    f = Icon(name)
    for y in range(4, 13):  # an ingot: its top face, then its long side
        x0 = 4 - (y - 4) // 2 if y < 9 else 2 + (y - 9) // 2
        x1 = 13 - (y - 4) // 4 if y < 9 else 12 - (y - 9) // 4
        for x in range(max(1, x0 - 1), min(14, x1) + 1):
            f.put(x, y, 'plum' if y < 8 else 'violet', (2.4 if y < 8 else .8) + .6 * (chance(name, x, y) - .5) + (.8 if y == 4 else 0))
    for x in range(1, 13):
        if f.at[8][x]:
            f.put(x, 8, 'violet', 3)
    f.line(((5, 7), (8, 5)), 'violet', 4.2)
    f.put(9, 5, 'violet', 5)
    return f.outline('void', 1)


@icon('incomplete_quantum_receiver')
def receiver(name):
    f = Icon(name)
    f.plate((4, 12, 11, 14), 'brass', 2.8, by=.8)
    f.bar((7, 9, 8, 11), 'andesite', 3, 'y')
    f.ring(7.5, 5.5, 4.4, 5.4, 'andesite', 3)
    for x, y in texels((2, 0, 13, 10)):
        d = math.hypot(x - 7.5, y - 5.5)
        if d <= 4.4 and x + y < 13 and not (x in (5, 6) and y in (6, 7)):
            f.put(x, y, 'metallic', 2.6 - .2 * (x + y - 12) * -1)
        elif d <= 4.4 and (x == 9 or y == 7):
            f.put(x, y, 'iron', 3)
    f.put(7, 5, 'cyan', 2)
    return f.outline()


# What is in each bucket: its ramp, how light its dark and its light texels are, and whether it is a gas, which curls up from it
BUCKETS = {
    'bio_nutrient_slurry_bucket': (('green', 2.4), ('lime', 3.4), False),
    'coolant_fluid_bucket': (('azure', 2), ('azure', 4), False),
    'purified_water_bucket': (('water', 2), ('water', 3.6), False),
    'liquid_silicon_bucket': (('gold', 5), ('silver', 5), False),
    'nebulite_propellant_bucket': (('ember', 2.4), ('ember', 3.8), False),
    'hydrogen_gas_bucket': (('magenta', 2.4), ('magenta', 3.8), True),
    'oxygen_gas_bucket': (('sky', 3), ('sky', 4.6), True),
}


@icon(*BUCKETS)
def bucket(name):
    dark, lit, gas = BUCKETS[name]
    f = Icon(name)
    ink = {'a': ('metallic', 4.2), 'b': ('metallic', 2.8), 'c': ('metallic', 1.2), 'g': dark, 'h': lit}
    f.sprite('''
        ...aaaaaa...
        .aabgghhgab.
        abgghggggggb
        abbgggghggbb
        abbbbbbbbbcc
        .abbbbbbccc.
        .abbbbbbccc.
        .abbbbbbccc.
        ..abbbbbcc..
        ..abbbbbcc..
        ..abbbbccc..
        ....bbccc...''', ink, 2, 2)
    if name == 'nebulite_propellant_bucket':  # it burns at the rim
        f.sprite('''
            .......h.
            ...h..hh.
            ..hhg.hhg
            .hhhgghhg''', ink, 4, 0)
    if name == 'coolant_fluid_bucket':  # frost down the side
        for x, y in ((3, 6), (4, 6), (5, 6), (6, 6), (7, 6), (8, 6), (9, 6), (4, 7), (6, 7), (7, 7), (9, 7), (4, 8), (7, 8), (7, 9)):
            f.put(x, y, 'azure', 4.8 if x < 8 else 4)
    if name == 'liquid_silicon_bucket':  # a run of it down the side
        for x, y in ((6, 6), (7, 6), (6, 7), (7, 7), (6, 8), (7, 8), (6, 9)):
            f.put(x, y, 'silver' if x == 6 else 'gold', 5)
    f.outline()
    if gas:
        for x, y, v in ((6, 3, 4), (5, 2, 4), (6, 1, 4.2), (5, 0, 4.6), (10, 3, 4), (9, 2, 4), (10, 1, 4.2), (9, 0, 4.6)):
            f.put(x, y, dark[0], v)
    return f


# The ingredients. A chain keeps one ramp from its first step to its last.

@icon('carbon_flakes')
def flakes(name):
    f = Icon(name)
    ink = {'a': ('carbon', 5), 'b': ('carbon', 4), 'c': ('carbon', 3), 'd': ('carbon', 1.6)}
    f.sprite('''
        ........aa....
        ......aabbb...
        ....aabbbccd..
        ...abbbccdd...
        ....ddddd..aa.
        .aa.......abbb
        abbbb..aa.bccd
        bbbccdabbb.dd.
        .cccdabbbbcc..
        ..ddabbbbcccd.
        ...abbbbcccd..
        ..abbbcccdd...
        ..cccccdd.....
        ...dddd.......''', ink, 1, 1)
    f.outline()
    f.glow(7.5, 7.5, 12, 'violet', .22, 3)
    return f


def mound(f, ramp, v, seed, rough=1., rows=None):
    '''A heap with a soft top, wider than it is high: powder is smooth, grit is rough.'''
    rows = rows or ((5, 6, 8), (6, 5, 9), (7, 4, 10), (8, 3, 11), (9, 3, 12), (10, 2, 13), (11, 1, 13), (12, 1, 14), (13, 2, 13))
    for y, x0, x1 in rows:
        for x in range(x0, x1 + 1):
            f.put(x, y, ramp, v + 1.3 * (1 - (x - 3 + (y - 5) * .8) / 7) + rough * 2 * (chance(seed, x, y) - .5) - (.8 if y == 13 else 0))


@icon('fine_carbon_powder')
def powder(name):
    f = Icon(name)
    mound(f, 'carbon', 2.5, name, .35)
    for x, y in ((6, 7), (5, 9), (8, 10), (4, 11)):
        f.put(x, y, 'carbon', 4.6)
    return f.outline()


@icon('pure_silicon_dust')
def silicon_dust(name):
    f = Icon(name)
    mound(f, 'silver', 3.9, name, .55, ((6, 6, 8), (7, 5, 9), (8, 4, 11), (9, 3, 12), (10, 2, 13), (11, 1, 13), (12, 1, 14), (13, 2, 13)))
    for x, y in ((7, 7), (5, 9), (9, 9), (4, 11), (8, 11), (12, 11)):
        f.put(x, y, 'silver', 5)
    return f.outline()


@icon('silicon_grit')
def grit(name):
    f = Icon(name)
    mound(f, 'sand', 2.5, name, 1)
    for x, y in ((6, 6), (4, 9), (8, 8), (7, 11), (11, 10), (3, 12), (11, 12)):  # grains one can count
        f.fill((x, y, x + 1, y), 'sand', 4.6, 0)
        f.fill((x, y + 1, x + 1, y + 1), 'sand', 1.4, 0)
    for x, y in ((2, 7), (12, 6), (13, 8)):
        f.put(x, y, 'sand', 3.4)
    return f.outline()


@icon('carbon_paste', 'silicon_carbide_slurry')
def paste(name):
    f = Icon(name)
    ramp, v = {'carbon_paste': ('carbon', 1.6), 'silicon_carbide_slurry': ('silt', 3)}[name]
    f.sprite('''
        ....bbbb......
        ..bbccccbb....
        .bccddccbba...
        .bcdccbbbbba..
        bccdcbbbbbbba.
        bccbbbbbbbbbaa
        .bbbbbbbbbbbaa
        .bbbbbbbbbbaa.
        ..abbbbbbbbaa.
        ..aabbbbbbaa..
        ....aaaaaa....''', {'a': (ramp, v - .8), 'b': (ramp, v), 'c': (ramp, v + .7), 'd': (ramp, v + 1.3)}, 1, 3)
    if name == 'carbon_paste':  # wet: it shines
        for x, y, step in ((4, 6, 5), (5, 5, 5), (6, 5, 5), (4, 7, 4), (11, 10, 3.4), (10, 11, 3.4), (9, 11, 3)):
            f.put(x, y, ramp, step)
    else:  # grit in it
        for x, y in ((9, 5), (6, 8), (11, 8), (4, 10), (8, 11)):
            f.put(x, y, ramp, 5)
            f.light(x + 1, y + 1, -1.8)
    return f.outline()


@icon('carbon_thread')
def thread(name):
    f = Icon(name)
    f.bar((3, 1, 12, 2), 'oak', 4, 'y')
    f.bar((3, 12, 12, 13), 'oak', 3.4, 'y')
    f.bar((4, 3, 11, 11), 'carbon', 3, 'y')
    for y in (4, 6, 8, 10):
        for x in range(4, 12):
            f.light(x, y, -1.3)
    f.line(((12, 9), (13, 10), (13, 13), (14, 14)), 'carbon', 4)  # its loose end
    return f.outline()


def woven(f, box, ramp, v):
    """Cloth in bands that go over two and under two, a step further each row."""
    for x, y in texels(box):
        f.put(x, y, ramp, v + (1, .7, -.8, -1)[(x + y) % 4])


@icon('carbon_composite_plate')
def composite(name):
    f = Icon(name)
    f.plate((1, 1, 14, 14), 'carbon', 3.2, 0, by=1.2)
    woven(f, (3, 3, 12, 12), 'carbon', 2.4)
    for x, y in texels((3, 3, 12, 12)):  # a sheen across it
        if 11 <= x + y <= 14:
            f.light(x, y, .9)
    return f.outline()


@icon('high_purity_graphite')
def graphite(name):
    f = Icon(name)
    ink = {'a': ('carbon', 5), 'b': ('carbon', 4.2), 'c': ('carbon', 3.6), 'd': ('carbon', 2.6), 'e': ('carbon', 2.2), 'f': ('carbon', 1.2)}
    f.sprite('''
        .....aabb.....
        ...aabbbbbb...
        .aabbbbccbbbb.
        abbbbccbbbbbbc
        dabbbbbbbbbbcf
        dddabbbbbbcfff
        dedddabbcfffff
        ddddedacffffff
        deddddcfffefff
        dddedddfffffff
        .ddddedffffef.
        ...ddddffff...
        .....ddff.....''', ink, 1, 1)
    return f.outline()


@icon('doped_silicon_ingot')
def ingot(name):
    f = Icon(name)
    ink = {'b': ('steelblue', 5), 'c': ('steelblue', 4.4), 'd': ('steelblue', 3.4), 'e': ('steelblue', 2.4), 'v': ('violet', 4), 'w': ('violet', 2.4)}
    f.sprite('''
        ....bbbbbbbbbb
        ...bccvcccccbe
        ..bccvvcccccbe
        .bcccvcccccbee
        bbbbbbbbbbbbee
        ccdddwdddwddee
        ccddwwddwwddee
        cdddwdddwddde.
        dddddddddddd..''', ink, 1, 3)
    return f.outline()


@icon('quartz_wafer')
def wafer(name):
    f = Icon(name)
    f.disc(7.5, 7.5, 6.4, 'canvas', 3.5, .7)
    f.ring(7.5, 7.5, 5.5, 6.4, 'sand', 3, 1.2)
    for x, y in texels((2, 2, 13, 13)):  # light across it
        if math.hypot(x - 7.5, y - 7.5) <= 5.4 and (x + y) in (9, 10, 11, 14):
            f.put(x, y, 'canvas', 5)
    f.put(7, 13, 'sand', .6)  # its notch
    f.put(8, 13, 'sand', .6)
    return f.outline()


ICE = {'a': ('sky', 5), 'b': ('sky', 4.2), 'c': ('sky', 3.2), 'd': ('sky', 2)}


@icon('raw_ice_shards')
def shards(name):
    f = Icon(name)
    f.sprite('''
        .......a......
        ......abc.....
        ......abcc....
        .a....abcc..a.
        .ab..aabcc.abc
        .abc.abbcd.abc
        .abbcabbcdabcc
        ..abcabbcdabcd
        ..abbabbcdbcd.
        ...abcabcdbcd.
        ...abcabcbcd..
        ....abcbcdd...
        .....bcdd.....''', ICE, 1, 1)
    return f.outline()


@icon('crushed_cryo_ice')
def crushed(name):
    f = Icon(name)
    f.sprite('''
        ......aab.....
        .....aabcd....
        .....bbccd....
        ..aabdccdaab..
        .aabcdddaabcd.
        .abbcdaadbbcd.
        .bccdaabbdccd.
        aaddaabbcddaab
        abcdabbbcdaabc
        bccdbbbccdbbcd
        .dddbccdddccd.''', ICE, 1, 3)
    return f.outline()


@icon('refined_metal_nodule')
def nodule(name):
    f = Icon(name)
    f.disc(7.5, 7.5, 5.8, 'silver', 2.8, 1.9)
    for x, y in ((5, 4), (4, 5), (5, 5), (6, 4)):
        f.put(x, y, 'silver', 5)
    for x, y in ((10, 11), (11, 10), (11, 9), (9, 11)):  # light from below
        f.put(x, y, 'silver', 2.4)
    return f.outline()


@icon('coolant_frame_plate')
def coolant_plate(name):
    f = Icon(name)
    f.plate((1, 1, 14, 14), 'steelblue', 3.6, by=1)
    f.sunk((3, 3, 12, 12), 'steelblue', 2, .2)
    f.line(((3, 4), (11, 4), (11, 7), (4, 7), (4, 10), (12, 10)), 'azure', 4)
    f.line(((3, 5), (10, 5)), 'azure', 2)
    f.line(((5, 8), (11, 8)), 'azure', 2)
    f.line(((4, 11), (12, 11)), 'azure', 2)
    f.bolts(((2, 2), (13, 2), (2, 13), (13, 13)), 'silver', 5)
    return f.outline()


@icon('thermal_shielding_tile')
def heat_tile(name):
    f = Icon(name)
    f.fill((1, 1, 14, 14), 'white', 3, .3)
    f.raised((1, 1, 14, 14), 1)
    f.plate((1, 1, 12, 12), 'black', 2.6, .4, by=1.6, shadow=0)
    for x, y in ((4, 3), (3, 4), (3, 3), (5, 3)):
        f.put(x, y, 'black', 4.8)
    return f.outline()


@icon('high_efficiency_solar_cell')
def solar_cell(name):
    f = Icon(name)
    f.plate((1, 1, 14, 14), 'indigo', 2.8, .3, by=1.3)
    for x, y in texels((2, 2, 13, 13)):
        f.light(x, y, .9 * (1 - (x + y - 4) / 11))
    for k in range(2, 14):  # its cells, and the wires over them
        for at in (5, 10):
            f.put(k, at, 'indigo', .8)
    for k in range(2, 14):
        for at in (5, 10):
            f.put(at, k, 'silver', 3 if k in (5, 10) else 3.8)
    f.line(((2, 4), (4, 2)), 'indigo', 5)
    f.put(7, 3, 'indigo', 5)
    f.put(3, 7, 'indigo', 5)
    return f.outline()


@icon('advanced_sensor_unit')
def sensor_unit(name):
    f = Icon(name)
    f.plate((1, 5, 14, 13), 'andesite', 3, by=.9)
    f.bar((3, 3, 6, 4), 'lime', 4, 'y')
    f.ring(6, 9, 2.6, 3.7, 'brass', 3.2)
    f.lens(6, 9, 2.6, 'green', 1.4)
    f.put(5, 8, 'lime', 5)
    f.put(7, 10, 'lime', 2)
    f.plate((11, 4, 13, 14), 'iron', 3.4, by=.8)  # its plug
    f.bolts(((12, 6), (12, 12)))
    f.outline()
    f.glow(4.5, 3, 3.6, 'lime', .3, 4)
    return f


# Assemblies. `incomplete_X` is X from the same function with parts still off it.

def assembly(*names):
    return icon(*names, *('incomplete_' + n for n in names))


@assembly('zero_g_precision_frame')
def precision_frame(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    for box in ((4, 2, 11, 3), (2, 4, 3, 11), (4, 12, 11, 13), (12, 4, 13, 11)):
        if whole or box[0] != 12:
            f.bar(box, 'carbon', 3.4)
    if not whole:  # a strut stops short
        f.clear((9, 12, 11, 13))
    for x, y in ((1, 1), (11, 1), (1, 11), (11, 11)):
        if whole or (x, y) != (11, 11):
            f.plate((x, y, x + 3, y + 3), 'metallic', 3, by=1, shadow=0)
            f.fill((x + 1, y + 1, x + 2, y + 2), 'brass' if whole else 'iron', 3.6 if whole else 1, 0)
    return f.outline()


@assembly('high_output_solar_sail')
def sail(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    for y in range(2, 12):  # the blue half, and the gold one
        for x in range(7 - round((y - 1) * .58), 7):
            f.put(x, y, 'indigo', 3.6 - (x - 1) * .12 - (1.1 if (y - x) % 4 == 0 else 0))
        for x in range(9, 9 + round((y - 1) * .58)):
            if whole:
                f.put(x, y, 'gold', 4.4 - (x - 9) * .3 - (1.1 if (x + y) % 4 == 0 else 0))
            elif x == 8 + round((y - 1) * .58):
                f.put(x, y, 'brass', 3)
    f.bar((7, 1, 8, 14), 'brass', 3, 'y')
    f.bar((1, 12, 14, 12), 'brass', 3.4, 'y')
    return f.outline()


@assembly('dyson_swarm_satellite_payload')
def satellite(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    for x0 in (1, 11):
        if whole or x0 == 1:
            f.plate((x0, 4, x0 + 3, 12), 'indigo', 3.2, by=.8)
            for y in (6, 8, 10):
                for x in range(x0, x0 + 4):
                    f.put(x, y, 'indigo', 1.2)
    f.plate((5, 5, 10, 11), 'iron', 3.8, by=.9, shadow=0)
    f.bar((5, 10, 10, 11), 'brass', 3, 'y')
    f.bar((6, 12, 9, 13), 'brass', 2.4, 'y')
    f.fill((7, 7, 8, 8), 'cyan' if whole else 'iron', 3 if whole else .4, 0)
    if whole:
        f.put(7, 7, 'cyan', 5)
        f.sprite('''
            ab....bc
            .abbbbc.
            ...bc...''', {'a': ('brass', 5), 'b': ('brass', 3.6), 'c': ('brass', 2.2)}, 4, 1)
        f.put(7, 4, 'brass', 3)
        f.put(8, 4, 'brass', 2)
    else:  # the bare arm of the other panel
        f.bar((11, 8, 13, 8), 'metallic', 3)
        f.put(7, 4, 'metallic', 3.4)
    return f.outline()


@assembly('dyson_shell_truss_module')
def truss(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    struts = ((1, 11), (4, 7), (8, 11), (11, 7), (14, 11))
    f.fill((1, 7, 14 if whole else 8, 11), 'iron', .7, 0)  # the dark between them
    f.line(struts if whole else struts[:3], 'andesite', 3.4)  # to and fro between its two beams
    for y, x1 in ((5, 14 if whole else 8), (12, 14)):
        f.bar((1, y, x1, y + 1), 'andesite', 3.4, 'y')
        for x in range(1, x1 + 1):
            f.put(x, y, 'andesite', 4.4 - x * .05)
            f.put(x, y + 1, 'andesite', 2.6)
    for x, y in ((4, 6), (11, 6), (1, 12), (8, 12), (14, 12)):
        if f.at[y][x]:
            f.put(x, y, 'brass' if whole else 'iron', 4 if whole else 1)
    if whole:  # the heat tiles on top, hot along their foot
        for x in (1, 6, 11):
            f.fill((x, 2, x + 3, 3), 'slag', 4, .2)
            f.fill((x, 4, x + 3, 4), 'ember', 2.8, .3)
            f.put(x, 2, 'slag', 5)
    return f.outline()


@assembly('atmospheric_catalyst_core')
def catalyst(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    f.ring(7.5, 7.5, 5.2, 7, 'andesite', 3.2)
    if not whole:  # the cage is half shut
        for x, y in texels(ALL):
            if x - y > 0 and f.at[y][x]:
                f.at[y][x] = None
    f.sprite('''
        ...ab...
        ..aabc..
        .aabbcc.
        .aabbcc.
        .abbbcd.
        .abbccd.
        .bbbccd.
        ..bccd..
        ...cd...''', {'a': ('jade', 5 if whole else 3.6), 'b': ('jade', 3.6 if whole else 2.6), 'c': ('jade', 2.6 if whole else 1.8), 'd': ('jade', 1.4)}, 4, 3)
    if whole:
        for box in ((7, 1, 8, 2), (7, 13, 8, 14), (1, 7, 2, 8), (13, 7, 14, 8)):
            f.plate(box, 'brass', 3.2, .1, .6, 0)
    f.outline()
    if whole:
        f.glow(7.5, 7.5, 6, 'jade', .3, 4)
    return f


@assembly('rcs_thruster')
def rcs(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    f.plate((2, 6, 9, 13), 'andesite', 2.8, by=.9)
    f.bolts(((3, 7), (8, 7), (3, 12), (8, 12)), 'brass' if whole else 'iron', 4 if whole else 1)
    for y, x0, x1 in ((5, 5, 6), (4, 4, 7), (3, 4, 7), (2, 3, 8)):  # the nozzle that looks up
        f.bar((x0, y, x1, y), 'iron', 4, 'y')
    if whole:
        for x, y0, y1 in ((10, 9, 10), (11, 8, 11), (12, 8, 11), (13, 7, 12)):  # and the one to the side
            f.bar((x, y0, x, y1), 'iron', 3.6, 'x')
        f.line(((4, 11), (4, 9), (7, 9)), 'copper', 3.6)
        f.line(((5, 11), (5, 10), (7, 10)), 'copper', 2)
        for x in range(4, 8):
            f.put(x, 2, 'ember', 3.4)
        for y in range(8, 12):
            f.put(13, y, 'ember', 2.8)
    else:
        f.sunk((8, 9, 9, 10), 'iron', .3, 0)
    return f.outline()


@assembly('reaction_wheel_gyroscope')
def reaction_wheel(name):
    whole = not name.startswith('incomplete')
    f = Icon(name)
    for x, y in ((1, 1), (11, 1), (1, 11), (11, 11)):  # the frame's corners
        f.plate((x, y, x + 3, y + 3), 'andesite', 3, by=.8, shadow=0)
    f.disc(7.5, 7.5, 6.6, 'iron', .6, 0)
    f.ring(7.5, 7.5, 4.4, 6.6, 'brass', 3)
    for x, y in texels((3, 3, 12, 12)):
        if math.hypot(x - 7.5, y - 7.5) <= 4.4 and (x in (7, 8) or (whole and y in (7, 8))):
            f.put(x, y, 'brass', 3.4 if x == 7 or y == 7 else 2.2)
    if not whole:  # a quarter of its rim is still to come
        for x, y in texels((8, 1, 14, 7)):
            if 4.4 < math.hypot(x - 7.5, y - 7.5) <= 6.6:
                f.put(x, y, 'iron', 2.6)
    f.disc(7.5, 7.5, 1.6, 'copper', 3.6)
    f.put(7, 7, 'copper', 5)
    return f.outline()


# The two first tools

@icon('mechanical_drill')
def drill(name):
    f = Icon(name)
    f.tool((1, 2.5, 1.5, 'andesite', 3), (2.5, 6, 2.5, 'red', 2), (6, 7.5, 3, 'brass', 3.2), (7.5, 9.5, 2, 'metallic', 3), (9.5, 11.5, 1.5, 'metallic', 3), (11.5, 13, 1, 'metallic', 3),
           (13, 14, .5, 'metallic', 4))
    for x, y in texels(ALL):  # the twist of its bit
        if f.at[y][x] and f.at[y][x][0] == 'metallic' and (2 * x - y) % 5 in (0, 1):
            f.light(x, y, -1.7)
    return f.outline()


@icon('matter_harvester')
def harvester(name):
    f = Icon(name)
    for x, y in texels(ALL):  # its body, behind the funnel to the lower right
        along, across = (x + y - 11) / 2, (x - y) / 2
        if x < 15 and y < 15 and 0 <= along < 8.5 and abs(across) <= (2.5 if along < 5 else 1.5):
            f.put(x, y, 'copper' if along < 7 else 'andesite', 3 + across * .5 - (1 if 4 <= along < 5 else 0))
    f.bar((6, 10, 7, 14), 'andesite', 3, 'y')  # the grip
    f.disc(5.8, 5.8, 5, 'brass', 3)
    f.ring(5.8, 5.8, 3.4, 5.2, 'brass', 3.4)
    f.disc(5.8, 5.8, 3.4, 'leather', .8, -1.2)
    f.disc(6.4, 6.4, 1.2, 'iron', .4, 0)
    return f.outline()


# The Diver's sections, which showed only as a blur when the model was drawn small

@icon('diver_suit')
def diver_suit(name):
    f = Icon(name)
    f.plate((3, 4, 12, 13), 'andesite', 2.8, by=.9)
    f.bar((4, 2, 11, 3), 'brass', 3.4, 'y')
    f.bar((3, 9, 12, 9), 'brass', 3, 'y')
    f.plate((1, 5, 2, 8), 'iron', 3.4, by=.5)
    f.plate((13, 5, 14, 8), 'iron', 3, by=.5)
    f.ring(7.5, 6.5, 1.2, 2.3, 'brass', 3.4)
    f.put(7, 6, 'iron', 1)
    f.put(8, 7, 'iron', 1)
    f.bolts(((4, 11), (11, 11)))
    f.plate((5, 11, 10, 14), 'iron', 3.2, by=.5)
    return f.outline()


@icon('diver_helmet')
def diver_helmet(name):
    f = Icon(name)
    f.disc(7.5, 6.8, 5.8, 'andesite', 2.8)
    f.bar((3, 12, 12, 13), 'brass', 3.2, 'y')
    f.ring(7.5, 7.5, 3, 4.2, 'brass', 3.2)
    f.lens(7.5, 7.5, 3, 'cyan', 2, lit=.6)
    f.put(6, 6, 'cyan', 5)
    f.put(7, 6, 'cyan', 4.4)
    f.plate((7, 1, 8, 2), 'brass', 3.6, by=.3)
    f.plate((1, 6, 2, 9), 'brass', 3, by=.4)
    f.plate((13, 6, 14, 9), 'brass', 2.4, by=.4)
    return f.outline()


@icon('diver_arm')
def diver_arm(name):
    f = Icon(name)
    f.disc(7.5, 3.4, 2.8, 'andesite', 2.8)
    f.bar((6, 5, 9, 9), 'iron', 3.6, 'y')
    f.bar((6, 7, 9, 7), 'iron', 2.4, 'y')
    f.bar((5, 9, 10, 9), 'brass', 3.4, 'y')
    f.bar((5, 10, 10, 11), 'andesite', 3, 'y')
    f.bar((5, 12, 10, 14), 'leather', 2.8, 'y')
    f.put(11, 11, 'leather', 2.4)
    f.put(11, 12, 'leather', 2)
    f.put(8, 14, 'leather', .8)
    return f.outline()


@icon('diver_leg')
def diver_leg(name):
    f = Icon(name)
    f.bar((5, 1, 9, 5), 'iron', 3.6, 'y')
    f.bar((5, 3, 9, 3), 'iron', 2.4, 'y')
    f.bar((4, 5, 10, 5), 'brass', 3.4, 'y')
    f.plate((4, 6, 10, 10), 'andesite', 2.8, by=.8)
    f.bolts(((5, 7), (9, 7)))
    f.plate((3, 11, 12, 13), 'andesite', 2, by=.7)
    f.plate((10, 11, 13, 13), 'brass', 3.2, by=.7)
    for x in range(3, 14):
        f.put(x, 14, 'iron', 2.6)
    return f.outline()


@icon('diver_tank')
def diver_tank(name):
    f = Icon(name)
    canister(f, (5, 2, 10, 13), 'metallic', 2.4, 'andesite')
    for y in (4, 10):
        f.bar((2, y, 13, y + 1), 'brass', 3.2, 'y')
    f.bar((2, 7, 13, 8), 'leather', 2, 'y')
    f.plate((7, 7, 8, 8), 'brass', 4, .1, .4, 0)
    for x in (2, 13):
        f.bar((x, 4, x, 11), 'brass', 3 if x == 2 else 2.2, 'y')
    return f.outline()


# The Colossus's pieces, the parts of the walking excavator (tools/art/models/specs/entity/colossus.js)

@icon('colossus_torso')
def colossus_torso(name):
    f = Icon(name)
    f.plate((2, 2, 13, 9), 'andesite', 3)
    f.bar((2, 2, 13, 3), 'brass', 3.2)
    f.sunk((5, 5, 10, 8), 'iron', 1)
    f.fill((6, 6, 9, 7), 'cyan', 3.6, .3)
    f.bolts(((3, 5), (12, 5), (3, 8), (12, 8)))
    f.bar((3, 10, 12, 11), 'iron', 2)
    f.bar((1, 12, 14, 13), 'brass', 3)
    for x in range(2, 15, 2):
        f.put(x, 13, 'iron', 1.2)
    return f.outline()


@icon('colossus_pelvis')
def colossus_pelvis(name):
    f = Icon(name)
    f.bar((2, 2, 13, 4), 'brass', 3)
    for x in range(3, 14, 2):
        f.put(x, 4, 'iron', 1.2)
    f.bar((4, 5, 11, 6), 'iron', 2.2)
    f.plate((3, 7, 12, 10), 'andesite', 3)
    f.disc(3.5, 11, 2.3, 'brass', 3)
    f.disc(11.5, 11, 2.3, 'brass', 3)
    f.put(3, 11, 'iron', 1)
    f.put(11, 11, 'iron', 1)
    f.bar((6, 11, 9, 12), 'iron', 1.8)
    return f.outline()


@icon('colossus_head')
def colossus_head(name):
    f = Icon(name)
    f.bar((3, 1, 4, 2), 'ember', 3.6)
    f.bar((11, 1, 12, 2), 'ember', 3.6)
    f.plate((2, 3, 13, 13), 'brass', 3)
    f.sunk((4, 5, 11, 10), 'iron', 1)
    f.fill((4, 5, 7, 10), 'cyan', 3.2, .3)
    f.fill((9, 5, 11, 10), 'cyan', 3, .3)
    f.line(((4, 8), (6, 6)), 'cyan', 5)
    f.line(((9, 8), (10, 7)), 'cyan', 4.6)
    f.bar((2, 12, 13, 13), 'iron', 2)
    return f.outline()


@icon('colossus_hand')
def colossus_hand(name):
    f = Icon(name)
    f.plate((5, 1, 10, 4), 'andesite', 3)
    f.bar((4, 4, 11, 5), 'brass', 3.2)
    f.disc(7.5, 9.5, 4.4, 'iron', 2.8)
    for k in range(8):
        a = math.pi * (k + .5) / 4
        f.put(round(7.5 + 5.2 * math.cos(a)), round(9.5 + 5.2 * math.sin(a)), 'silver', 4.4)
        f.put(round(7.5 + 3.2 * math.cos(a)), round(9.5 + 3.2 * math.sin(a)), 'silver', 3)
    f.disc(7.5, 9.5, 1.5, 'brass', 3.4)
    return f.outline()


@icon('colossus_back_frame')
def colossus_back_frame(name):
    f = Icon(name)
    for x in (3, 10):
        f.bar((x, 2, x + 2, 7), 'copper', 3)
        f.bar((x, 1, x + 2, 2), 'iron', 1.6, across='x')
    f.plate((2, 7, 13, 13), 'andesite', 3)
    f.bar((2, 7, 13, 7), 'brass', 3.4)
    f.slots((4, 9, 11, 12), step=2)
    f.bolts(((3, 9), (12, 9), (3, 12), (12, 12)))
    return f.outline()


# The dusts beside a number, nine texels a side: each its own outline, so they are told apart without their colour
DUSTS = {
    'dust_metallic': ('#2A3038 #5F6A74 #8A949D #B8C2CC #F2F6FA', '''
        ....k.... ...kak... ..kaabk.. .kaabbck. kaabbbcck .kbbbcck. ..kbcck.. ...kck... ....k....'''),
    'dust_silicate': ('#3A2A1C #8A6844 #B48C64 #D9B38C #F6E2C4', '''
        ......... .kkkkkkk. .kaaaabk. .kabbbbk. .kabcbck. .kbbbbck. .kbccckk. .kkkkkkk. .........'''),
    'dust_ice': ('#16394C #3A86AE #68BCE0 #9FE3FF #F0FCFF', '''
        ....k.... ...kak... ...kak... .kkabbkk. kaaabbcck .kkbbckk. ...kck... ...kck... ....k....'''),
    'dust_carbon': ('#16141E #3A3648 #545064 #6E6A80 #A6A2BA', '''
        ...kkk... .kkaabkk. .kaabbck. kaabbbbck kabbdbbck kbbbbbcck .kbdbcck. .kkccckk. ...kkk...'''),
    'dust_comet': ('#2C1838 #7A4A9C #B27CD6 #E6B8FF #FFF4FF', '''
        ......kk. .....kaak ....kabbk ...kbabck ..kcbbck. .kdcckk.. kddkk.... kdk...... .k.......'''),
}


def dusts():
    out = {}
    for name, (line, rows) in DUSTS.items():
        k, d, c, b, a = (tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for h in line.split())
        out[name] = [[{'k': k, 'a': a, 'b': b, 'c': c, 'd': d, '.': (0, 0, 0, 0)}[t] for t in row] for row in rows.split()]
    return out


def pictures():
    return {name: make(name).rows() for name, make in ICONS.items()}


def main(args):
    pics = pictures()
    if args[:1] == ['--sheet']:
        small = {n: [[(0, 0, 0, 0)] * 16] * 4 + [[(0, 0, 0, 0)] * 4 + row + [(0, 0, 0, 0)] * 3 for row in px] + [[(0, 0, 0, 0)] * 16] * 3
                 for n, px in dusts().items()}
        sheet({**pics, **small}, args[1], across=13)
        return 0
    check = args[:1] == ['--check']
    return write(pics, ITEMS, check, 'icons', 'tools/art/faces/make_icons.py') \
        | write(dusts(), HUD, check, 'dust icons', 'tools/art/faces/make_icons.py')


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
