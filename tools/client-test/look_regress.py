#!/usr/bin/env python3
"""The pure part of the look regression check (tools/client-test/look-regress.sh): which looks to shoot, how much change counts, and the report.

    python3 tools/client-test/look_regress.py looks CATALOGUE [PATTERN...]       the looks to shoot, one a line
    python3 tools/client-test/look_regress.py manifest DIR COMMIT                   write DIR/manifest.json from DIR/looks.txt for a recorded baseline
    python3 tools/client-test/look_regress.py check BASE CURRENT OUT [--tolerance T] [--quick QUICK_SH] [PATTERN...]
                                                                                  compare each look with its baseline; OUT/report.txt; exit 1 on a change

CATALOGUE is the client log after `/vrphoto screen` with no name: its lines "[screen] NAME: about" and "[screen]     NAME STATE: about"
(client/debug/DebugScreens.list) name every screen and state `/vrphoto screen` opens. A look is "NAME" or "NAME:STATE" for a screen and
"scene:NAME" for a world scene (SCENES, which look-regress.sh sets up). A look's picture is FILE(look).png.

A tolerance is a count of pixels ("200") or a share of the picture ("0.05%"); a look whose changed pixels (quick.sh compare, at its 3%
colour fuzz) are no more than that is the same. A picture of another size has always changed.
"""
import fnmatch
import json
import os
import re
import struct
import subprocess
import sys
import time

# World scenes, shot after the screens: look-regress.sh knows how to set each one up.
SCENES = ['scene:arena-drone', 'scene:arena-mech']

DEFAULT_TOLERANCE = '0.02%'
# A scene's picture still moves a little with its body held still: a Mech's sheet by up to 190 pixels (0.02%); such a look may change by
# this much before it counts. A screen that draws a body, the assembly view with its turning rings included, comes out the same every time
# since look-regress.sh holds the idle, so it gets no more room than the rest.
ANIMATED = ('scene:*',)
ANIMATED_TOLERANCE = '0.1%'

_LINE = re.compile(r'\[screen\] (\s*)([a-z0-9_]+)(?: ([a-z0-9_]+))?: (.*)$')


def parse_catalogue(lines):
    """The screen looks a `/vrphoto screen` list names, in its order, each once. An alias ("an alias of ...") shows another screen
    again, so it is left out."""
    looks = []
    for line in lines:
        m = _LINE.search(line)
        if not m:
            continue
        name, state, about = m.group(2), m.group(3), m.group(4)
        if state is None and about.startswith('an alias of'):
            continue
        look = name if state is None else name + ':' + state
        if look not in looks:
            looks.append(look)
    return looks


def select(looks, patterns):
    """The looks a list of patterns asks for, in the looks' order: a pattern matches a look by name with * and ?, and a bare screen
    name also takes all its states. No patterns: every look."""
    if not patterns:
        return list(looks)
    picked = []
    for look in looks:
        base = look.split(':', 1)[0]
        if any(fnmatch.fnmatchcase(look, p) or (base != 'scene' and fnmatch.fnmatchcase(base, p)) for p in patterns):
            picked.append(look)
    return picked


def file_name(look):
    """The picture's file name, with no folder: control:empty is control-empty.png, scene:arena-mech is scene-arena-mech.png."""
    return look.replace(':', '-') + '.png'


def parse_tolerance(text):
    """('px', N) or ('share', fraction) from "200" or "0.05%"."""
    text = text.strip()
    if text.endswith('%'):
        share = float(text[:-1])
        if not 0 <= share <= 100:
            raise ValueError('a tolerance share is between 0% and 100%: ' + text)
        return 'share', share / 100.0
    if not text.isdigit():
        raise ValueError('a tolerance is a pixel count or a share with %: ' + text)
    return 'px', int(text)


def allowed_pixels(tolerance, width, height):
    kind, value = tolerance
    return value if kind == 'px' else int(value * width * height)


def png_size(path):
    """A PNG's width and height from its header."""
    with open(path, 'rb') as f:
        head = f.read(24)
    if len(head) < 24 or head[:8] != b'\x89PNG\r\n\x1a\n':
        raise ValueError('not a PNG: ' + path)
    return struct.unpack('>II', head[16:24])


def parse_compare(output):
    """The changed pixels, where, and the marked picture, from quick.sh compare's words: (0, '', None) for "identical ...",
    (N, AREA, PATH) for "N pixels differ, of a WxH picture, inside AREA" and the picture's path on the next line."""
    lines = output.splitlines()
    for i, line in enumerate(lines):
        if line.startswith('identical'):
            return 0, '', None
        m = re.match(r'(\d+) pixels differ, of a \S+ picture, inside (\S*)', line)
        if m:
            marked = lines[i + 1].strip() if i + 1 < len(lines) and lines[i + 1].strip().endswith('.png') else None
            return int(m.group(1)), m.group(2), marked
    raise ValueError('quick.sh compare said nothing I read: ' + output.strip()[:200])


def verdict(pixels, width, height, tolerance, look=''):
    """'same' when the changed pixels are within the tolerance; an ANIMATED look within the larger of it and ANIMATED_TOLERANCE."""
    allowed = allowed_pixels(tolerance, width, height)
    if any(fnmatch.fnmatchcase(look, p) for p in ANIMATED):
        allowed = max(allowed, allowed_pixels(parse_tolerance(ANIMATED_TOLERANCE), width, height))
    return 'same' if pixels <= allowed else 'changed'


def format_report(rows, base_meta, tolerance_text):
    """rows: (look, status, detail). The report's text: a head with the baseline's commit, then one line a look, changed first."""
    order = {'changed': 0, 'missing': 1, 'new': 2, 'same': 3}
    counts = {}
    for _, status, _ in rows:
        counts[status] = counts.get(status, 0) + 1
    head = ['Look regression check against the baseline of %s (%s), tolerance %s' % (
        base_meta.get('commit', '?'), base_meta.get('recorded', '?'), tolerance_text),
        ', '.join('%d %s' % (counts[k], k) for k in sorted(counts, key=lambda k: order.get(k, 9))) or 'no looks']
    lines = ['%-8s %s%s' % (status, look, '  ' + detail if detail else '')
             for look, status, detail in sorted(rows, key=lambda r: (order.get(r[1], 9), r[0]))]
    return '\n'.join(head + [''] + lines) + '\n'


def failed(rows):
    """A check fails on a look that changed or whose picture is missing now; a look with no baseline yet only says so."""
    return any(status in ('changed', 'missing') for _, status, _ in rows)


def run_quick_compare(quick, a, b):
    out = subprocess.run([quick, 'compare', a, b], capture_output=True, text=True)
    return out.stdout + out.stderr


def check(base, current, out, tolerance_text=DEFAULT_TOLERANCE, quick=None, patterns=(), compare=run_quick_compare):
    """Compares every look shot now (CURRENT/looks.txt) with the baseline's, and lists the baseline's looks the patterns ask for that were
    not shot now; returns the rows and the baseline's manifest, and writes OUT/report.txt and a marked picture of each change."""
    tolerance = parse_tolerance(tolerance_text)
    with open(os.path.join(base, 'manifest.json')) as f:
        meta = json.load(f)
    shot_list = os.path.join(current, 'looks.txt')
    shot_now = []
    if os.path.exists(shot_list):
        with open(shot_list) as f:
            shot_now = [l.strip() for l in f if l.strip()]
    os.makedirs(out, exist_ok=True)
    rows = [(look, 'missing', 'not shot now: the game no longer lists it, or it was not reached')
            for look in select(meta.get('looks', []), list(patterns)) if look not in shot_now]
    for look in shot_now:
        name = file_name(look)
        a, b = os.path.join(base, name), os.path.join(current, name)
        if not os.path.exists(a):
            rows.append((look, 'new', 'no baseline: record again to keep it'))
            continue
        if not os.path.exists(b):
            rows.append((look, 'missing', 'listed, but no picture was shot'))
            continue
        wa, ha = png_size(a)
        wb, hb = png_size(b)
        if (wa, ha) != (wb, hb):
            rows.append((look, 'changed', 'size %dx%d, was %dx%d' % (wb, hb, wa, ha)))
            continue
        pixels, area, marked = parse_compare(compare(quick, a, b))
        status = verdict(pixels, wa, ha, tolerance, look)
        detail = ''
        if pixels:
            diff = os.path.join(out, name[:-4] + '-diff.png')
            if marked and os.path.exists(marked):
                os.replace(marked, diff)
            detail = '%d pixels (%.3f%%) inside %s%s' % (pixels, 100.0 * pixels / (wa * ha), area,
                                                         ', ' + diff if os.path.exists(diff) else '')
        rows.append((look, status, detail))
    with open(os.path.join(out, 'report.txt'), 'w') as f:
        f.write(format_report(rows, meta, tolerance_text))
    return rows, meta


def write_manifest(folder, commit, looks):
    meta = {'commit': commit, 'recorded': time.strftime('%Y-%m-%d %H:%M'), 'looks': looks}
    with open(os.path.join(folder, 'manifest.json'), 'w') as f:
        json.dump(meta, f, indent=1)
    return meta


def main(argv):
    if len(argv) >= 2 and argv[0] == 'looks':
        with open(argv[1], errors='replace') as f:
            looks = parse_catalogue(f) + SCENES
        for look in select(looks, argv[2:]):
            print(look)
        return 0
    if len(argv) == 3 and argv[0] == 'manifest':
        with open(os.path.join(argv[1], 'looks.txt')) as f:
            looks = [l.strip() for l in f if l.strip()]
        write_manifest(argv[1], argv[2], looks)
        return 0
    if len(argv) >= 4 and argv[0] == 'check':
        tolerance, quick = DEFAULT_TOLERANCE, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'quick.sh')
        rest, patterns = argv[4:], []
        while rest:
            if rest[0] == '--tolerance' and len(rest) > 1:
                tolerance, rest = rest[1], rest[2:]
            elif rest[0] == '--quick' and len(rest) > 1:
                quick, rest = rest[1], rest[2:]
            elif rest[0].startswith('--'):
                print('look_regress.py: no option ' + rest[0], file=sys.stderr)
                return 2
            else:
                patterns, rest = patterns + [rest[0]], rest[1:]
        rows, meta = check(argv[1], argv[2], argv[3], tolerance, quick, patterns)
        with open(os.path.join(argv[3], 'report.txt')) as f:
            sys.stdout.write(f.read())
        return 1 if failed(rows) else 0
    print(__doc__, file=sys.stderr)
    return 2


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
