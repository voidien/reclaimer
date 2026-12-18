#!/usr/bin/env python3
"""A perf PR's before and after in one running test client (idea n1202b-framecost-ab-swap-script):

    python3 tools/client-test/ab_swap.py SCENE PATTERN [--rounds N] [--base REF] [--jitter S] [--file PATH]... [--frames F]
    tools/client-test/ab.sh FILE REF N [PATTERN] [FRAMES]     one file, measured where the player stands (framecost-ab)

swaps the base's copy (`git show REF:FILE`, origin/main by default) of every Java file under src/main/java this checkout changed
from REF into the running game (`quick.sh swap`), takes the frame cost of SCENE with `perf-sweep.sh --scenes SCENE`, swaps this
checkout's copy back in and takes it again, for N rounds (4: fewer give no verdict), the side that goes first alternating, so a drift of the game over the
run falls on both alike. Before each sweep it waits a random 0 to S seconds (5): a cost that comes back on a fixed period (a parked
body's safety sweep, every 100 ticks) otherwise falls in step with rounds that each take about as long, and landed in every window of
one side and none of the other, 14 rounds running (2026-12-10). It prints each round's lines of the scene's table matching PATTERN (a Python regular expression, as `grep -E`
takes it: "BodyRenderer:|HeldClient tick"), then for each path the median of the rounds' means and worsts, old and new. The files are
put back as they were in this checkout whatever happens, and the game is left running this checkout's code.

SCENE `here` builds no scene: each side is measured where the player stands with `quick.sh framecost F` (F frames, 300), after the
swap has settled for VR_AB_SETTLE seconds (2) and the jitter. `--file PATH` (again for more) swaps only those files, each one this
checkout changed from REF. The whole frame, the game's drawing and ours (the table's heading) are always taken beside PATTERN's
rows. After the medians, each row's mean over the rounds with its spread (the sample standard deviation), old and new, the change, and
Welch's t against the two-sided 95% bound for its degrees of freedom: "clear" past it, "within the noise" inside it (framecost-ab).

Needs this checkout's test client running (`tools/client-test/quick.sh start`) and what perf-sweep.sh needs. `swap` changes only
method bodies: where the base's copy differs in shape (a method or field added, removed or renamed), `quick.sh swap` refuses, and so
does this, naming it, before any round. A file the base does not have stays as this checkout has it (the old code does not call it);
one this checkout deleted is refused. VR_AB_QUICK and VR_AB_SWEEP name stand-ins for quick.sh and perf-sweep.sh (tools/test_ab_swap.py).
"""
import os
import random
import re
import signal
import time
import statistics
import subprocess
import sys

LINE = re.compile(r"^\s*(?P<path>.+?): (?P<mean>[0-9.]+) µs mean, (?P<worst>[0-9.]+) µs worst")
# The table's heading: "Frame cost over 120 frames (...): the whole frame 8.44 ms mean, 12.51 ms worst; the game's drawing of it 5.48 ms
# mean, 6.75 ms worst; ours 972.8 µs mean (11.52% of the frame), 1510.0 µs worst, in 40 paths". Each part as a row in µs.
HEADING = [("(the whole frame)", re.compile(r"the whole frame ([0-9.]+) ms mean, ([0-9.]+) ms worst"), 1000.0),
           ("(the game's drawing)", re.compile(r"the game's drawing of it ([0-9.]+) ms mean, ([0-9.]+) ms worst"), 1000.0),
           ("(ours)", re.compile(r"; ours ([0-9.]+) µs mean \([^)]*\), ([0-9.]+) µs worst"), 1.0)]
# Student's t, two-sided 95%, by degrees of freedom; a df between two rows takes the smaller df's bound (so 2.04 from 30 on).
# Under this many rounds a side the t bound is so wide that a clear change reads as noise (framecost-ab's own try: a row 18% lower in
# every round, t -8.35, against 12.71 at two rounds a side).
FEWEST_FOR_A_VERDICT = 4

T95 = [(1, 12.71), (2, 4.30), (3, 3.18), (4, 2.78), (5, 2.57), (6, 2.45), (7, 2.36), (8, 2.31), (9, 2.26), (10, 2.23), (12, 2.18),
       (15, 2.13), (20, 2.09), (30, 2.04), (float("inf"), 1.96)]


def git(root, *args):
    return subprocess.run(["git", *args], cwd=root, capture_output=True, text=True, check=True).stdout


def read(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def changed_files(root, base):
    """The Java files under src/main/java this checkout changed from base, its working tree included (a file git does not track yet is
    not one: it stays as it is): [(path, status)]."""
    out = git(root, "diff", "--name-status", "--no-renames", base, "--", "src/main/java")
    files = []
    for line in out.splitlines():
        status, path = line.split("\t", 1)
        if path.endswith(".java"):
            files.append((path, status[0]))
    return files


def rows(table, pattern):
    """The lines of a frame-cost table that match pattern, each (path, mean, worst, the line)."""
    found = []
    for line in table.splitlines():
        m = LINE.match(line)
        if m and re.search(pattern, line):
            found.append((m.group("path"), float(m.group("mean")), float(m.group("worst")), line.strip()))
    return found


def heading(table):
    """The heading's whole frame, drawing and ours, each (path, mean µs, worst µs, the part of the line), as rows() gives them."""
    found = []
    for line in table.splitlines():
        if line.startswith("Frame cost over"):
            for path, pattern, scale in HEADING:
                m = pattern.search(line)
                if m:
                    found.append((path, float(m.group(1)) * scale, float(m.group(2)) * scale, m.group(0).lstrip("; ")))
            break
    return found


def bound(df):
    """The two-sided 95% bound of Student's t for df degrees of freedom (the next smaller df in the table: on the safe side)."""
    last = T95[0][1]
    for d, t in T95:
        if df < d:
            return last
        last = t
    return last


def compare(old, new):
    """Two sides' rounds of one row: (old mean, old spread, new mean, new spread, new - old, Welch's t, the verdict). The spread is the
    sample standard deviation; with fewer than two rounds a side, t is None and the verdict "too few rounds"."""
    mo, mn = statistics.fmean(old), statistics.fmean(new)
    so = statistics.stdev(old) if len(old) > 1 else 0.0
    sn = statistics.stdev(new) if len(new) > 1 else 0.0
    diff = mn - mo
    if len(old) < 2 or len(new) < 2:
        return mo, so, mn, sn, diff, None, "too few rounds"
    vo, vn = so * so / len(old), sn * sn / len(new)
    if vo + vn == 0:
        return mo, so, mn, sn, diff, None, "no change" if diff == 0 else "clear (no spread)"
    t = diff / (vo + vn) ** 0.5
    df = (vo + vn) ** 2 / ((vo * vo / (len(old) - 1) if vo else 0.0) + (vn * vn / (len(new) - 1) if vn else 0.0))
    return mo, so, mn, sn, diff, t, "clear" if abs(t) > bound(df) else "within the noise"


def spread(taken):
    """Lines, per path in the order first seen on both sides: each side's mean over its rounds ± its spread, the change and the verdict."""
    out = []
    paths = []
    for round_rows in taken["old"] + taken["new"]:
        for path, _, _, _ in round_rows:
            if path not in paths:
                paths.append(path)
    for path in paths:
        old = [mean for round_rows in taken["old"] for p, mean, _, _ in round_rows if p == path]
        new = [mean for round_rows in taken["new"] for p, mean, _, _ in round_rows if p == path]
        if not old or not new:
            continue
        mo, so, mn, sn, diff, t, verdict = compare(old, new)
        pct = f" ({100.0 * diff / mo:+.1f}%)" if mo > 0 else ""
        out.append(f"{path}: old {mo:.1f} ± {so:.1f} µs, new {mn:.1f} ± {sn:.1f} µs ({len(old)} and {len(new)} rounds); "
                   f"new - old {diff:+.1f} µs{pct}" + (f", t {t:+.2f}" if t is not None else "") + f": {verdict}")
    return out


def summary(taken):
    """taken: {side: [[(path, mean, worst, line)] a round]}. Lines, per path in the order first seen: each side's median mean and
    worst over its rounds, and the change of the median mean."""
    paths = []
    for side in ("old", "new"):
        for round_rows in taken[side]:
            for path, _, _, _ in round_rows:
                if path not in paths:
                    paths.append(path)
    out = []
    for path in paths:
        medians = {}
        for side in ("old", "new"):
            means = [mean for round_rows in taken[side] for p, mean, _, _ in round_rows if p == path]
            worsts = [worst for round_rows in taken[side] for p, _, worst, _ in round_rows if p == path]
            medians[side] = (statistics.median(means), statistics.median(worsts), len(means)) if means else None
        old, new = medians["old"], medians["new"]
        say = lambda m: f"{m[0]:.1f} µs mean, {m[1]:.1f} µs worst ({m[2]} rounds)" if m else "not seen"
        change = f", mean {100.0 * (new[0] - old[0]) / old[0]:+.0f}%" if old and new and old[0] > 0 else ""
        out.append(f"{path}: old {say(old)}; new {say(new)}{change}")
    return out


def main(argv=None, root=None):
    args = list(sys.argv[1:] if argv is None else argv)
    if args in (["-h"], ["--help"]) or len(args) < 2:
        print((__doc__ or "").strip())
        return 0 if args in (["-h"], ["--help"]) else 2
    rounds, base, jitter, frames, only = FEWEST_FOR_A_VERDICT, "origin/main", 5.0, 300, []
    scene, pattern, rest = args[0], args[1], args[2:]
    while rest:
        if rest[0] == "--rounds" and len(rest) > 1 and rest[1].isdigit() and int(rest[1]) > 0:
            rounds = int(rest[1])
        elif rest[0] == "--base" and len(rest) > 1:
            base = rest[1]
        elif rest[0] == "--jitter" and len(rest) > 1 and re.fullmatch(r"[0-9]+(\.[0-9]+)?", rest[1]):
            jitter = float(rest[1])
        elif rest[0] == "--file" and len(rest) > 1:
            only.append(rest[1])
        elif rest[0] == "--frames" and len(rest) > 1 and rest[1].isdigit() and 0 < int(rest[1]) <= 3600:
            frames = int(rest[1])
        else:
            print(f"ab_swap: unknown argument {rest[0]} (or one without its value); -h prints how it works", file=sys.stderr)
            return 2
        rest = rest[2:]
    if rounds < FEWEST_FOR_A_VERDICT:
        print(f"ab_swap: {rounds} round(s) a side is too few for a verdict: Welch's t then has under {2 * rounds - 2} degrees of freedom "
              f"and a bound of {bound(max(1, 2 * rounds - 2)):.2f} or more, so even a change of a fifth reads as noise; "
              f"--rounds {FEWEST_FOR_A_VERDICT} or more for one (n1218h-idea-ab-few-rounds)")
    try:
        re.compile(pattern)
    except re.error as e:
        print(f"ab_swap: PATTERN {pattern!r} is no regular expression: {e}", file=sys.stderr)
        return 2
    root = root or os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    quick = os.environ.get("VR_AB_QUICK", os.path.join(root, "tools", "client-test", "quick.sh"))
    sweep = os.environ.get("VR_AB_SWEEP", os.path.join(root, "tools", "client-test", "perf-sweep.sh"))
    files = changed_files(root, base)
    if only:
        wanted = [os.path.relpath(os.path.abspath(path), root) if os.path.isabs(path) or os.path.exists(path) else path for path in only]
        missing = [path for path in wanted if path not in [f for f, _ in files]]
        if missing:
            print(f"ab_swap: {', '.join(missing)} is no Java file under src/main/java that this checkout changed from {base}",
                  file=sys.stderr)
            return 2
        files = [(path, status) for path, status in files if path in wanted]
    gone = [path for path, status in files if status == "D"]
    if gone:
        print(f"ab_swap: this checkout deleted {', '.join(gone)}, which the old code needs: it can't be swapped", file=sys.stderr)
        return 2
    swapped = [path for path, status in files if status != "A"]
    if not swapped:
        print(f"ab_swap: no Java file under src/main/java differs from {base} but files it lacks: nothing to swap", file=sys.stderr)
        return 2
    new = {path: read(os.path.join(root, path)) for path in swapped}
    old = {path: git(root, "show", f"{base}:{path}") for path in swapped}
    added = [path for path, status in files if status == "A"]
    print(f"ab_swap: {len(swapped)} file(s) swapped between {base} and this checkout: {', '.join(swapped)}"
          + (f"; {len(added)} new file(s) stay: {', '.join(added)}" if added else ""))

    def put(side):
        for path in swapped:
            with open(os.path.join(root, path), "w", encoding="utf-8") as f:
                f.write((old if side == "old" else new)[path])
        done = subprocess.run([quick, "swap"], cwd=root, capture_output=True, text=True)
        if done.returncode != 0:
            tail = "\n".join((done.stdout + done.stderr).strip().splitlines()[-6:])
            raise RuntimeError(f"`quick.sh swap` to the {side} code failed:\n{tail}")

    # A SIGTERM or SIGHUP (a Bash timeout sends one) ends the run as Ctrl-C does, through the finally that puts the files back.
    for sig in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(sig, lambda number, frame: sys.exit(128 + number))
    settle = float(os.environ.get("VR_AB_SETTLE", "2"))
    taken = {"old": [], "new": []}
    status = 0
    try:
        for n in range(rounds):
            for side in (("old", "new") if n % 2 == 0 else ("new", "old")):
                put(side)
                if scene == "here":
                    time.sleep(settle)
                time.sleep(random.uniform(0.0, jitter))
                if scene == "here":
                    table_path = os.path.join(root, "build", "ab", f"{n + 1}-{side}.txt")
                    if os.path.exists(table_path):
                        os.remove(table_path)
                    ran = subprocess.run([quick, "framecost", str(frames), table_path], cwd=root, capture_output=True, text=True)
                else:
                    ran = subprocess.run([sweep, "--scenes", scene], cwd=root, capture_output=True, text=True)
                    table_path = os.path.join(root, "build", "perf-sweep", "last", scene + ".txt")
                if ran.returncode != 0 or not os.path.isfile(table_path):
                    tail = "\n".join((ran.stdout + ran.stderr).strip().splitlines()[-6:])
                    raise RuntimeError(f"the measurement {'here' if scene == 'here' else 'of ' + scene} with the {side} code failed:\n{tail}")
                table = read(table_path)
                found = heading(table) + rows(table, pattern)
                taken[side].append(found)
                print(f"round {n + 1}, {side}:")
                for _, _, _, line in found:
                    print(f"  {line}")
                if not found:
                    print(f"  (no line matches {pattern!r})")
    except RuntimeError as e:
        print(f"ab_swap: {e}", file=sys.stderr)
        status = 1
    finally:
        try:
            put("new")
        except RuntimeError as e:
            print(f"ab_swap: the files are this checkout's again, but the game may still run the old code: {e}", file=sys.stderr)
            status = 1
    if taken["old"] or taken["new"]:
        print("medians:")
        for line in summary(taken):
            print(f"  {line}")
        print("means and spread:")
        for line in spread(taken):
            print(f"  {line}")
    return status


if __name__ == "__main__":
    sys.exit(main())
