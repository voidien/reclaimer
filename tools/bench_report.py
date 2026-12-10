#!/usr/bin/env python3
"""Prints the ship-cost bench (ShipCostBench) beside this machine's baseline, from a GameTest log, and keeps a dated history of its runs.

    python3 tools/bench_report.py [LOG] [--record]     LOG is build/gametest-main.log by default
    python3 tools/bench_report.py --history [N] [--machine NAME]

Reads the "BENCH <case>:" lines the bench logs (TickCostBench's parked big bodies as the case "parked", with its bodies' held ticks,
ms a tick for all of them, as "held"; and debug tickcost's report, which every case logs, as a line under each case naming its three
costliest handlers), and tools/bench-baseline.json, which holds one baseline for each machine, under the
machine's host name as the run log names it (tools/run_log.py): the T14's numbers say nothing about the Omen's. A machine with no baseline
gets its numbers printed alone, and a line saying so. A mean that is more than a third above the baseline's (and by more than a floor, so a
tiny number's noise does not count) is marked "look": that is the rule the baseline's note gives for a second look. A maximum is one tick
of 200 and is only printed. This only reports: its status is 0 whatever it finds, and 2 when the log has no bench lines at all, so a run
that did not bench says so.

--record (tools/bench.sh passes it after a run of the cases, not with --report) also appends the run to the history: one JSON line for each
case, with the time, the commit, the branch, the machine and the case's numbers, in void-reclaimer-bench.jsonl in the repository's common
git directory, beside the run log, so every worktree shares it and no checkout tracks it. Appending never fails a report. VR_BENCH_HISTORY
moves the file (the tool's own test uses it). --history prints the last N runs (5 by default) of each case for this machine, or for NAME.
"""
import fcntl
import json
import os
import re
import socket
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
BASELINE = os.path.join(HERE, "bench-baseline.json")
FLOOR_MS = 0.05
RISE = 1.0 / 3.0

# A case whose bench name is more than a word, under the short name the report and the baseline give it: TickCostBench's parked big
# bodies (n1201d-bench-parked-baseline), whose lines come through the same readout as ShipCostBench's, under the name it logs them by.
NAMED = {"parked big bodies": "parked"}
CASE = r"BENCH (?P<case>" + "|".join(re.escape(name) for name in NAMED) + r"|\w+):"
COST = re.compile(
    CASE + r" Ship cost over the last \d+ ticks: tick (?P<tick_mean>[\d.]+) ms mean, (?P<tick_max>[\d.]+) max; "
    r"Sable physics (?P<physics_mean>[\d.]+) ms mean, (?P<physics_max>[\d.]+) max.*?the ship layer (?P<layer_mean>[\d.]+) ms mean")
LOADED = re.compile(CASE + r" Ships loaded: (?P<ships>\d+), (?P<blocks>\d+) blocks in all")
# The parked bench's own number: its bodies' held ticks (Holds.travel), ms a tick for all of them, the cost the bench is there for.
HELD = re.compile(CASE + r" held ticks: .*?; (?P<held_mean>[\d.]+) ms a tick for all")
# debug tickcost's rows, as every case logs them since n1201c-bench-reads-tickcost: its header starts a case's rows afresh (a case
# logged twice keeps its last run), and each handler's row gives its mean. The rows by block entity or entity type are left out: a handler
# run inside one is in both.
TICK_COST = re.compile(CASE + r" Tick cost over \d+ ticks:")
HANDLER = re.compile(CASE + r"   (?P<handler>[^:]+): (?P<mean>[\d.]+) ms mean, [\d.]+ ms worst, [\d.]+ calls a tick")
TYPE_ROWS = ("block entity ", "entity ")
COSTLIEST = 3
MEANS = ("tick_mean", "physics_mean", "layer_mean", "held_mean")
NUMBERS = ("ships", "blocks", "tick_mean", "tick_max", "physics_mean", "physics_max", "layer_mean", "held_mean")


def parse(text):
    """The cases in a log: each a dict of its numbers. A case logged twice keeps its last run."""
    cases = {}
    for line in text.splitlines():
        for pattern in (COST, HELD):
            found = pattern.search(line)
            if found:
                numbers = found.groupdict()
                case = NAMED.get(numbers.pop("case"), found["case"])
                cases.setdefault(case, {}).update({key: float(value) for key, value in numbers.items()})
                break
        else:
            found = LOADED.search(line)
            if found:
                cases.setdefault(NAMED.get(found["case"], found["case"]), {}).update(ships=int(found["ships"]), blocks=int(found["blocks"]))
    return cases


def handlers(text):
    """Each case's handlers from debug tickcost's report: {case: {handler: ms a tick, the mean}}. A case logged twice keeps its last run."""
    out = {}
    for line in text.splitlines():
        found = TICK_COST.search(line)
        if found:
            out[NAMED.get(found["case"], found["case"])] = {}
            continue
        found = HANDLER.search(line)
        if found and not found["handler"].startswith(TYPE_ROWS):
            out.setdefault(NAMED.get(found["case"], found["case"]), {})[found["handler"]] = float(found["mean"])
    return out


def costliest(rows):
    """The line under a case naming its costliest handlers, the largest mean first, or None when it timed none."""
    if not rows:
        return None
    top = sorted(rows.items(), key=lambda row: (-row[1], row[0]))[:COSTLIEST]
    return "  costliest handlers, ms a tick: {} (of {} timed)".format(", ".join(f"{name} {mean:.3f}" for name, mean in top), len(rows))


def held(now, base=None):
    """The held ticks' part of a report line, when the case logs them (the parked bench), with the baseline's beside it when it has one."""
    if "held_mean" not in now:
        return ""
    if base is None or "held_mean" not in base:
        return " | held {:.3f}".format(now["held_mean"])
    return " | held {:.3f} ({:.3f})".format(now["held_mean"], base["held_mean"])


def machine():
    """This machine's name, as the run log (tools/run_log.py) writes it."""
    return socket.gethostname()


def baseline_for(data, name):
    """The cases of one machine's baseline in the parsed tools/bench-baseline.json, or None when that machine has none."""
    entry = data.get("machines", {}).get(name)
    return entry["cases"] if entry else None


def looks(now, base):
    """The means of a case that rose by more than a third and by more than the floor."""
    return [key for key in MEANS if key in now and key in base and now[key] - base[key] > FLOOR_MS and now[key] > base[key] * (1 + RISE)]


def lines(cases, baseline, costs=None):
    """One line a case, in the baseline's order, then any case the baseline lacks. An empty baseline prints the numbers alone. A case
    with handlers in costs (handlers()) gets a line under it naming its costliest."""
    out = []
    for name in list(baseline) + [name for name in cases if name not in baseline]:
        now, base = cases.get(name), baseline.get(name)
        if now is None:
            out.append(f"bench {name:9} not run")
            continue
        if base is None:
            out.append("bench {:9} {:>2} ships {:>5} blocks | tick {:.2f} | physics {:.2f} | layer {:.3f}{}  (no baseline)".format(
                name, int(now.get("ships", 0)), int(now.get("blocks", 0)), now.get("tick_mean", 0), now.get("physics_mean", 0),
                now.get("layer_mean", 0), held(now)))
        else:
            flagged = looks(now, base)
            out.append("bench {:9} {:>2} ships {:>5} blocks | tick {:.2f} ({:.2f}) | physics {:.2f} ({:.2f}) | layer {:.3f} ({:.3f}){}{}".format(
                name, int(now.get("ships", 0)), int(now.get("blocks", 0)), now.get("tick_mean", 0), base["tick_mean"], now.get("physics_mean", 0),
                base["physics_mean"], now.get("layer_mean", 0), base["layer_mean"], held(now, base),
                "  look: " + ", ".join(flagged) if flagged else ""))
        under = costliest((costs or {}).get(name))
        if under:
            out.append(under)
    return out


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True, cwd=ROOT).stdout.strip()


def history_path():
    return os.environ.get("VR_BENCH_HISTORY") or os.path.join(git("rev-parse", "--path-format=absolute", "--git-common-dir"),
                                                              "void-reclaimer-bench.jsonl")


def records(cases, name, sha, branch, dirty, when):
    """The history's lines for one run: one a case, each with the run's time, commit, branch and machine."""
    return [dict({"time": when, "sha": sha, "branch": branch, "dirty": dirty, "machine": name, "case": case},
                 **{key: numbers[key] for key in NUMBERS if key in numbers}) for case, numbers in cases.items()]


def record(cases):
    """Appends this run to the history. Any error is printed and swallowed: the report matters more than its line."""
    try:
        rows = records(cases, machine(), git("rev-parse", "--short=10", "HEAD"), git("rev-parse", "--abbrev-ref", "HEAD"),
                       bool(git("status", "--porcelain", "--", "src", "tools", "build.gradle", "gradle.properties")),
                       time.strftime("%Y-%m-%dT%H:%M:%S%z"))
        target = history_path()
        with open(target, "a") as handle:
            fcntl.flock(handle, fcntl.LOCK_EX)
            handle.write("".join(json.dumps(row) + "\n" for row in rows))
        print(f"bench: {len(rows)} cases added to the history, {target}")
    except Exception as error:  # a history line must never fail a run
        print(f"bench: not added to the history: {error}", file=sys.stderr)


def read_history(path, name):
    """The history's lines of one machine, oldest first. A line that is not JSON is skipped; a missing file is an empty history."""
    kept = []
    try:
        with open(path) as handle:
            for raw in handle:
                try:
                    row = json.loads(raw)
                except ValueError:
                    continue
                if row.get("machine") == name:
                    kept.append(row)
    except OSError:
        pass
    return kept


def history_lines(rows, baseline, count):
    """The last COUNT runs of each case, newest last, each marked "look" against the baseline as a report would be."""
    cases = {}
    for row in rows:
        cases.setdefault(row["case"], []).append(row)
    out = []
    for case in list(baseline) + sorted(name for name in cases if name not in baseline):
        runs = cases.get(case, [])[-count:]
        base = baseline.get(case)
        out.append(f"{case}: {len(runs)} runs" + (" (baseline tick {tick_mean:.2f} | physics {physics_mean:.2f} | layer {layer_mean:.3f}"
                                                   .format(**base) + held(base) + ")" if base else " (no baseline)"))
        for run in runs:
            flagged = looks(run, base) if base else []
            out.append("  {} {:10}{} | tick {:.2f} | physics {:.2f} | layer {:.3f}{}{}".format(
                run["time"][:16].replace("T", " "), run["sha"], "" if run.get("branch") in (None, "HEAD", "main") else " " + run["branch"],
                run.get("tick_mean", 0), run.get("physics_mean", 0), run.get("layer_mean", 0), held(run),
                "  look: " + ", ".join(flagged) if flagged else ""))
    return out


def show_history(argv):
    count = 5
    rest = [arg for arg in argv if arg != "--history"]
    name = machine()
    if "--machine" in rest:
        at = rest.index("--machine")
        name = rest[at + 1]
        rest = rest[:at] + rest[at + 2:]
    if rest:
        count = int(rest[0])
    path = history_path()
    rows = read_history(path, name)
    with open(BASELINE) as handle:
        baseline = baseline_for(json.load(handle), name) or {}
    print(f"bench history of {name}, the last {count} runs of each case, ms a tick, in {path}")
    if not rows:
        print(f"bench: no runs of {name} in the history yet")
        return 0
    print("\n".join(history_lines(rows, baseline, count)))
    return 0


def main(argv):
    if "--history" in argv:
        return show_history(argv[1:])
    args = [arg for arg in argv[1:] if arg != "--record"]
    log = args[0] if args else os.path.join(ROOT, "build", "gametest-main.log")
    with open(log, errors="replace") as handle:
        text = handle.read()
    cases = parse(text)
    if not cases:
        print("bench: no BENCH lines in " + log)
        return 2
    with open(BASELINE) as handle:
        data = json.load(handle)
    name = machine()
    baseline = baseline_for(data, name)
    if baseline is None:
        print(f"bench: no baseline for this machine ({name}); tools/bench-baseline.json has one for: {', '.join(data.get('machines', {}))}. "
              "The numbers are printed alone, and nothing is marked")
        baseline = {}
    print("bench: ship cost over the last 200 ticks, ms a tick, now" + (f" ({name}'s baseline)" if baseline else ""))
    print("\n".join(lines(cases, baseline, handlers(text))))
    if "--record" in argv:
        record(cases)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
