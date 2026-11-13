#!/usr/bin/env python3
"""Prints the ship-cost bench (ShipCostBench) beside its baseline, from a GameTest log.

    python3 tools/bench_report.py [LOG]        LOG is build/gametest-main.log by default

Reads the "BENCH <case>:" lines the bench logs, and tools/bench-baseline.json. A mean that is more than a third above the baseline's (and
by more than a floor, so a tiny number's noise does not count) is marked "look": that is the rule the baseline's note gives for a second
look. A maximum is one tick of 200 and is only printed. This only reports: its status is 0 whatever it finds, and 2 when the log has no
bench lines at all, so a run that did not bench says so.
"""
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
BASELINE = os.path.join(HERE, "bench-baseline.json")
FLOOR_MS = 0.05
RISE = 1.0 / 3.0

COST = re.compile(
    r"BENCH (?P<case>\w+): Ship cost over the last \d+ ticks: tick (?P<tick_mean>[\d.]+) ms mean, (?P<tick_max>[\d.]+) max; "
    r"Sable physics (?P<physics_mean>[\d.]+) ms mean, (?P<physics_max>[\d.]+) max.*?the ship layer (?P<layer_mean>[\d.]+) ms mean")
LOADED = re.compile(r"BENCH (?P<case>\w+): Ships loaded: (?P<ships>\d+), (?P<blocks>\d+) blocks in all")
MEANS = ("tick_mean", "physics_mean", "layer_mean")


def parse(text):
    """The cases in a log: each a dict of its numbers. A case logged twice keeps its last run."""
    cases = {}
    for line in text.splitlines():
        found = COST.search(line)
        if found:
            numbers = found.groupdict()
            case = numbers.pop("case")
            cases.setdefault(case, {}).update({key: float(value) for key, value in numbers.items()})
            continue
        found = LOADED.search(line)
        if found:
            cases.setdefault(found["case"], {}).update(ships=int(found["ships"]), blocks=int(found["blocks"]))
    return cases


def looks(now, base):
    """The means of a case that rose by more than a third and by more than the floor."""
    return [key for key in MEANS if key in now and key in base and now[key] - base[key] > FLOOR_MS and now[key] > base[key] * (1 + RISE)]


def lines(cases, baseline):
    """One line a case, in the baseline's order, then any case the baseline lacks."""
    out = []
    for name in list(baseline) + [name for name in cases if name not in baseline]:
        now, base = cases.get(name), baseline.get(name)
        if now is None:
            out.append(f"bench {name:9} not run")
            continue
        if base is None:
            out.append(f"bench {name:9} tick {now.get('tick_mean', 0):.2f} ms (no baseline)")
            continue
        flagged = looks(now, base)
        out.append("bench {:9} {:>2} ships {:>5} blocks | tick {:.2f} ({:.2f}) | physics {:.2f} ({:.2f}) | layer {:.3f} ({:.3f}){}".format(
            name, int(now.get("ships", 0)), int(now.get("blocks", 0)), now.get("tick_mean", 0), base["tick_mean"], now.get("physics_mean", 0),
            base["physics_mean"], now.get("layer_mean", 0), base["layer_mean"], "  look: " + ", ".join(flagged) if flagged else ""))
    return out


def main(argv):
    log = argv[1] if len(argv) > 1 else os.path.join(HERE, "..", "build", "gametest-main.log")
    with open(log, errors="replace") as handle:
        cases = parse(handle.read())
    if not cases:
        print("bench: no BENCH lines in " + log)
        return 2
    with open(BASELINE) as handle:
        baseline = json.load(handle)["cases"]
    print("bench: ship cost over the last 200 ticks, ms a tick, now (baseline)")
    print("\n".join(lines(cases, baseline)))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
