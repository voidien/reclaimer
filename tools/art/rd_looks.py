"""What real trials showed works with Retro Diffusion (2026-12-22), applied by rd_generate.py when a row names no style.

docs/art/looks.json holds the two looks: an icon (three of our outlined icons as references, held to our icons' colours) and
a machine block (all six faces in one job, cut from RD's net and brought to our block palette). Its "rows" gives one row its
own "style" or "references"; that beats everything else. Also here: the prompt check and the check of what came back.
Nothing in this file talks to RD, and the checks only report.
"""
import base64
import colorsys
import functools
import json
import os
import re

import style_guide
from pngutil import png_read, png_write

PATH = os.path.join(style_guide.REPO, 'docs', 'art', 'looks.json')
TILE_STYLE = 'rd_craft__texture'
TILE_WARNING = '%s: rd_craft__texture is a poor choice for tiles: 11 of 12 trials had a visible seam, and asked to join its ' \
               'edges it sent 12 flat colours of 12'

# Words that spoil a picture, or that RD reads as something to draw.
BANNED = re.compile(r'\b(?:transparen(?:t|cy)|pixel[ -]?art|veins?|veined|flecks?|flecked|(?:void[ _-]?)?reclaimer)\b', re.I)

DARK = 64          # an outline pixel is darker than this (0 to 255); our outlined icons have nothing else on their edge
OUTLINED = 0.8     # the share of the edge that must be that dark
# Where a block's faces lie on RD's 64x64 net, as its own block file says (sixteenths of the net), for a reply without the file.
NET = {'up': (4, 2, 8, 6, 180), 'down': (4, 10, 8, 14, 180), 'east': (0, 6, 4, 10, 0), 'north': (4, 6, 8, 10, 0),
       'west': (8, 6, 12, 10, 0), 'south': (12, 6, 16, 10, 0)}
# Colour words a prompt may use, and the hues (degrees) they mean. The shades come from our own icons.
HUES = {'red|crimson': (345, 15), 'orange|amber|ember': (15, 40), 'yellow|gold|golden': (40, 65), 'green': (80, 165),
        'cyan|teal': (165, 200), 'blue': (200, 245), 'violet|purple|magenta|plum|pink': (255, 335)}


@functools.lru_cache(maxsize=None)
def looks():
    with open(PATH) as f:
        return json.load(f)


def row_setting(row, name):
    return looks()['rows'].get(row['key'], {}).get(name)


def banned_words(prompt):
    """The words of a prompt that must not be sent, once each, in order."""
    return list(dict.fromkeys(m.group(0).lower() for m in BANNED.finditer(prompt)))


def words(subject, kind):
    """A subject with its look's ending; the subject gives way, never the ending."""
    ending = ', ' + looks()[kind]['ending']
    if len(subject) + len(ending) > 1000:
        subject = subject[:1000 - len(ending)].rsplit(' ', 1)[0]
    return subject.rstrip(' ,;:.') + ending


# ---------------------------------------------------------------------------------------------------------------------
# References and colours

def icon(folder, name):
    with open(os.path.join(folder, name + '.png'), 'rb') as f:
        return png_read(f.read())


def solid_colours(pixels):
    return [px[:3] for row in pixels for px in row if px[3] >= 128]


def references(row, folder):
    """The names of the icons to show RD: the row's own choice, else the first three of the look's that are not the asset itself."""
    chosen = row_setting(row, 'references')
    names = chosen or [n for n in looks()['icon']['references'] if n != row['asset']][:3]
    for n in names:
        if not os.path.exists(os.path.join(folder, n + '.png')):
            raise SystemExit('%s: the reference icon %s is not in %s' % (row['key'], n, folder))
        if outline(icon(folder, n)) < OUTLINED:
            print('  %s: the reference icon %s has no dark outline, so RD may leave it out too' % (row['key'], n))
    return names


@functools.lru_cache(maxsize=None)
def icon_colours(folder):
    """{colour: how many pixels} over every 16x16 item icon."""
    counts = {}
    for f in sorted(os.listdir(folder)):
        if f.endswith('.png'):
            pixels = icon(folder, f[:-4])
            if len(pixels) == len(pixels[0]) == 16:
                for c in solid_colours(pixels):
                    counts[c] = counts.get(c, 0) + 1
    return counts


def shades(folder, lo, hi, most=3):
    """The most used clear colours of our icons between two hues, each well apart from the others."""
    out = []
    for c, _ in sorted(icon_colours(folder).items(), key=lambda kv: (-kv[1], kv[0])):
        h, s, v = colorsys.rgb_to_hsv(*(x / 255 for x in c))
        inside = lo <= h * 360 < hi if lo < hi else h * 360 >= lo or h * 360 < hi
        if inside and s > .45 and v > .3 and all(apart(c, o) > 1500 for o in out):
            out.append(c)
            if len(out) == most:
                break
    return out


def icon_palette(prompt, names, folder):
    """The colours an icon may use: those of its references and the look's other icons, and our icons' shades of each colour
    the prompt names (a palette with no red turns a red lens brown)."""
    out = {c for n in {*names, *looks()['icon']['references']} if os.path.exists(os.path.join(folder, n + '.png'))
           for c in solid_colours(icon(folder, n))}
    for names_, (lo, hi) in HUES.items():
        if re.search(r'\b(?:%s)\b' % names_, prompt, re.I):
            out.update(shades(folder, lo, hi))
    return sorted(out)


def strip_b64(colours):
    return base64.b64encode(png_write([[c + (255,) for c in colours]])).decode()


# ---------------------------------------------------------------------------------------------------------------------
# A block's net

def cut_net(net, block_file=None):
    """The six 16x16 faces of RD's net, turned as the block file turns them."""
    if len(net) != 64 or len(net[0]) != 64:
        raise ValueError('the net is %dx%d, not 64x64: look at raw/' % (len(net[0]), len(net)))
    where = dict(NET)
    if block_file:
        for side, face in block_file['elements'][0]['faces'].items():
            where[side] = (*face['uv'], face.get('rotation', 0))
    out = {}
    for side, (x0, y0, x1, y1, turn) in where.items():
        left, right, top, bottom = (round(v * 4) for v in (min(x0, x1), max(x0, x1), min(y0, y1), max(y0, y1)))
        face = [row[left:right] for row in net[top:bottom]]
        if len(face) != 16 or len(face[0]) != 16:
            raise ValueError('the %s face is not 16x16 on the net: look at raw/' % side)
        if x0 > x1:
            face = [row[::-1] for row in face]
        if y0 > y1:
            face = face[::-1]
        for _ in range(int(turn) // 90 % 4):
            face = [list(row) for row in zip(*face[::-1])]
        out[side] = face
    return out


def apart(a, b):
    """How different two colours look (the red-mean formula)."""
    r = (a[0] + b[0]) / 2
    dr, dg, db = a[0] - b[0], a[1] - b[1], a[2] - b[2]
    return (2 + r / 256) * dr * dr + 4 * dg * dg + (2 + (255 - r) / 256) * db * db


def recolour(faces, colours, most):
    """The faces in at most `most` of our colours, the same few for the whole block: each one added is the one that brings
    the block closest to what RD drew."""
    counts = {}
    for face in faces.values():
        for c in solid_colours(face):
            counts[c] = counts.get(c, 0) + 1
    drawn = list(counts)
    far = {ours: [apart(ours, c) * counts[c] for c in drawn] for ours in colours}
    picked, best = [], [float('inf')] * len(drawn)
    while len(picked) < min(most, len(colours)):
        ours = min((c for c in colours if c not in picked), key=lambda c: sum(map(min, best, far[c])))
        after = list(map(min, best, far[ours]))
        if after == best:
            break
        picked.append(ours)
        best = after
    to = {c: min(picked, key=lambda ours: apart(ours, c)) for c in drawn}
    return {side: [[to[px[:3]] + (255,) if px[3] >= 128 else (0, 0, 0, 0) for px in row] for row in face]
            for side, face in faces.items()}


def block_colours():
    return [style_guide.rgb(c) for c in style_guide.palette(style_guide.load_style(), 'blocks')]


def nets(result):
    """(the flat nets, the block file) of a Craft block reply."""
    data = result.get('downloadable_data') or {}
    pictures = [png_read(base64.b64decode(i['base64'])) for i in data.get('downloadable_images') or [] if i.get('role') == 'texture']
    return pictures, (data.get('downloadable_json') or {}).get('data')


def side_of(asset):
    """The side of the block a row's texture is for, by its name."""
    name = asset.replace('_lit', '')
    return 'up' if name.endswith(('_top', '_end')) else 'down' if name.endswith('_bottom') else 'north'


def unfolded(faces):
    """The faces laid out flat for the contact sheet: top, then west, north, east and south, then bottom."""
    gap = [[(0, 0, 0, 0)] * 16] * 16
    lines = [[gap, faces['up'], gap, gap], [faces[s] for s in ('west', 'north', 'east', 'south')], [gap, faces['down'], gap, gap]]
    return [sum((f[y] for f in line), []) for line in lines for y in range(16)]


# ---------------------------------------------------------------------------------------------------------------------
# What came back

def edge_pixels(pixels):
    """The solid pixels beside a clear one or the picture's border."""
    h, w = len(pixels), len(pixels[0])
    return [px for y, row in enumerate(pixels) for x, px in enumerate(row) if px[3] >= 128 and any(
        not (0 <= a < w and 0 <= b < h) or pixels[b][a][3] < 128 for a, b in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)))]


def outline(pixels):
    """The share of the object's edge that is dark."""
    edge = edge_pixels(pixels)
    return sum(.3 * r + .59 * g + .11 * b < DARK for r, g, b, _ in edge) / len(edge) if edge else 0


def report(pixels, kind):
    """One line on a take: its colours and, for an icon, its margin and outline. Only words: every take is kept."""
    solid = solid_colours(pixels)
    said = ['%d colours' % len(set(solid))]
    if kind == 'icon':
        if not solid:
            return 'empty'
        if len(solid) == len(pixels) * len(pixels[0]):
            return said[0] + ', background not cut away'
        sides = {'top': pixels[0], 'bottom': pixels[-1], 'left': [r[0] for r in pixels], 'right': [r[-1] for r in pixels]}
        touched = [side for side, line in sides.items() if any(px[3] >= 128 for px in line)]
        said.append('no margin: ' + ' and '.join(touched) if touched else 'margin ok')
        dark = outline(pixels)
        said.append('outline ok' if dark >= OUTLINED else 'outline broken (%d%% dark)' % round(dark * 100))
    elif len(solid) < len(pixels) * len(pixels[0]):
        said.append('has holes')
    return ', '.join(said)
