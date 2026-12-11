#!/usr/bin/env python3
"""A perf PR's before and after in one running test client (idea n1202b-framecost-ab-swap-script):

    python3 tools/client-test/ab_swap.py SCENE PATTERN [--rounds N] [--base REF] [--jitter S]

swaps the base's copy (`git show REF:FILE`, origin/main by default) of every Java file under src/main/java this checkout changed
from REF into the running game (`quick.sh swap`), takes the frame cost of SCENE with `perf-sweep.sh --scenes SCENE`, swaps this
checkout's copy back in and takes it again, for N rounds (3), the side that goes first alternating, so a drift of the game over the
run falls on both alike. Before each sweep it waits a random 0 to S seconds (5): a cost that comes back on a fixed period (a parked
body's safety sweep, every 100 ticks) otherwise falls in step with rounds that each take about as long, and landed in every window of
one side and none of the other, 14 rounds running (2026-12-10). It prints each round's lines of the scene's table matching PATTERN (a Python regular expression, as `grep -E`
takes it: "BodyRenderer:|HeldClient tick"), then for each path the median of the rounds' means and worsts, old and new. The files are
put back as they were in this checkout whatever happens, and the game is left running this checkout's code.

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
    rounds, base, jitter = 3, "origin/main", 5.0
    scene, pattern, rest = args[0], args[1], args[2:]
    while rest:
        if rest[0] == "--rounds" and len(rest) > 1 and rest[1].isdigit() and int(rest[1]) > 0:
            rounds = int(rest[1])
        elif rest[0] == "--base" and len(rest) > 1:
            base = rest[1]
        elif rest[0] == "--jitter" and len(rest) > 1 and re.fullmatch(r"[0-9]+(\.[0-9]+)?", rest[1]):
            jitter = float(rest[1])
        else:
            print(f"ab_swap: unknown argument {rest[0]} (or one without its value); -h prints how it works", file=sys.stderr)
            return 2
        rest = rest[2:]
    try:
        re.compile(pattern)
    except re.error as e:
        print(f"ab_swap: PATTERN {pattern!r} is no regular expression: {e}", file=sys.stderr)
        return 2
    root = root or os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    quick = os.environ.get("VR_AB_QUICK", os.path.join(root, "tools", "client-test", "quick.sh"))
    sweep = os.environ.get("VR_AB_SWEEP", os.path.join(root, "tools", "client-test", "perf-sweep.sh"))
    files = changed_files(root, base)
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
    taken = {"old": [], "new": []}
    status = 0
    try:
        for n in range(rounds):
            for side in (("old", "new") if n % 2 == 0 else ("new", "old")):
                put(side)
                time.sleep(random.uniform(0.0, jitter))
                ran = subprocess.run([sweep, "--scenes", scene], cwd=root, capture_output=True, text=True)
                table_path = os.path.join(root, "build", "perf-sweep", "last", scene + ".txt")
                if ran.returncode != 0 or not os.path.isfile(table_path):
                    tail = "\n".join((ran.stdout + ran.stderr).strip().splitlines()[-6:])
                    raise RuntimeError(f"the sweep of {scene} with the {side} code failed:\n{tail}")
                found = rows(read(table_path), pattern)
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
    return status


if __name__ == "__main__":
    sys.exit(main())
