#!/usr/bin/env python3
"""The summary of a before/after perf check (tools/perf-ab.sh): per bench case and per sweep scene, each side's mean over its runs, the
spread (lowest to highest, and the standard deviation), the change, and a verdict that says "faster" or "slower" only when the two sides'
runs do not overlap at all, else "within noise". A side whose runs fall into two clusters is flagged "bimodal" (a run of 2026-12-15 read
2.0 ms or 2.4 ms a tick in the 43-ship case, never between, and a mean of the two looked like a regression).

    python3 tools/perf_ab.py OUT              OUT is perf-ab.sh's run folder: before/ and after/, each with bench-N.log, sweep-N/
                                              and stress-N/ (--stress: display-stress.sh's CASE-frame.txt tables)
    python3 tools/perf_ab.py --order N        the sides' order for N runs a side, one a line: before after after before before after ...
    python3 tools/perf_ab.py --from-history [--machine NAME] [--dirty] BEFORE AFTER [OUT]
                                              the bench half from the bench history (void-reclaimer-bench.jsonl, bench_report.py
                                              --record), every run of this machine (or NAME) at each commit; OUT's sweeps beside it

--from-history costs nothing: every tools/bench.sh run (perf-ab's, CI's, the weekly bench's) lands in the history under its commit, so two
commits that both have runs compare at once. A run is the lines of one bench.sh run (one time, one commit); runs made with uncommitted
changes under src/ or tools/ ("dirty") are left out unless --dirty. A side with fewer than two runs is named, with how to add runs. The
history's runs were made at different times, not in turns, so drift over days is not cancelled as perf-ab.sh's ABBA order cancels it.

The bench logs are read with tools/bench_report.py's parse() (tick, Sable physics, ship layer and the parked case's held ticks, ms a tick)
and the sweeps with tools/client-test/perf_diff.py's read_run() (the game's drawing, ms a frame, not the whole frame, which holds the
frame limiter's wait; and our code's share, µs a frame). The order (ABBA, then again) puts each side first as often as last, so a machine
that warms up or slows down over the hour moves both sides alike.

The display stress (perf-ab.sh --stress) is read from each case's /vrclient framecost table: the AR stage and its builds and uploads, mean
and worst, µs a frame. A table without the AR stage (nothing drawn) leaves its case out of that run; builds or uploads that did not run in
its frames count as 0 (the layer did not change), and a row that is 0 in every run of both sides is left out. Each case also has the game's drawing of the
frame (ms, mean and worst), the whole cost the case adds.
"""
import json
import math
import os
import re
import subprocess
import statistics
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.join(HERE, 'client-test'))
import bench_report  # noqa: E402
import perf_diff  # noqa: E402

SIDES = ('before', 'after')
# What is summed up of a bench case: (bench_report's key, the row's name, the unit).
BENCH = (('tick_mean', 'tick', 'ms'), ('physics_mean', 'physics', 'ms'), ('layer_mean', 'layer', 'ms'), ('held_mean', 'held', 'ms'))
# A gap between two clusters counts when it is at least this share of the mean (a 0.001 ms gap in a steady number is not two modes)
# and at least GAP_TIMES each cluster's own spread.
GAP_SHARE = 0.03
GAP_TIMES = 2.0
# The display stress's rows: (the path in a framecost table, the row's name). Each gives a mean and a worst row.
STRESS = (('render/ar/ArRenderer stage', 'AR stage'), ('render/ar/ArRenderer builds in stage', 'AR builds'),
          ('render/ar/ArRenderer uploads in stage', 'AR uploads'))
STRESS_CASES = ('none', 'tris', 'shapes', 'moving')
# The game's drawing of the frame (ms, the header's), kept beside the AR rows: the whole cost a case adds, the AR stage's included.
DRAWING = 'drawing'


def order(runs):
    """The sides in the order they run: ABBA for each two runs, so each side goes first as often as last."""
    out = []
    for i in range(runs):
        out.extend(SIDES if i % 2 == 0 else reversed(SIDES))
    return out


def spread(values):
    """(mean, lowest, highest, standard deviation) of a side's runs; the deviation is 0 for one run."""
    return (statistics.fmean(values), min(values), max(values), statistics.stdev(values) if len(values) > 1 else 0.0)


def bimodal(values):
    """Whether the runs fall into two clusters: the widest gap between neighbours, with at least two runs each side of it, is at least
    GAP_SHARE of the mean and GAP_TIMES the spread inside either cluster. Fewer than four runs never are."""
    if len(values) < 4:
        return False
    ordered = sorted(values)
    mean = statistics.fmean(ordered)
    best = None
    for i in range(2, len(ordered) - 1):
        gap = ordered[i] - ordered[i - 1]
        if best is None or gap > best[0]:
            best = (gap, i)
    gap, i = best
    low, high = ordered[:i], ordered[i:]
    inner = max(low[-1] - low[0], high[-1] - high[0])
    return gap >= GAP_SHARE * abs(mean) and gap >= GAP_TIMES * inner and gap > 0


def chance(before, after):
    """How often runs with no real change split clean in one given direction by chance alone: 1 in C(n+m, n), every order of the n+m
    runs being as likely. Three runs a side split so one time in 20, so a table of 40 rows shows about two such splits each way."""
    return 1.0 / math.comb(len(before) + len(after), len(before))


def verdict(before, after):
    """'faster' when every after run is below every before run, 'slower' when every one is above, each with how often chance alone
    splits so ('1 in 20 by chance' at three runs a side), else 'within noise'; 'too few runs' with fewer than two a side (one run each
    has no spread to stand clear of)."""
    if len(before) < 2 or len(after) < 2:
        return 'too few runs'
    odds = '(1 in %d by chance)' % round(1.0 / chance(before, after))
    if max(after) < min(before):
        return 'faster ' + odds
    if min(after) > max(before):
        return 'slower ' + odds
    return 'within noise'


def row(name, unit, before, after):
    """One line of the table, or None when a side has no runs."""
    if not before or not after:
        side = 'before' if not before else 'after'
        return '%-34s not measured %s' % (name, side)
    b, a = spread(before), spread(after)
    change = a[0] - b[0]
    share = '%+.0f%%' % (change / b[0] * 100.0) if b[0] else 'new'
    precision = 1 if unit == 'µs' else 3

    def side(s, n):
        return '%.*f (%.*f-%.*f sd %.*f, n%d)' % (precision, s[0], precision, s[1], precision, s[2], precision, s[3], n)

    flags = [s for s, values in zip(SIDES, (before, after)) if bimodal(values)]
    return '%-34s %s -> %s  %+.*f %s (%s)  %s%s' % (
        name + ' ' + unit, side(b, len(before)), side(a, len(after)), precision, change, unit, share, verdict(before, after),
        '  bimodal: ' + ', '.join(flags) if flags else '')


def runs_of(folder, prefix):
    """The run files or folders of one kind in a side's folder, by run number."""
    if not os.path.isdir(folder):
        return []
    named = []
    for name in os.listdir(folder):
        stem = name[:-4] if name.endswith('.log') else name
        if stem.startswith(prefix + '-') and stem[len(prefix) + 1:].isdigit():
            named.append((int(stem[len(prefix) + 1:]), os.path.join(folder, name)))
    return [path for _, path in sorted(named)]


def stress_paths(text):
    """{path: (mean µs, worst µs)} of a framecost table's path lines ('  render/x stage: 81.6 µs mean, 501.3 µs worst, ...'); a path
    timed in ms is turned into µs. None when the text is no framecost table."""
    if 'Frame cost over' not in text:
        return None
    paths = {}
    drawing = re.search(r"the game's drawing of it ([0-9.]+) ms mean, ([0-9.]+) ms worst", text)
    if drawing:
        paths[DRAWING] = (float(drawing.group(1)), float(drawing.group(2)))
    for line in text.splitlines():
        match = re.match(r'^  (.+?): ([0-9.]+) (µs|ms) mean, ([0-9.]+) (µs|ms) worst', line)
        if match:
            scale = (1000.0 if match.group(3) == 'ms' else 1.0, 1000.0 if match.group(5) == 'ms' else 1.0)
            paths[match.group(1)] = (float(match.group(2)) * scale[0], float(match.group(4)) * scale[1])
    return paths


def read_stress(folder):
    """{case: {row name: (mean, worst)}} of one stress run's folder (CASE-frame.txt each). A case whose table has no AR stage drew
    nothing and is left out; its builds and uploads count 0 when they did not run. `none` keeps its rows at 0."""
    cases = {}
    for case in STRESS_CASES:
        path = os.path.join(folder, case + '-frame.txt')
        if not os.path.isfile(path):
            continue
        with open(path, encoding='utf-8', errors='replace') as source:
            paths = stress_paths(source.read())
        if paths is None or (case != 'none' and STRESS[0][0] not in paths):
            continue
        cases[case] = {label: paths.get(key, (0.0, 0.0)) for key, label in STRESS}
        if DRAWING in paths:
            cases[case][DRAWING] = paths[DRAWING]
    return cases


def collect(out):
    """{side: (bench runs, sweep runs, stress runs)}: each bench run bench_report.parse()'s cases, each sweep run perf_diff.read_run()'s
    tables, each stress run read_stress()'s cases."""
    data = {}
    for side in SIDES:
        folder = os.path.join(out, side)
        benches = []
        for path in runs_of(folder, 'bench'):
            with open(path, encoding='utf-8', errors='replace') as source:
                cases = bench_report.parse(source.read())
            if cases:
                benches.append(cases)
        sweeps = [tables for tables in (perf_diff.read_run(path) for path in runs_of(folder, 'sweep')) if tables]
        stresses = [cases for cases in (read_stress(path) for path in runs_of(folder, 'stress') if os.path.isdir(path)) if cases]
        data[side] = (benches, sweeps, stresses)
    return data


def names(runs):
    """The keys of a list of dicts, in the order first seen."""
    seen = []
    for run in runs:
        for key in run:
            if key not in seen:
                seen.append(key)
    return seen


def report(data):
    """The table's lines, then how many rows split clean and how many chance alone would."""
    out = []
    pairs = []

    def add(name, unit, before, after):
        pairs.append((before, after))
        out.append(row(name, unit, before, after))
    (b_bench, b_sweep, b_stress), (a_bench, a_sweep, a_stress) = data['before'], data['after']
    if b_bench or a_bench:
        out.append('Server ticks (tools/bench.sh), %d runs before, %d after:' % (len(b_bench), len(a_bench)))
        for case in names(b_bench + a_bench):
            for key, label, unit in BENCH:
                before = [run[case][key] for run in b_bench if key in run.get(case, {})]
                after = [run[case][key] for run in a_bench if key in run.get(case, {})]
                if before or after:
                    add('%s %s' % (case, label), unit, before, after)
    if b_sweep or a_sweep:
        out.append('Frames (perf-sweep.sh), %d runs before, %d after; the drawing, not the whole frame (the limiter waits in it):' % (
            len(b_sweep), len(a_sweep)))
        for scene in names(b_sweep + a_sweep):
            for label, unit, get in (('drawing', 'ms', lambda t: t.draw_mean), ('ours', 'µs', lambda t: t.ours)):
                before = [get(run[scene]) for run in b_sweep if scene in run]
                after = [get(run[scene]) for run in a_sweep if scene in run]
                add('%s %s' % (scene, label), unit, before, after)
    if b_stress or a_stress:
        out.append('Display stress (display-stress.sh, /vrclient framecost), %d runs before, %d after; the AR rows µs a frame, the drawing ms:' % (
            len(b_stress), len(a_stress)))
        for case in [c for c in STRESS_CASES if any(c in run for run in b_stress + a_stress)]:
            for label, unit in [(DRAWING, 'ms')] + [(label, 'µs') for _, label in STRESS]:
                for index, kind in enumerate(('mean', 'worst')):
                    before = [run[case][label][index] for run in b_stress if label in run.get(case, {})]
                    after = [run[case][label][index] for run in a_stress if label in run.get(case, {})]
                    # A path that ran in no frame on either side (no builds while nothing changes) is no row.
                    if any(before + after):
                        add('%s %s %s' % (case, label, kind), unit, before, after)
    measured = [(before, after) for before, after in pairs if len(before) >= 2 and len(after) >= 2]
    if measured:
        split = sum(1 for before, after in measured if verdict(before, after).startswith(('faster', 'slower')))
        expected = sum(2.0 * chance(before, after) for before, after in measured)
        out.append('%d of %d rows read faster or slower; chance alone makes about %.1f of them so: a lone one is a reason to run more, '
                   'not a finding' % (split, len(measured), expected))
    if not out:
        out.append('nothing measured: no bench-N.log, sweep-N/ or stress-N/ with numbers under before/ or after/')
    return out


def history_runs(path, machine, sha, dirty=False):
    """(runs, left out): the history's bench runs of one machine at one commit, oldest first, each {case: numbers} as parse() gives a
    log's, with the times; and how many dirty runs were left out. A history line's sha is a short hash: it matches a full one it begins."""
    runs, dropped = {}, set()
    for row in bench_report.read_history(path, machine):
        short = str(row.get('sha', ''))
        if not short or not sha.startswith(short):
            continue
        key = (row.get('time', ''), short)
        if row.get('dirty') and not dirty:
            dropped.add(key)
            continue
        numbers = {name: row[name] for name in bench_report.NUMBERS if isinstance(row.get(name), (int, float))}
        runs.setdefault(key, {})[row.get('case', '?')] = numbers
    return [(key[0], runs[key]) for key in sorted(runs)], len(dropped)


def from_history(path, machine, shas, dirty=False, out=None):
    """The table's lines for two commits' history runs, with OUT's sweeps when given; a line first for each side, and a hint for a side
    with too few runs."""
    benches, lines = {}, []
    for side, sha in zip(SIDES, shas):
        runs, dropped = history_runs(path, machine, sha, dirty)
        benches[side] = [cases for _, cases in runs]
        when = ' (%s to %s)' % (runs[0][0][:16], runs[-1][0][:16]) if runs else ''
        left = ', %d dirty left out (--dirty counts them)' % dropped if dropped else ''
        lines.append('%s %s: %d bench run%s in the history on %s%s%s' % (side, sha[:10], len(runs), '' if len(runs) == 1 else 's',
                                                                       machine, when, left))
        if len(runs) < 2:
            lines.append('  too few runs to compare (two a side at least, three for a verdict worth reading): run tools/bench.sh in a clean '
                         'worktree at %s, or tools/perf-ab.sh --bench-only --runs 3 BEFORE AFTER, which adds its runs to the history' % sha[:10])
    sweeps = collect(out) if out else {side: ([], [], []) for side in SIDES}
    lines.extend(report({side: (benches[side], sweeps[side][1], sweeps[side][2]) for side in SIDES}))
    return lines


def resolve(ref):
    """The full hash of a git ref, or None."""
    done = subprocess.run(['git', 'rev-parse', '--verify', '--quiet', ref + '^{commit}'], capture_output=True, text=True, cwd=HERE)
    return done.stdout.strip() or None


def history_main(argv):
    machine, dirty, rest = bench_report.machine(), False, []
    args = list(argv)
    while args:
        arg = args.pop(0)
        if arg == '--machine' and args:
            machine = args.pop(0)
        elif arg == '--dirty':
            dirty = True
        elif arg.startswith('-'):
            print(__doc__.strip(), file=sys.stderr)
            return 2
        else:
            rest.append(arg)
    if len(rest) not in (2, 3):
        print(__doc__.strip(), file=sys.stderr)
        return 2
    shas = []
    for ref in rest[:2]:
        sha = resolve(ref)
        if sha is None:
            print('no commit %s' % ref, file=sys.stderr)
            return 2
        shas.append(sha)
    if shas[0] == shas[1]:
        print('%s and %s are the same commit' % tuple(rest[:2]), file=sys.stderr)
        return 2
    lines = from_history(bench_report.history_path(), machine, shas, dirty, rest[2] if len(rest) == 3 else None)
    for line in lines:
        print(line)
    return 2 if any(line.startswith('nothing measured') for line in lines) else 0


def main(argv):
    if argv and argv[0] == '--from-history':
        return history_main(argv[1:])
    if len(argv) == 2 and argv[0] == '--order' and argv[1].isdigit() and int(argv[1]) > 0:
        print('\n'.join(order(int(argv[1]))))
        return 0
    if len(argv) != 1 or argv[0].startswith('-'):
        print(__doc__.strip(), file=sys.stderr)
        return 2
    out = argv[0]
    for name in ('refs.txt', 'order.txt'):
        path = os.path.join(out, name)
        if os.path.isfile(path):
            with open(path, encoding='utf-8') as source:
                print(name[:-4] + ': ' + ' '.join(source.read().split()))
    data = collect(out)
    lines = report(data)
    for line in lines:
        print(line)
    return 2 if lines[0].startswith('nothing measured') else 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
