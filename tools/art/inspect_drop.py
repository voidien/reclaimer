#!/usr/bin/env python3
"""Checks an art drop before anything goes into the mod: one report per file, and pictures to look at.

    python3 tools/art/inspect_drop.py FILE... [--out DIR] [--assets DIR]

Blockbench models (.bbmodel, or Blockbench JSON under any name):
  * name, boxes (and how many are tilted), size in pixels and blocks, texture size, groups and animations;
  * whether bbgeo converts it, and the effect groups a promote would put back under their bone;
  * whether the mod already has it: the same boxes as a .geo.json under --assets at some scale, and how many
    animations match;
  * a rig check against every body rig whose bones it mostly has (rig_check.py);
  * a preview, OUT/<file>_preview.png (front, right, back, left, top; tilted boxes are drawn flat).
Images (.png):
  * size, the pixel grid (pixel art drawn at 4x has a grid of 4), the true size, transparency and colours;
  * pink 9-slice guide lines, at true size, and the border each panel's guides mark;
  * on a transparent sheet, each sprite cut out at true size with the guides removed,
    OUT/<file>/<n>_<x>_<y>_<w>x<h>.png, and the whole sheet at true size, OUT/<file>_native.png.
The files are only read as data (JSON and PNG), never run. Exit code 1 if a file can't be read or converted.
Test: python3 tools/art/test_inspect_drop.py (runs in CI).
"""
import argparse
import glob
import json
import os
import sys
from collections import deque

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bbgeo  # noqa: E402
import rig_check  # noqa: E402
from pngutil import png_read, png_write  # noqa: E402

REPO = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..'))
ASSETS = os.path.join(REPO, 'src', 'main', 'resources', 'assets', 'void_reclaimer')
GRIDS = (8, 6, 5, 4, 3, 2)
GUIDE_RUN = 20       # a guide line has at least this many pink pixels in its row or column, at true size
SMALLEST_SPRITE = 7  # specks smaller than this are left out of the sprite list


def stem(path):
    name = os.path.basename(path)
    for ext in ('.bbmodel.json', '.bbmodel1.json', '.bbmodel', '.json', '.png'):
        if name.lower().endswith(ext):
            return name[:-len(ext)]
    return name


def is_pink(px):
    r, g, b, a = px
    return a > 0 and r > 150 and g < 90 and b > 100


# ---- models ----------------------------------------------------------------------------------------------------

def facts(model):
    """The plain facts of a Blockbench model, read from its JSON."""
    cubes = [e for e in model.get('elements', []) if e.get('type', 'cube') == 'cube']
    if not cubes:
        raise bbgeo.ConvertError('no boxes')
    lo = [min(min(e['from'][i], e['to'][i]) for e in cubes) for i in range(3)]
    hi = [max(max(e['from'][i], e['to'][i]) for e in cubes) for i in range(3)]
    groups, _ = rig_check.groups_of(model)
    res = model.get('resolution') or {}
    return {
        'name': model.get('name') or '',
        'boxes': len(cubes),
        'tilted': sum(1 for e in cubes if any(abs(r) > 0.01 for r in e.get('rotation') or (0, 0, 0))),
        'size': [round(hi[i] - lo[i], 1) for i in range(3)],
        'texture': '%sx%s' % (res.get('width', '?'), res.get('height', '?')),
        'groups': list(groups),
        'top': [n for n, g in groups.items() if g['top']],
        'animations': [a.get('name') for a in model.get('animations', [])],
    }


def geo_boxes(geo):
    bones = geo['minecraft:geometry'][0]['bones']
    return sorted((tuple(round(v, 2) for v in c['origin']), tuple(round(v, 2) for v in c['size']))
                  for b in bones for c in b.get('cubes', []))


def extent(geo):
    lo, hi = bbgeo.cubes_bbox(geo['minecraft:geometry'][0]['bones'])
    return max(h - l for l, h in zip(lo, hi))


def bone_names(geo):
    return {b['name'] for b in geo['minecraft:geometry'][0]['bones']}


def already_in_mod(data, geo, assets):
    """(path, scale, bones_same, animation note) for the first mod model with the same boxes at some scale, or None."""
    boxes = len(geo_boxes(geo))
    size = extent(geo)
    for path in sorted(glob.glob(os.path.join(assets, 'geo', '**', '*.geo.json'), recursive=True)):
        try:
            with open(path) as f:
                theirs = json.load(f)
            if len(geo_boxes(theirs)) != boxes:
                continue
            scale = extent(theirs) / size
            info = {}
            mine, _, _ = bbgeo.convert(data, 'model', None, standalone=True, out=info, scale_factor=scale,
                                       identifier='geometry.void_reclaimer.inspect')
        except (ValueError, KeyError, IndexError, ZeroDivisionError, bbgeo.ConvertError):
            continue
        if geo_boxes(mine) != geo_boxes(theirs):
            continue
        rel = os.path.relpath(path, assets)
        bones_same = (bone_names(mine) - {'model'}) <= bone_names(theirs)
        return rel, scale, bones_same, animations_note(data, info, rel, assets)
    return None


def animations_note(data, info, rel, assets):
    """How the drop's animations compare with the mod's file for the same model, if there is one."""
    folder, name = os.path.dirname(rel)[len('geo/'):], os.path.basename(rel)[:-len('.geo.json')]
    path = os.path.join(assets, 'animations', folder, name + '.animation.json')
    if not os.path.exists(path):
        return 'the mod has no animation file for it'
    with open(path) as f:
        theirs = json.load(f).get('animations', {})
    prefix = 'animation.void_reclaimer.%s' % name
    mine = bbgeo.convert_animations(data, info['bones_by_uuid'], info['scale'], prefix)[0]['animations']
    same = sorted(k for k in mine if k in theirs and json.dumps(mine[k], sort_keys=True) == json.dumps(theirs[k], sort_keys=True))
    differ = sorted(k for k in mine if k in theirs and k not in same)
    new = sorted(k for k in mine if k not in theirs)
    only_mod = sorted(k for k in theirs if k not in mine)
    short = lambda keys: ', '.join(k.rsplit('.', 1)[-1] for k in keys)  # noqa: E731
    parts = ['%d the same' % len(same)]
    if differ:
        parts.append('%d different (%s)' % (len(differ), short(differ)))
    if new:
        parts.append('%d new (%s)' % (len(new), short(new)))
    if only_mod:
        parts.append('the mod has %d more (%s)' % (len(only_mod), short(only_mod)))
    return 'animations: ' + ', '.join(parts)


def rig_checks(model, names, assets):
    """[(rig, problems)] for every body rig spec whose bones the model mostly has."""
    found = []
    for path in sorted(glob.glob(os.path.join(assets, 'body_rigs', '*.json'))):
        with open(path) as f:
            spec = json.load(f)
        need = rig_check.required_bones(spec)
        if need and len(need & set(names)) * 2 >= len(need):
            problems, _ = rig_check.check(model, spec)
            found.append((os.path.basename(path)[:-len('.json')], problems))
    return found


def inspect_model(path, data, out, assets):
    model = json.loads(data)
    f = facts(model)
    lines = ['%s: Blockbench model "%s"' % (os.path.basename(path), f['name'])]
    lines.append('  %d boxes (%d tilted), %s px = %s blocks, texture %s'
                 % (f['boxes'], f['tilted'], ' x '.join('%g' % v for v in f['size']),
                    ' x '.join('%.1f' % (v / 16) for v in f['size']), f['texture']))
    anims = f['animations']
    lines.append('  %d groups (%d at the top), %d animations%s'
                 % (len(f['groups']), len(f['top']), len(anims), (': ' + ', '.join(anims)) if anims else ''))
    info = {}
    geo, png, report = bbgeo.convert(data, 'model', None, scale=False, standalone=True, out=info,
                                     identifier='geometry.void_reclaimer.inspect')
    bbgeo.convert_animations(data, info['bones_by_uuid'], info['scale'], 'animation.void_reclaimer.model')
    moved = [line for line in report if line.startswith('reparented')]
    lines.append('  converts: yes' + ('; a promote puts %d effect groups back under their bone' % len(moved) if moved else ''))
    same = already_in_mod(data, geo, assets)
    if same:
        rel, scale, bones_same, note = same
        lines.append('  already in the mod: %s at scale %.3g, the same boxes%s; %s'
                     % (rel, scale, ' and bones' if bones_same else ' (bone names differ)', note))
    else:
        lines.append('  already in the mod: no model with the same boxes')
    for rig, problems in rig_checks(model, f['groups'], assets):
        lost = [p for p in problems if 'is not under any bone' in p and bbgeo.hint_parent(p.split("'")[1])]
        if not problems:
            lines.append('  rig %s: clean' % rig)
        else:
            lines.append('  rig %s: %d problems%s' % (rig, len(problems),
                         ', all lost effect parents a promote repairs' if len(lost) == len(problems)
                         else ' (python3 tools/art/rig_check.py for the Re-rig text)'))
    if png is not None:
        preview = os.path.join(out, stem(path) + '_preview.png')
        with open(preview, 'wb') as fh:
            fh.write(bbgeo.preview_png(geo, png, zoom=4))
        lines.append('  preview: %s' % preview)
    else:
        lines.append('  preview: none, the model has no texture of its own')
    return lines


# ---- images ----------------------------------------------------------------------------------------------------

def pixel_grid(pixels):
    """The largest k in GRIDS where the picture is made of k x k blocks of one colour, else 1."""
    h, w = len(pixels), len(pixels[0])
    for k in GRIDS:
        if w % k or h % k:
            continue
        if any(pixels[y] != pixels[y - y % k] for y in range(h)):
            continue
        if all(row[x:x + k].count(row[x]) == k for row in pixels[::k] for x in range(0, w, k)):
            return k
    return 1


def guide_lines(pixels, along_rows):
    """Runs of guide rows (or columns) as [(first, last)]."""
    h, w = len(pixels), len(pixels[0])
    if along_rows:
        hits = [y for y in range(h) if sum(1 for px in pixels[y] if is_pink(px)) >= GUIDE_RUN]
    else:
        hits = [x for x in range(w) if sum(1 for y in range(h) if is_pink(pixels[y][x])) >= GUIDE_RUN]
    runs = []
    for v in hits:
        if runs and v == runs[-1][1] + 1:
            runs[-1][1] = v
        else:
            runs.append([v, v])
    return [tuple(r) for r in runs]


def sprites(pixels, guides_join=False):
    """Bounding boxes (x, y, w, h) of the opaque islands, specks left out. Guide pixels are left out too, or, with
    `guides_join`, count as part of the picture, so a panel whose cells only the guides connect is one island."""
    h, w = len(pixels), len(pixels[0])
    solid = [[pixels[y][x][3] > 0 and (guides_join or not is_pink(pixels[y][x])) for x in range(w)] for y in range(h)]
    seen = [[False] * w for _ in range(h)]
    boxes = []
    for y in range(h):
        for x in range(w):
            if not solid[y][x] or seen[y][x]:
                continue
            seen[y][x] = True
            q, n, x0, y0, x1, y1 = deque([(x, y)]), 0, x, y, x, y
            while q:
                cx, cy = q.popleft()
                n += 1
                x0, y0, x1, y1 = min(x0, cx), min(y0, cy), max(x1, cx), max(y1, cy)
                for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                    if 0 <= nx < w and 0 <= ny < h and solid[ny][nx] and not seen[ny][nx]:
                        seen[ny][nx] = True
                        q.append((nx, ny))
            if n >= SMALLEST_SPRITE:
                boxes.append((x0, y0, x1 - x0 + 1, y1 - y0 + 1))
    # a speck inside a bigger island's box belongs to that sprite
    boxes = [b for b in boxes if not any(o != b and o[0] <= b[0] and o[1] <= b[1] and o[0] + o[2] >= b[0] + b[2]
                                         and o[1] + o[3] >= b[1] + b[3] for o in boxes)]
    return sorted(boxes, key=lambda b: (b[1], b[0]))


def panel_cells(box, cols, rows):
    """For a panel with two guide lines each way inside its box: ([(x0, x1)] * 3, [(y0, y1)] * 3), the spans of its
    three columns and three rows of cells with the guides between them left out. None for anything else."""
    x, y, w, h = box
    c = [r for r in cols if x < r[0] and r[1] < x + w - 1]
    r = [g for g in rows if y < g[0] and g[1] < y + h - 1]
    if len(c) != 2 or len(r) != 2:
        return None
    return ([(x, c[0][0] - 1), (c[0][1] + 1, c[1][0] - 1), (c[1][1] + 1, x + w - 1)],
            [(y, r[0][0] - 1), (r[0][1] + 1, r[1][0] - 1), (r[1][1] + 1, y + h - 1)])


def inspect_image(path, data, out):
    pixels = png_read(data)
    h, w = len(pixels), len(pixels[0])
    k = pixel_grid(pixels)
    native = [row[::k] for row in pixels[::k]]
    nh, nw = len(native), len(native[0])
    clear = sum(1 for row in native for px in row if px[3] == 0)
    colours = len({px for row in native for px in row if px[3] > 0})
    lines = ['%s: image %dx%d' % (os.path.basename(path), w, h)]
    lines.append('  pixel grid %d, true size %dx%d, %d colours, %s'
                 % (k, nw, nh, colours, '%d%% transparent' % round(100 * clear / (nw * nh)) if clear else 'no transparency'))
    cols, rows = guide_lines(native, False), guide_lines(native, True)
    if cols or rows:
        span = lambda runs: ', '.join('%d-%d' % r if r[0] != r[1] else '%d' % r[0] for r in runs) or 'none'  # noqa: E731
        lines.append('  pink guide lines: columns %s, rows %s (true size)' % (span(cols), span(rows)))
    if k > 1:
        sheet = os.path.join(out, stem(path) + '_native.png')
        with open(sheet, 'wb') as fh:
            fh.write(png_write(native))
        lines.append('  true-size copy: %s' % sheet)
    if not clear:
        return lines
    boxes = sprites(native)
    folder = os.path.join(out, stem(path))
    os.makedirs(folder, exist_ok=True)
    for old in glob.glob(os.path.join(folder, '*.png')):
        os.remove(old)
    for i, (x, y, bw, bh) in enumerate(boxes):
        crop = [[(0, 0, 0, 0) if is_pink(px) else px for px in row[x:x + bw]] for row in native[y:y + bh]]
        with open(os.path.join(folder, '%02d_%d_%d_%dx%d.png' % (i, x, y, bw, bh)), 'wb') as fh:
            fh.write(png_write(crop))
    sizes = {}
    for b in boxes:
        sizes['%dx%d' % (b[2], b[3])] = sizes.get('%dx%d' % (b[2], b[3]), 0) + 1
    lines.append('  %d sprites in %s: %s' % (len(boxes), folder,
                 ', '.join('%d of %s' % (n, s) for s, n in sorted(sizes.items(), key=lambda kv: -kv[1]))))
    if cols and rows:
        for b in sprites(native, guides_join=True):
            cells = panel_cells(b, cols, rows)
            if not cells:
                continue
            xs, ys = cells
            panel = [[(0, 0, 0, 0) if is_pink(native[py][px]) else native[py][px]
                      for x0, x1 in xs for px in range(x0, x1 + 1)] for y0, y1 in ys for py in range(y0, y1 + 1)]
            name = os.path.join(folder, 'panel_%d_%d_%dx%d.png' % (b[0], b[1], len(panel[0]), len(panel)))
            with open(name, 'wb') as fh:
                fh.write(png_write(panel))
            width = lambda spans: ' + '.join(str(b - a + 1) for a, b in spans)  # noqa: E731
            lines.append('  9-slice panel at %d,%d: cells %s wide and %s tall; without the guides it is %dx%d, '
                         'border left %d, top %d, right %d, bottom %d: %s'
                         % (b[0], b[1], width(xs), width(ys), len(panel[0]), len(panel), xs[0][1] - xs[0][0] + 1,
                            ys[0][1] - ys[0][0] + 1, xs[2][1] - xs[2][0] + 1, ys[2][1] - ys[2][0] + 1, name))
    return lines


# ---- main ------------------------------------------------------------------------------------------------------

def inspect(path, out, assets=ASSETS):
    with open(path, 'rb') as f:
        data = f.read()
    if data[:8] == b'\x89PNG\r\n\x1a\n':
        return inspect_image(path, data, out)
    return inspect_model(path, data, out, assets)


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    p.add_argument('files', nargs='+')
    p.add_argument('--out', default=os.path.join(REPO, 'build', 'inspect_drop'), help='where pictures go')
    p.add_argument('--assets', default=ASSETS, help='the mod assets to compare models with')
    args = p.parse_args(argv)
    os.makedirs(args.out, exist_ok=True)
    failed = 0
    for path in args.files:
        try:
            print('\n'.join(inspect(path, args.out, args.assets)))
        except (OSError, ValueError, KeyError, IndexError, TypeError, bbgeo.ConvertError) as e:
            failed += 1
            print('%s: cannot read it: %s: %s' % (os.path.basename(path), type(e).__name__, e))
    if len(args.files) > 1:
        print('%d files, %d could not be read' % (len(args.files), failed))
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main())
