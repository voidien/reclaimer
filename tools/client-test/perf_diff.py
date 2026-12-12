#!/usr/bin/env python3
"""Compare two perf sweeps (tools/client-test/perf-sweep.sh): per scene, the game's drawing and the whole frame then and now, and the paths that grew.

The game's drawing (FrameCost's "the game's drawing of it", Minecraft's own frame time) is the figure to watch for the frame. The whole frame is
timed from one frame's start to the next, so it holds the frame limiter's and vsync's wait: under the test client's limit of 120 it reads about
8.4 ms whatever the scene costs, and a scene that gets dearer but stays under the limit reads +0% there while its drawing grows.

Each sweep is a folder of `/vrclient framecost` files, one per scene (`<scene>.txt`, as FrameCostClient writes them to logs/), with
`scenes.txt` giving the order they were measured in. A path "grew" when its mean a frame rose by more than 20% and by at least 50 µs
(a path new in this run counts from nothing); those are listed largest growth first.

    python3 tools/client-test/perf_diff.py THEN NOW [--min-percent 20] [--min-micros 50]

THEN may be missing (no earlier run): the scenes of NOW are then listed alone.
"""
import argparse
import os
import re
import sys

HEADING = re.compile(r'^Frame cost over (\d+) frames .*?the whole frame ([\d.]+) ms mean, ([\d.]+) ms worst; '
                     r"the game's drawing of it ([\d.]+) ms mean, ([\d.]+) ms worst; ours ([\d.]+) µs mean")
ROW = re.compile(r'^  (.+): ([\d.]+) µs mean, ([\d.]+) µs worst, ([\d.]+) calls a frame, ')


class Table:
    """One framecost file: the whole frame's and the game's drawing's mean and worst in ms, ours in µs, and each path's (mean µs, worst µs,
    calls a frame)."""

    def __init__(self, frames, frame_mean, frame_worst, draw_mean, draw_worst, ours, paths):
        self.frames = frames
        self.frame_mean = frame_mean
        self.frame_worst = frame_worst
        self.draw_mean = draw_mean
        self.draw_worst = draw_worst
        self.ours = ours
        self.paths = paths


def parse(text):
    """A framecost file's text as a Table, or None when it has no heading line."""
    heading = None
    paths = {}
    for line in text.splitlines():
        if heading is None:
            match = HEADING.match(line)
            if match:
                heading = match
            continue
        match = ROW.match(line)
        if match:
            paths[match.group(1)] = (float(match.group(2)), float(match.group(3)), float(match.group(4)))
    if heading is None:
        return None
    return Table(int(heading.group(1)), float(heading.group(2)), float(heading.group(3)), float(heading.group(4)), float(heading.group(5)),
                 float(heading.group(6)), paths)


def read_run(folder):
    """A sweep's tables by scene, in the order measured (scenes.txt, else by name); {} when the folder is missing."""
    if not folder or not os.path.isdir(folder):
        return {}
    names = []
    order = os.path.join(folder, 'scenes.txt')
    if os.path.isfile(order):
        with open(order, encoding='utf-8') as source:
            names = [line.strip() for line in source if line.strip()]
    for name in sorted(os.listdir(folder)):
        scene = name[:-4]
        if name.endswith('.txt') and name != 'scenes.txt' and scene not in names:
            names.append(scene)
    tables = {}
    for scene in names:
        path = os.path.join(folder, scene + '.txt')
        if os.path.isfile(path):
            with open(path, encoding='utf-8') as source:
                table = parse(source.read())
            if table is not None:
                tables[scene] = table
    return tables


def grew(then, now, min_percent=20.0, min_micros=50.0):
    """The paths whose mean grew by more than min_percent and at least min_micros: (name, then mean or None if new, now mean), largest growth first."""
    out = []
    for name, (mean, _worst, _calls) in now.paths.items():
        before = then.paths.get(name)
        old = before[0] if before else 0.0
        if mean - old >= min_micros and mean > old * (1.0 + min_percent / 100.0):
            out.append((name, before[0] if before else None, mean))
    out.sort(key=lambda row: (-(row[2] - (row[1] or 0.0)), row[0]))
    return out


def percent(then, now):
    if then <= 0.0:
        return 'new'
    # Rounded first, so a small fall reads +0%, not -0%.
    return '%+d%%' % round((now - then) / then * 100.0)


def renderer(folder):
    """The renderer a sweep's client drew with (its renderer.txt, perf-sweep.sh writes it), or None when not kept."""
    path = os.path.join(folder, 'renderer.txt') if folder else ''
    if not path or not os.path.isfile(path):
        return None
    with open(path, encoding='utf-8') as source:
        return source.read().strip() or None


def renderer_lines(then, now):
    """A line when the two runs drew with different renderers, or the later one on the CPU: their drawing does not compare."""
    out = []
    if then and now and then != now:
        out.append('renderers differ: %s then, %s now: the drawing and the paths that wait on it do not compare' % (then, now))
    if now and ('llvmpipe' in now or 'softpipe' in now):
        out.append('drawn on the CPU (%s): start the client with VR_GPU=1 for a card\'s numbers (docs/machine.md)' % now)
    return out


def report(then_tables, now_tables, min_percent=20.0, min_micros=50.0):
    """The comparison's lines."""
    out = []
    if not now_tables:
        return ['no sweep to read']
    if not then_tables:
        out.append('no earlier run: this run alone')
    for scene, now in now_tables.items():
        then = then_tables.get(scene)
        if then is None:
            out.append('%s: drawing %.2f ms mean, whole frame %.2f ms mean (frame limit in it), ours %.1f µs mean, %d paths%s' % (
                scene, now.draw_mean, now.frame_mean, now.ours, len(now.paths), '; no earlier run of this scene' if then_tables else ''))
            continue
        out.append('%s: drawing %.2f ms then, %.2f ms now (%s); whole frame %.2f ms then, %.2f ms now (%s, frame limit in it); '
                   'ours %.1f µs then, %.1f µs now (%s)' % (
                       scene, then.draw_mean, now.draw_mean, percent(then.draw_mean, now.draw_mean), then.frame_mean, now.frame_mean,
                       percent(then.frame_mean, now.frame_mean), then.ours, now.ours, percent(then.ours, now.ours)))
        rows = grew(then, now, min_percent, min_micros)
        for name, old, mean in rows:
            calls = now.paths[name][2]
            if old is None:
                out.append('  new  %s: %.1f µs mean (%.2f calls a frame)' % (name, mean, calls))
            else:
                out.append('  grew %s: %.1f -> %.1f µs mean (%s), %.2f -> %.2f calls a frame' % (
                    name, old, mean, percent(old, mean), then.paths[name][2], calls))
        if not rows:
            out.append('  no path grew by more than %g%% and %g µs' % (min_percent, min_micros))
        gone = sorted(name for name in then.paths if name not in now.paths)
        if gone:
            out.append('  not run now (%d): %s' % (len(gone), ', '.join(gone)))
    for scene in then_tables:
        if scene not in now_tables:
            out.append('%s: not measured this run' % scene)
    return out


def main(argv):
    parser = argparse.ArgumentParser(description='Compare two perf sweeps (tools/client-test/perf-sweep.sh).')
    parser.add_argument('then', help='the earlier sweep folder (may be missing)')
    parser.add_argument('now', help='the later sweep folder')
    parser.add_argument('--min-percent', type=float, default=20.0)
    parser.add_argument('--min-micros', type=float, default=50.0)
    args = parser.parse_args(argv)
    for line in renderer_lines(renderer(args.then), renderer(args.now)) + report(read_run(args.then), read_run(args.now), args.min_percent,
                                                                                 args.min_micros):
        print(line)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
