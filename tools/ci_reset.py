#!/usr/bin/env python3
"""Writes a green full CI into the two places that keep it, so the merge counter is set back the moment a run is read
(n1119c-ci-reset-own-pr, the owner's yes of 2026-11-19).

    python3 tools/ci_reset.py [--seed N] HASH SECONDS MACHINE [WHAT]

    --seed N  the batch order's seed, as tools/ci-local.sh printed it and build/ci-last.txt keeps it: the record then says
              "batch order seed N", so a run can be had again in the same order (tools/gametest.sh --shuffle N)
    HASH      the main commit the run checked (it must be on origin/main)
    SECONDS   how long the run took
    MACHINE   who ran it, as the record says it: "the ThinkPad T14", "the Omen"
    WHAT      optional: what the run was for, such as "the run owed after greenhouse (a7c645743)"

It rewrites HANDOFF.md's "**Full CI** last ran green on HASH ..." sentence with this run, and puts the run in front of
docs/testing.md's record of runs. Then ship the two lines as a PR of their own (tools/ship.sh). That hash is where the count of
game-code merges starts (tools/ci_due.py reads it and counts from git), so the count is set back the moment this lands; it prints
the count for the reader, and writes no number. Before this, the setting back rode in an end-of-stretch PR, and for hours
tools/ship.sh kept adding to main's old number (it read 32 when the true count was 10).

Run it in a checkout branched from origin/main. It refuses a hash that is not on origin/main, one the record already holds, and one
older than the run HANDOFF.md names as the last green, which would set the count back to a run before it (the owner's idea
n1128o-ci-reset-older).
"""
import datetime
import pathlib
import re
import subprocess
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import ci_due  # noqa: E402

HANDOFF = pathlib.Path("HANDOFF.md")
TESTING = pathlib.Path("docs/testing.md")
LAST_HASH = re.compile(r"\*\*Full CI\*\* last ran green on ([0-9a-f]{7,40})\b")
LAST = re.compile(r"\*\*Full CI\*\* last ran green on [^\n]*?(?=When it runs, who runs it)")
RECORD_HEAD = "keeps the last run and the count):** "
RECORD_RUN = "**Full CI** last ran on "


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True, check=True).stdout.strip()


def handoff_text(text, short, day, machine, seconds, what):
    found = LAST.search(text)
    if not found:
        raise SystemExit("HANDOFF.md has no \"**Full CI** last ran green on ... When it runs, who runs it\" paragraph")
    said = f"**Full CI** last ran green on {short} ({day}, on {machine}, {seconds} s{': ' + what if what else ''}). "
    return text[:found.start()] + said + text[found.end():]


def testing_text(text, short, day, machine, seconds, what):
    at = text.find(RECORD_HEAD)
    if at < 0 or not text.startswith(RECORD_RUN, at + len(RECORD_HEAD)):
        raise SystemExit("docs/testing.md has no record of runs starting \"" + RECORD_HEAD + RECORD_RUN + "\"")
    start = at + len(RECORD_HEAD)
    if text.startswith(f"{RECORD_RUN}{short},", start):
        raise SystemExit(f"docs/testing.md already starts its record with {short}")
    said = f"{RECORD_RUN}{short}, green in {seconds} s ({day}, on {machine}{', ' + what if what else ''}); the run before, on "
    return text[:start] + said + text[start + len(RECORD_RUN):]


def main(argv):
    seed = None
    if len(argv) >= 2 and argv[0] == "--seed":
        seed, argv = argv[1], argv[2:]
    if len(argv) not in (3, 4) or not argv[1].isdigit() or (seed is not None and not seed.lstrip("-").isdigit()):
        print("usage: python3 tools/ci_reset.py [--seed N] HASH SECONDS MACHINE [WHAT]", file=sys.stderr)
        return 2
    rev, seconds, machine = argv[0], int(argv[1]), argv[2]
    what = argv[3] if len(argv) == 4 else ""
    if seed is not None:
        what = f"batch order seed {seed}" + ("; " + what if what else "")
    try:
        full = git("rev-parse", "--verify", f"{rev}^{{commit}}")
        subprocess.run(["git", "merge-base", "--is-ancestor", full, "origin/main"], check=True)
    except subprocess.CalledProcessError:
        print(f"{rev} is not a commit on origin/main: fetch, or check the hash", file=sys.stderr)
        return 2
    short = full[:9]
    named = LAST_HASH.search(HANDOFF.read_text())
    if named:
        try:
            last = git("rev-parse", "--verify", f"{named.group(1)}^{{commit}}")
        except subprocess.CalledProcessError:
            last = None
        if last and last != full and subprocess.run(["git", "merge-base", "--is-ancestor", full, last]).returncode == 0:
            print(f"{short} is older than {named.group(1)}, the last green run HANDOFF.md names: recording it would set the count back "
                  "to a run before that one. Check the hash", file=sys.stderr)
            return 2
    day = datetime.date.today().isoformat()
    count = ci_due.merges_since(full)
    handoff = handoff_text(HANDOFF.read_text(), short, day, machine, seconds, what)
    testing = testing_text(TESTING.read_text(), short, day, machine, seconds, what)
    HANDOFF.write_text(handoff)
    TESTING.write_text(testing)
    print(f"Wrote {short}, green in {seconds} s on {machine}; code merges since: {count}. Ship HANDOFF.md and docs/testing.md as a PR of their own.")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
