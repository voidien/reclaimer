#!/usr/bin/env python3
"""Breaks something on purpose, runs its test, reads how it failed and puts the code back.

A test nobody has seen fail proves little (CLAUDE.md, "Testing"). This does that check in one step:

    tools/fault.py "main aShotNeedsAllItsParts" src/.../Launcher.java 'old text' 'new text' [file old new ...]

Several faults run back to back, each put back before the next goes in, with "--" between them:

    tools/fault.py "main aTest" A.java 'old' 'new' -- "unit *BTest" B.java 'old' 'new' -- "main cTest" C.java 'old' 'new'

so one tools/heavy.sh holds the lock for them all. When every fault runs the same test, `--same-test TARGET` (after any of the flags
below) names it once, and each fault after it names only its edits (n1209m-idea-fault-same-test):

    tools/fault.py --same-test "main aTest" A.java 'old' 'new' -- B.java 'old' 'new' C.java 'old' 'new'

`--file FAULTS.txt` (after any flags below) reads the faults from a file written as `tools/ship.sh --faults` takes it, so the list checked by
hand is the one the ship runs (n1212c-idea-fault-reads-faults-file).

A fault that still names its own test (one more argument than its edits) runs that test instead. Every fault is checked against
its file before the first one runs, each prints
under its own heading, and a last line counts them. The exit status is then the worst of them: 1 over 3 over 0. A fault of a chain
that is not caught, or proves nothing, is run again at once (known issue L211: a fault missed in a chain was caught when run alone,
cause not found), and the second run is its verdict; the first run's whole output is kept in build/fault-chain-N.log (N its number in
the chain), and a line says when the two runs differ, so that log is the evidence to read.

The first argument is what to run: "main FILTER" or "aero FILTER" for tools/gametest.sh, "restart main NAME" or "restart aero NAME" for
tools/restart-test.sh, "unit FILTER" for ./gradlew test --tests, and "tool CMD [ARG...]" for a tool's own test, any command that
exits 0 when it passes (`"tool python3 tools/test_fault.py"`; its words are split at spaces). A tool's run is read from its exit status
and its traceback: a SyntaxError, IndentationError or TabError is a fault that proved nothing, as a Java compile error is. Python keeps a
compiled .pyc beside its source and trusts it while the source's size and modification second are what it recorded, so a fault written in
the same second as the code before it, at the same size (a 2 for a 1), would run as the good code, and the good code put back would run
as the fault. A tool's run therefore drops the __pycache__ of every folder a fault touches before the run and after the restore, and
runs with PYTHONDONTWRITEBYTECODE set. Every Python file a fault goes into or comes back out of (also by `--restore`) loses its own .pyc and
has its modification second moved off the one before (`write_apart`), so no kind of run can take the old code for the new. Each old text has to be in its file exactly once, and the new text
can be empty. Files go back afterwards, whatever happens: an error, its timeout, or SIGTERM, SIGINT or SIGHUP (a Bash timeout sends
one), which also stops the run it started. Before the fault goes in, the files are written to .fault-backup.json (or the file
$VR_FAULT_BACKUP names, set by tools/test_fault.py for the fault.py runs it starts), so even a SIGKILL
loses nothing: `tools/fault.py --restore` puts them back, and tools/ship.sh and tools/verify.sh refuse to run while that file is there.
It prints the failures, and exits:

    0  the fault was caught: a test failed
    1  the fault was NOT caught: everything passed
    2  it was used wrongly, or the old text isn't there
    3  it proved nothing: the code didn't compile, no test ran, or the test was red before any fault

When the fault is a server crash (the code under test keeps the server from ending), name the crash after the test: `"main aTest crash:
Sub-level assembly attempted"` (also "aero" and "restart"; n1226x-i-fault-named-crash). The fault is then caught, too, when the server
ended in a crash whose exception, a cause of it or their stack frames hold that text, in this run's build/gametest-SUITE.log. A crash
nobody named, or another one than was named, still proves nothing. Name the message, not a word any crash holds. Such a fault runs alone
under `--group`, and never `--warm`: the crash would take the warm server with it.

Before the first fault, each distinct test is run once with no fault in (the baseline): a test that is red to begin with "catches" every
fault, so a red baseline stops the run, prints what failed and exits 3, and no fault goes in. The run is one more run of each test
(the owner's idea t1122b-fault-baseline); `--no-baseline` as the first argument skips it, for a caller that has just run the test
itself. A `tool` test that passes with no fault but runs no test counts as nothing, as in a fault run.

A fault in code only datagen reads (a built-in hint's condition, a lang line, a recipe provider) is "NOT caught" by every kind above,
because the tests' server loads the generated JSON and no test runs datagen: `"datagen"` as the first argument of a fault runs `./gradlew
runData` with the fault in and reads whether `src/generated` came out different (the owner's idea t1122b-fault-datagen). It is caught when
any file under `src/generated` was added, removed or changed (datagen's git-ignored `.cache` aside), not caught when `runData` wrote the same files, and proved nothing when
`runData` itself failed. `src/generated` is copied to `.fault-generated` first and put back whatever happens, as the faulted code is
(`--restore` too, after a SIGKILL); its baseline is a `runData` that changes nothing, so a stale `src/generated` does not "catch" a fault.

`--warm` as the first argument sends "main FILTER" and "aero FILTER" faults to the warm GameTest server (tools/gametest-warm.sh run),
which has to be up: the fault is swapped into the running server, the test runs in seconds, and the good code is swapped back
afterwards. It is for iterating on a test only: the server keeps what earlier runs left, so the fault check before a ship is run
cold, without --warm. A warm fault can only change what a method does, in a file under src/main/java that is no mixin; anything else
(a new method, a data file, generated JSON) is refused or proves nothing. "unit" and "restart" faults run as they always do.

Each failure line it prints is cut to its first 200 characters. `--full` as a first argument prints each one whole, so two faults whose
messages differ only near their end can be told apart (n1201d-fault-full-line); `--warm`, `--no-baseline` and `--full` may come in any
order. It changes only what is printed, not a verdict. In a chain without it, a caught fault whose cut lines are the same as an earlier
caught fault's prints both faults' lines whole under them, so no rerun with `--full` is needed (n1201g-fault-full-on-differ).

`--group` as a first argument (beside `--no-baseline` and `--full`, not `--warm`) puts several "main" or several "aero" faults into shared
server runs, since most of a run is the server's start, and still says which fault made each test fail (the owner's Build it on q-c2z2w).
A group is at most GROUP_FAULTS faults that each name their tests one by one (no class, no "*"), no test twice. It is run a few times, each
time with ALL its tests and another part of its faults in, so that for any two faults some run has the one in and the other out: ten faults
take five runs, seven or more five, five or six four; fewer than five would save nothing and run one by one. A fault counts as caught only
when a test it names failed with it in, and passed in every run it was out of: no other fault can have done that. What was not caught, what
another fault breaks too, and what a run that did not compile or crashed left open runs alone, as in a chain.
The baseline is one run of all the tests.

`--check` as the first argument runs nothing and takes no lock: it reads the rest as a run would (`--check --file FAULTS.txt` for a
faults file) and says whether every fault can go in, each old text there once and each target known (exit 2 if not), and in a file
whether a "--" stands before each fault line (exit 1 when one is missing: the two would run as one fault). tools/ship.sh --faults runs
it before committing (n1215m-da-fault-check).

`--lane` as the first argument runs nothing: it reads the rest as a run would (the flags, the faults, each target) and prints `light` when
every fault is a "unit" or "tool" one, else `heavy` ("main", "aero", "restart" and "datagen" start a game, and a unit filter that may
match a class on fastTest's exclude list in build.gradle would leave that class unrun in the light lane), then a line `tool CMD...` for
each tool target, so tools/light.sh can check each command against its own list of tool tests (n1201c-heavy-light-lane). Under
tools/light.sh (it sets VR_LIGHT_LANE=1) a "unit" fault runs on `./gradlew fastTest`, not `test`: `test` boots the game with its mods
(junit-fml), which is what the light lane must never do. A light run that writes no results proves nothing and shows its last lines,
and a light unit fault NOT caught says that fastTest's excluded classes did not run.
"""
import filecmp
import fnmatch
import itertools
import json
import os
import re
import signal
import shlex
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
# VR_FAULT_BACKUP moves the backup: tools/test_fault.py sets it for the fault.py runs it starts, so an outer fault check of that test,
# whose own backup is in, does not stop them and read as caught whatever it broke (idea n1201g-fault-self-test-backup).
BACKUP = Path(os.environ["VR_FAULT_BACKUP"]) if os.environ.get("VR_FAULT_BACKUP") else ROOT / ".fault-backup.json"
GENERATED = ROOT / "src" / "generated"
GENERATED_BACKUP = ROOT / ".fault-generated"
# Datagen's own memory of what it wrote (git ignores it): runData makes it where a fresh checkout has none, so it is not a change.
DATAGEN_CACHE = ".cache"
TIMEOUT_SECONDS = 500
# Where a chain keeps the whole output of a fault's first run when that fault is run again (known issue L211).
CHAIN_LOGS = ROOT / "build"
# How much of each failure line is shown; `--full` shows them whole (n1201d-fault-full-line).
LINE = 200
# `--group`: how many faults, and how many tests, make a group. tools/gametest.sh prints the first twelve lines that say what failed.
GROUP_FAULTS = 10
GROUP_TESTS = 10
FULL = False
# In a chain, the cut lines each caught fault printed, with its number and the lines whole; and the number of the fault running now
# (None outside a chain). Two caught faults with the same cut lines are then printed whole, with no rerun (n1201g-fault-full-on-differ).
CAUGHT_CUT = {}
CHAIN_AT = None
# Set from VR_LIGHT_LANE in main(), never at import: a tool test run under tools/light.sh must not see it (n1201c-heavy-light-lane).
LIGHT = False
# The kinds of fault that start no game: tools/light.sh may run a chain made only of these.
LIGHT_KINDS = ("unit", "tool")
OFF_FAST_LIST = ("ran no test: it may be off fastTest's list (its exclude list in build.gradle needs the game); "
                 "run it under tools/heavy.sh")
# Set in main() once the baseline ran green: a light run of no test after it is no test off fastTest's list (the baseline ran some), but
# a fastTest JVM that died, hung or ran out of time before it wrote its results.
BASELINE_RAN = False
# Printed under a unit fault the light lane did not catch: fastTest leaves classes out, and a filter's excluded part never ran.
LIGHT_SKIPS = ("(light lane: fastTest leaves out the classes on its exclude list in build.gradle; if the test meant to catch this is one, "
               "run the fault under tools/heavy.sh before calling the test weak)")
# tools/gametest.sh and gametest-warm.sh cut each line they print at 300 characters, the log's prefix counted (their width
# argument), so a GameTest failure line reached fault.py about 200 long even under `--full`; `--full` asks them for this width.
WIDE = "100000"


def cut(line):
    """A failure line as it is printed: its first LINE characters, or the whole of it under `--full`."""
    return line if FULL else line[:LINE]


def same_cut(whole):
    """A caught fault of a chain, with its failure lines `whole`: when an earlier caught fault printed the same cut lines, prints both
    faults' lines whole, as `--full` would have (n1201g-fault-full-on-differ); else remembers them. Nothing under `--full`, outside a
    chain, or when no line was cut."""
    if FULL or CHAIN_AT is None or not whole:
        return
    shown = tuple(cut(line) for line in whole)
    if shown == tuple(whole):
        return
    earlier = CAUGHT_CUT.get(shown)
    if earlier is None:
        CAUGHT_CUT[shown] = (CHAIN_AT, list(whole))
        return
    number, lines = earlier
    print(f"Same cut lines as fault {number}; both whole:")
    for at, said in ((number, lines), (CHAIN_AT, whole)):
        for line in said:
            print(f"  fault {at}: {line}")


def fail(message, code):
    print(message, file=sys.stderr)
    sys.exit(code)


def split(args):
    """The faults of a command line, as lists of arguments: "--" stands between two."""
    faults, now = [], []
    for arg in args:
        if arg == "--":
            faults.append(now)
            now = []
        else:
            now.append(arg)
    faults.append(now)
    return faults


FLAGS = ("--warm", "--no-baseline", "--full", "--group")


def file_args(path):
    """The arguments a faults file holds, read as tools/ship.sh --faults reads it (keep the two the same): shell quoting over any number
    of lines, "#" comments, and a first line "same-test: TARGET" for --same-test (the owner's "Build it" on n1212c-idea-fault-reads-faults-file)."""
    try:
        lines = open(path).read().split("\n")
    except OSError as error:
        fail(f"Cannot read the faults file {path}: {error.strerror}.", 2)
    for i, line in enumerate(lines):
        if line.strip() and not line.lstrip().startswith("#"):
            head = re.match(r"\s*same-test:\s*(.*\S)\s*$", line)
            if head:
                lines[i] = "--same-test " + shlex.quote(" ".join(shlex.split(head.group(1))))
            break
    try:
        words = shlex.split("\n".join(lines), comments=True)
    except ValueError as error:
        fail(f"Cannot read the faults in {path}: {error}.", 2)
    if not words:
        fail(f"{path} lists no faults.", 2)
    return words


def expand(args):
    """A command line with `--file FILE` (after any flags) replaced by the arguments FILE holds."""
    flags = []
    while args[:1] and args[0] in FLAGS:
        flags, args = flags + args[:1], args[1:]
    if args[:1] == ["--file"]:
        if len(args) != 2:
            fail("--file takes one faults file and nothing after it.\n\n" + __doc__, 2)
        args = file_args(args[1])
    return flags + args


def options(args):
    """(warm, no_baseline, full, the rest): the flags a command line may begin with, in any order."""
    found = set()
    while args[:1] and args[0] in FLAGS:
        found.add(args[0])
        args = args[1:]
    return "--warm" in found, "--no-baseline" in found, "--full" in found, args


def wants_groups(args):
    """Whether `--group` is among the flags a command line begins with."""
    return "--group" in args[:next((i for i, arg in enumerate(args) if arg not in FLAGS), len(args))]


class Target(list):
    """What a fault runs, as its words, and in `crash` the text of the server crash it is meant to bring, or None."""
    crash = None


def target_of(text):
    """A fault's first argument as a Target: "main aTest crash: TEXT" names the crash that catches it (n1226x-i-fault-named-crash)."""
    head, named, crash = text.partition(" crash:")
    if not named or head.split()[:1] not in (["main"], ["aero"], ["restart"]):
        return Target(text.split())
    if not crash.strip():
        fail(f"{text!r} names no crash: write the text its exception holds after \"crash:\".", 2)
    target = Target(head.split())
    target.crash = crash.strip()
    return target


def tests_of(target):
    """The tests a "main" or "aero" fault names one by one, or None: a class name or a pattern picks tests nobody has listed."""
    if target[0] not in ("main", "aero") or len(target) != 2:
        return None
    names = [name for name in target[1].split(",") if name]
    return names if names and all(re.fullmatch(r"[a-z]\w*", name) for name in names) else None


def fit(edits):
    """Whether these faults can be in at once: no two touch the same text."""
    texts = {}
    for path, old, new in edits:
        path = path.resolve()
        text = texts[path] if path in texts else path.read_text() if path.is_file() else ""
        if text.count(old) != 1:
            return False
        texts[path] = text.replace(old, new, 1)
    return True


def groups(faults):
    """The faults, by their place in the list, as lists that share their runs: `--group`. One that can share with none is a list alone."""
    made = []
    for number, (target, edits) in enumerate(faults):
        # A named crash ends the server for every other test of a shared run.
        tests = None if getattr(target, "crash", None) else tests_of(target)
        for group in made:
            if tests is None or group["suite"] != target[0] or len(group["faults"]) >= GROUP_FAULTS:
                continue
            if set(tests) & group["tests"] or len(tests) + len(group["tests"]) > GROUP_TESTS:
                continue
            if not fit(group["edits"] + edits):
                continue
            break
        else:
            group = {"suite": target[0] if tests else None, "faults": [], "tests": set(), "edits": []}
            made.append(group)
        group["faults"].append(number)
        group["tests"] |= set(tests or [])
        group["edits"] = group["edits"] + edits
    return [group["faults"] for group in made]


def shares(numbers):
    """The runs of a group: which of its faults are in for each. Every fault is in as many runs as every other and no two are in the same
    ones, so of any two each has a run with it in and the other out. None when that takes as many runs as one by one."""
    for runs in range(1, len(numbers)):
        places = list(itertools.combinations(range(runs), runs // 2))
        if len(places) >= len(numbers):
            return [[number for number, place in zip(numbers, places) if run in place] for run in range(runs)]
    return None


def by_test(names, failures):
    """What a server run said of the tests a fault names: the line of each that failed, and the names of those with none."""
    said, lines, passed = {}, [], []
    for line in failures:
        found = re.search(r"(\w+) failed at .*", line)
        if found:
            said.setdefault(found.group(1).lower(), found.group(0))
    for name in names:
        # The server takes part of a name for the whole of it, so a list may hold one cut short.
        its = [name.lower()] if name.lower() in said else [test for test in said if name.lower() in test]
        lines += [said[test] for test in its if said[test] not in lines]
        passed += [] if its else [name]
    return lines, passed


def unseen(names):
    """The line for tests that passed with the fault in: one test's failure is enough for "caught", and says nothing of the others."""
    return f"NOT SEEN TO FAIL, so not shown to need its code: {', '.join(names)}"


def share_run(inside, numbers, faults, faulted=None):
    """One server run of a group's tests with the faults `inside` in. Returns each fault's failure lines and the names of its tests that
    passed, by its place; None when the run did not compile or did not get to its end, for then it says nothing of a test it is silent on."""
    names = [name for number in numbers for name in tests_of(faults[number][0])]
    changes = plan([edit for number in inside for edit in faults[number][1]])
    output, _ = (faulted or run_faulted)(command([faults[numbers[0]][0][0], ",".join(names)]), changes)
    failures, passed, compiled, _ = read(output)
    if not compiled or not (passed or re.search(r"\d+ required tests? failed", output)):
        print("  this run did not compile or did not end: it proves nothing", flush=True)
        return None
    return {number: by_test(tests_of(faults[number][0]), failures) for number in numbers}


def own(number, runs, said):
    """What the runs of a group (`runs`: the faults in for each, `said`: what `share_run` made of it) say of one fault: the lines of the
    tests that failed with it in and passed in every run without it, the names of its other tests, and the faults that were in when one of
    its tests failed without it. No lines when some other fault was never in without it, in a run that got to its end."""
    lines, broken, by, cleared = {}, set(), set(), set()
    for inside, answer in zip(runs, said):
        if answer is None:
            continue
        failed, passed = answer[number]
        if number in inside:
            lines.update((line.split(" failed at ")[0], line) for line in failed)
        else:
            cleared |= set(inside)
            broken |= {line.split(" failed at ")[0] for line in failed}
            by |= set(inside) if failed else set()
    others = {other for inside in runs for other in inside} - {number}
    mine = {test: line for test, line in lines.items() if test not in broken} if others <= cleared else {}
    return mine, broken, sorted(by)


def grouped(numbers, runs, faults, faulted=None):
    """Runs a group and returns the places of the faults it caught, each by a test only that fault can have failed."""
    said = []
    for at, inside in enumerate(runs, 1):
        print(f"-- run {at} of {len(runs)}: faults {', '.join(str(number + 1) for number in inside)} in", flush=True)
        said.append(share_run(inside, numbers, faults, faulted))
    caught = []
    for number in numbers:
        lines, broken, by = own(number, runs, said)
        if broken:
            print(f"fault {number + 1}: {', '.join(sorted(broken))} failed without it too, with {', '.join(str(other + 1) for other in by)} in",
                  flush=True)
        if not lines:
            continue
        caught.append(number)
        print(f"fault {number + 1} caught, by what passed with each of the others in and it out:", flush=True)
        for line in lines.values():
            print("  " + cut(line), flush=True)
        rest = by_test(tests_of(faults[number][0]), list(lines.values()))[1]
        if rest:
            print("  " + unseen(rest), flush=True)
    return caught


def run_groups(faults, run_group=None, run_alone=None):
    """`--group`: every fault's exit status, in the list's order. What its group did not catch runs alone."""
    codes = [None] * len(faults)
    made = groups(faults)
    for at, numbers in enumerate(made, 1):
        runs, caught = shares(numbers), []
        if runs:
            print(f"== group {at} of {len(made)}: faults {', '.join(str(number + 1) for number in numbers)} in {len(runs)} runs", flush=True)
            caught = (run_group or grouped)(numbers, runs, faults)
        for number in numbers:
            if number in caught:
                codes[number] = 0
                continue
            target, edits = faults[number]
            print(f"== fault {number + 1} of {len(faults)}{', not caught in its group, alone' if runs else ''}: {' '.join(target)}, "
                  f"{', '.join(sorted({path.name for path, _, _ in edits}))}", flush=True)
            codes[number] = (run_alone or chained)(number + 1, target, edits)
    return codes


def group_baselines(faults):
    """The tests to run with no fault in, for `--group`: those named one by one in one run a suite, the others as they are."""
    named, others = {}, []
    for target, _ in faults:
        tests = tests_of(target)
        if tests is None:
            others.append((target, None))
        else:
            named.setdefault(target[0], []).extend(name for name in tests if name not in named.get(target[0], []))
    return [[suite, ",".join(names)] for suite, names in named.items()] + distinct(others)


def distinct(faults):
    """The tests of several faults, each once, in the order they first appear: the baseline runs each one a single time."""
    return list({tuple(target): target for target, _ in faults}.values())


def parse(args):
    """One fault's arguments: what to run, then file, old text and new text, as often as it has edits."""
    if len(args) < 4 or (len(args) - 1) % 3 != 0:
        fail(__doc__, 2)
    edits = [(ROOT / args[i], args[i + 1], args[i + 2]) for i in range(1, len(args), 3)]
    return target_of(args[0]), edits


def faults_of(args):
    """Each fault of a command line (its flags taken off) as (target, edits). After `--same-test TARGET`, a fault of only FILE OLD NEW
    triples runs TARGET, and one with an argument more names its own test (n1209m-idea-fault-same-test)."""
    same = None
    if args[:1] == ["--same-test"]:
        if len(args) < 2 or not args[1].strip():
            fail("--same-test needs the test to run, as \"main FILTER\".\n\n" + __doc__, 2)
        same, args = args[1], args[2:]
    parts = split(args)
    if same is not None:
        parts = [[same] + part if part and len(part) % 3 == 0 else part for part in parts]
    return [parse(part) for part in parts]


def lane(args, excluded=None):
    """("light" or "heavy", each tool target's command) for a fault command line, read as a run reads it: a wrong one fails as a run would.
    A unit filter that may match a class fastTest leaves out is heavy too: the light lane runs fastTest, where that part of the filter
    never runs, and a fault only it catches would read "NOT caught". `excluded` stands in for fastTest's exclude list in a test."""
    _, _, _, rest = options(args)
    faults = faults_of(rest)
    for target, _ in faults:
        command(target)
    excluded = fast_excluded() if excluded is None else excluded
    kind = "light" if all(target[0] in LIGHT_KINDS and not (target[0] == "unit" and off_fast(target[1], excluded))
                          for target, _ in faults) else "heavy"
    return kind, [target[1:] for target, _ in faults if target[0] == "tool"]


def unseparated(path):
    """The line numbers of a faults file where a fault starts right after another with no "--" between them, so a run would take the
    two as one fault with every edit in at once (a missing "--" cost a landing on 2026-12-15). A fault written over several lines on
    purpose shows here too, which is why a ship only warns of it. Lines are read as file_args reads them: shell quoting that may run on
    to the next line, "#" comments, a "same-test:" head."""
    found, buf, start, open_fault = [], "", 0, False
    for number, line in enumerate(open(path).read().split("\n"), 1):
        if not buf:
            start = number
        buf += ("\n" if buf else "") + line
        try:
            words = shlex.split(buf, comments=True)
        except ValueError:
            continue  # a quote still open: the fault goes on to the next line
        buf = ""
        if not words or words[0].startswith("same-test:"):
            continue
        parts = split(words)
        if parts[0] and open_fault:
            found.append(start)
        open_fault = bool(parts[-1])
    return found


def check(args):
    """`--check`: reads a fault command line as a run would, and runs nothing and takes no lock. Each target is one a run knows, each
    edit's file is there with its old text in it once, and in a faults file a "--" stands before each fault. Exit 2 when a fault cannot
    go in, 1 when only a "--" may be missing, 0 when a run would start (n1215m-da-fault-check)."""
    rest = list(args)
    while rest[:1] and rest[0] in FLAGS:
        rest = rest[1:]
    path = rest[1] if rest[:1] == ["--file"] and len(rest) == 2 else None
    # The lines first: with each fault naming its own test, a missing "--" makes a fault of the wrong shape, which faults_of refuses.
    joined = unseparated(path) if path else []
    for line in joined:
        print(f'{path}:{line}: a fault starts here with no "--" after the one before it, so a run takes the two as one fault')
    _, _, _, rest = options(expand(args))
    faults = faults_of(rest)
    bad = []
    for number, (target, edits) in enumerate(faults, 1):
        try:
            command(target)
            plan(edits)
        except SystemExit:
            bad.append(number)
            print(f"  (that was fault {number} of {len(faults)})", file=sys.stderr)
    if bad:
        fail(f"{len(faults)} faults; cannot go in: {bad}.", 2)
    if joined:
        fail(f'{len(faults)} faults, each can go in; {len(joined)} without a "--" before it.', 1)
    print(f"{len(faults)} faults, each can go in.")


def fast_excluded(root=ROOT):
    """The test classes fastTest leaves out, each a full name where its source is found under src/test/java, else its simple name:
    the `'**/NAME.class'` entries of `slowUnitTests` in build.gradle, the one list fastTest excludes and slowUnitTest runs."""
    gradle = root / "build.gradle"
    if not gradle.is_file():
        return []
    block = gradle.read_text().partition("def slowUnitTests = [")[2].partition("\n]")[0]
    found = []
    for name in re.findall(r"\*\*/(\w+)\.class", block):
        sources = sorted((root / "src" / "test" / "java").rglob(f"{name}.java"))
        found.append(".".join(sources[0].relative_to(root / "src" / "test" / "java").with_suffix("").parts) if sources else name)
    return found


def off_fast(pattern, excluded):
    """The classes of `excluded` (full or simple names) a Gradle `--tests` filter may match: by full name or simple name, `*` matching
    across dots as Gradle's does, or a method of one (a last part that starts lower case). A close reading, not Gradle's own."""
    head, _, last = pattern.rpartition(".")
    patterns = [pattern] + ([head] if head and last[:1].islower() and "*" not in last else [])
    return [name for name in excluded
            if any(fnmatch.fnmatchcase(candidate, p) for p in patterns for candidate in (name, name.rpartition(".")[2]))]


def worst(codes):
    """The exit status of several faults: one not caught (1) outweighs one that proved nothing (3), which outweighs caught (0)."""
    return next((code for code in (1, 3) if code in codes), 0)


def command(target, warm=False, light=None):
    """What a fault's target runs. `light` (default: this run's LIGHT) sends a "unit" target to fastTest, which boots no game."""
    light = LIGHT if light is None else light
    kind = target[0]
    if kind in ("main", "aero") and len(target) == 2:
        run = ["tools/gametest-warm.sh", "run", kind, target[1]] if warm else ["tools/gametest.sh", kind, target[1]]
        return run + [WIDE] if FULL else run
    if kind == "restart" and len(target) == 3:
        return ["tools/restart-test.sh", target[1], target[2]]
    if kind == "unit" and len(target) == 2:
        # --rerun: a fault in a file the test task doesn't track (a doc a test reads) would otherwise leave the test "up to date",
        # and the run would prove nothing.
        return ["./gradlew", "fastTest" if light else "test", "-q", "--rerun", "--tests", target[1]]
    if kind == "datagen" and len(target) == 1:
        return ["./gradlew", "runData", "-q"]
    if kind == "tool" and len(target) >= 2:
        if not (shutil.which(target[1]) or (ROOT / target[1]).is_file()):
            fail(f"tool: there is no command {target[1]!r} to run.", 2)
        return target[1:]
    fail("Run what? Use 'main FILTER', 'aero FILTER', 'restart main NAME', 'unit FILTER', 'datagen' or 'tool CMD [ARG...]'.", 2)


def warm_suite(target, warm):
    """The warm server a fault runs on, "main" or "aero", or None for a cold run: "unit" and "restart" faults are always cold."""
    return target[0] if warm and target[0] in ("main", "aero") else None


def unswappable(edits, root=None):
    """The files of a warm fault that a running server cannot take: only a class under src/main/java that is no mixin is swapped in."""
    java = (root or ROOT) / "src" / "main" / "java"
    return sorted({path.name for path, _, _ in edits
                   if java not in path.resolve().parents or path.suffix != ".java" or "mixin" in path.resolve().relative_to(java).parts})


def plan(edits):
    """Each file's text before and after the fault, every edit checked before anything is written."""
    changes = {}
    for path, old, new in edits:
        if not path.is_file():
            fail(f"No such file: {path}", 2)
        original, text = changes.get(path, (None, None))
        text = text if text is not None else path.read_text()
        count = text.count(old)
        if count != 1:
            fail(f"{path.name}: the old text is there {count} times, and has to be there once: {old[:70]!r}", 2)
        changes[path] = (original if original is not None else text, text.replace(old, new, 1))
    return changes


def write_apart(path, text):
    """Writes `text` to `path` so that Python cannot take the compiled code of the text before it for this one (n1203u-idea-fault-no-pyc).
    A .py file's own .pyc is taken away, and its modification second is made to differ from the one before, because Python trusts a
    .pyc while its source's size and second are what the .pyc recorded: a fault put in (or the code put back) within the second of the
    text before it, at the same size, would otherwise run as that text. Every way a fault goes in or comes out passes here, so the
    `--restore` after a SIGKILL and any kind of run are covered, not only a tool's own."""
    before = int(path.stat().st_mtime) if path.is_file() else None
    path.write_text(text)
    if path.suffix == ".py":
        for stale in (path.parent / "__pycache__").glob(f"{path.stem}.*.pyc"):
            stale.unlink(missing_ok=True)
        if before is not None and int(path.stat().st_mtime) == before:
            os.utime(path, (before + 1, before + 1))


def apply(changes, backup=BACKUP):
    """Writes the backup, then the fault. Refuses while an earlier run's backup is there: its fault may still be in."""
    if backup.exists():
        fail(f"A fault from an earlier run may still be in ({backup.name} is there): run tools/fault.py --restore first.", 2)
    backup.write_text(json.dumps([{"path": str(path), "original": original, "faulted": faulted}
                                  for path, (original, faulted) in changes.items()]))
    for path, (_, faulted) in changes.items():
        write_apart(path, faulted)


def restore(backup=BACKUP):
    """Puts back each file the backup names that still holds its fault, and deletes the backup once none is left. Returns the files
    that were changed since the fault went in, which it leaves alone (and keeps the backup for), or None with no backup."""
    if not backup.exists():
        return None
    left = []
    for entry in json.loads(backup.read_text()):
        path = Path(entry["path"])
        now = path.read_text() if path.is_file() else None
        if now == entry["faulted"]:
            write_apart(path, entry["original"])
        elif now != entry["original"]:
            left.append(str(path))
    if not left:
        backup.unlink()
    return left


def _stop(signum, frame):
    raise SystemExit(128 + signum)


def drop_pycache(changes):
    """Takes away the compiled Python beside each file a fault touches. Python trusts a .pyc while its source's size and modification
    second are what the .pyc recorded, so a fault written in the same second as the code before it, at the same size, would run as the
    good code, and the good code put back would run as the fault (n1119t-fault-tools)."""
    for folder in {path.parent for path in changes}:
        shutil.rmtree(folder / "__pycache__", ignore_errors=True)


def tool_env():
    """What a tool's run is given: the usual, and no compiled Python written by it."""
    return {**os.environ, "PYTHONDONTWRITEBYTECODE": "1"}


def run_faulted(run, changes, backup=BACKUP, timeout=TIMEOUT_SECONDS, env=None, clean=None):
    """Puts the fault in, runs `run` in its own process group and puts the code back, whatever happens. Returns the run's output and
    its exit code, None if it ran out of time. A signal stops the whole group (Gradle under a shell script too) and exits 128 + its number, after the restore.
    `clean`, if given, is called with the changes once the fault is in and before the run, and again once the code is back; `env`
    is the run's environment."""
    for sig in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(sig, _stop)
    apply(changes, backup)
    try:
        if clean:
            clean(changes)
        process = subprocess.Popen(run, cwd=ROOT, env=env, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, start_new_session=True)
        try:
            out, err = process.communicate(timeout=timeout)
            return out + err, process.returncode
        except subprocess.TimeoutExpired:
            _kill(process)
            out, err = process.communicate()
            return (out or "") + (err or ""), None
        except BaseException:
            _kill(process)
            raise
    finally:
        left = restore(backup)
        if clean:
            clean(changes)
        if left:
            print(f"Changed since the fault went in, so left alone: {', '.join(left)}. Put them right by hand from {backup}, "
                  "then delete it.", file=sys.stderr)


def _kill(process):
    try:
        os.killpg(process.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    process.wait()


def run_plain(run, env=None, timeout=TIMEOUT_SECONDS):
    """Runs `run` in its own process group with no fault in, as `run_faulted` does with one: its output and exit code, None if it ran
    out of time."""
    process = subprocess.Popen(run, cwd=ROOT, env=env, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, start_new_session=True)
    try:
        out, err = process.communicate(timeout=timeout)
        return out + err, process.returncode
    except subprocess.TimeoutExpired:
        _kill(process)
        out, err = process.communicate()
        return (out or "") + (err or ""), None
    except BaseException:
        _kill(process)
        raise


def baseline(target, warm=False, run_it=run_plain):
    """Runs a test once with no fault in. Returns 0 when it is green, and 3 (it proves nothing) when it is not: a test that is red to begin
    with "catches" every fault, so the failures are said and no fault is run. `run_it(run, env=...)` is what runs it."""
    run = command(target, warm)
    started = time.time()
    if target[0] == "datagen":
        return baseline_datagen(run, run_it)
    output, code = run_it(run, env=tool_env() if target[0] == "tool" else None)
    name = " ".join(target)
    if code is None:
        return say(f"The baseline run of {name} ran out of time, so no fault was run.", 3)
    if target[0] == "tool":
        verdict, lines = tool_verdict(output, code)
        if verdict == "passed":
            print(f"Baseline green: {name}", flush=True)
            return 0
        if verdict == "nothing":
            return say(f"The baseline run of {name} proves nothing: {lines[0]}. No fault was run.", 3)
        shown = lines
    else:
        failures, passed, compiled, ran = read(output)
        if target[0] == "unit" and compiled:
            count, found = unit_results(started)
            if LIGHT and not count:
                return say(f"The baseline run of {name} {OFF_FAST_LIST}. No fault was run.", 3)
            ran = ran or count > 0
            passed = passed or (count > 0 and not found and code == 0)
            failures = failures or found
        if not compiled:
            return say(f"The code does not compile before any fault ({name}): no fault was run.", 3)
        unpicked = [line.strip() for line in output.splitlines() if "matched no test of the" in line]
        if unpicked:
            # n1130l-filter-term-matches-nothing: a term naming the other suite's test, or misspelled, ran nothing beside the others.
            # A term naming a restart test: tools/gametest.sh names each pair it names (n1201d-gametest-restart-filter); fault.py takes
            # one as "restart SUITE NAME".
            pairs = [line.strip()[len("tools/restart-test.sh "):] for line in output.splitlines()
                     if line.strip().startswith("tools/restart-test.sh ")]
            hint = f" It names restart test(s): run each as \"restart {pairs[0]}\"" + (f" (and {', '.join(pairs[1:])})" if pairs[1:] else "") + "." \
                if pairs else ""
            return say(f"The baseline run of {name}: {unpicked[0]}, so no fault was run.{hint}", 3)
        if passed and not failures:
            print(f"Baseline green: {name}", flush=True)
            return 0
        if not failures and not ran:
            return say(f"The baseline run of {name} ran no test, so no fault was run. The last lines were:\n" + "\n".join(output.splitlines()[-6:]), 3)
        shown = [cut((line.split("] ", 2)[-1] if "] " in line else line).split(": ", 1)[-1]) for line in failures] or [
            cut(line) for line in output.splitlines()[-3:] if line.strip()]
    for line in shown[:6]:
        print(line, file=sys.stderr)
    return say(f"The test fails before any fault ({name}): a fault would be 'caught' by a test that was already red, so none was run. "
               "Make it pass first (--no-baseline skips this run).", 3)


def baseline_datagen(run, run_it=run_plain, generated=GENERATED, saved=GENERATED_BACKUP):
    """The baseline of a datagen fault: `runData` with no fault must write what `src/generated` already holds, or a stale tree would
    "catch" every fault. 0 when it does, 3 when it does not, fails, or runs out of time; the tree is put back either way."""
    snapshot_generated(generated, saved)
    try:
        output, code = run_it(run, env=None)
        changed = generated_changes(saved, generated) if code == 0 else []
    finally:
        restore_generated(generated, saved)
    if code is None or code != 0:
        return say("The baseline runData " + ("ran out of time" if code is None else "failed") + ", so no fault was run. The last lines were:\n"
                   + "\n".join(output.splitlines()[-6:]), 3)
    if changed:
        return say(f"src/generated is not what runData writes before any fault ({len(changed)} files differ, such as {changed[0]}): a fault would "
                   "be 'caught' by a stale tree, so none was run. Run runData and commit its files first (--no-baseline skips this run).", 3)
    print("Baseline green: datagen", flush=True)
    return 0


def unit_folder():
    """Where the unit run's JUnit XML lands: fastTest's folder under the light lane, test's otherwise."""
    return ROOT / "build" / "test-results" / ("fastTest" if LIGHT else "test")


def unit_results(since, folder=None):
    """What a unit run wrote, from JUnit's XML: Gradle's -q prints no test names, so the output alone can't say. Tests run, and each failure.
    The folder is the task's own: fastTest's under the light lane, test's otherwise."""
    folder = folder or unit_folder()
    ran, failures = 0, []
    for path in sorted(folder.glob("TEST-*.xml")) if folder.is_dir() else []:
        if path.stat().st_mtime < since:
            continue
        for case in ET.parse(path).getroot().iter("testcase"):
            ran += 1
            for bad in [*case.iter("failure"), *case.iter("error")]:
                message = (bad.get("message") or bad.get("type") or "").split("Error: ", 1)[-1]
                failures.append(f"{case.get('classname', '').rsplit('.', 1)[-1]}.{case.get('name')}: {message}")
    return ran, failures


TOOL_EXCEPTION = re.compile(r"^(?:[\w.]+\.)?(\w*(?:Error|Exception))\b.*$", re.M)
TOOL_BROKEN = ("SyntaxError", "IndentationError", "TabError")
TOOL_FAILURE = re.compile(r"^(?:[\w.]+\.)?\w*(?:Error|Exception)\b.*$|^(?:FAIL|ERROR): .*$|^FAILED .*$", re.M)
TOOL_NO_TESTS = re.compile(r"\bRan 0 tests\b|\bno tests ran\b")
TOOL_NOT_RUN = re.compile(r"can't open file")


def tool_verdict(output, code, whole=False):
    """What a tool's run says of its fault: ("caught", the failure lines), ("passed", []) for a fault nothing noticed, or ("nothing", why)
    for a run that proved nothing: Python that didn't compile, no test run, a command that could not start or ran out of time (code None)."""
    if code is None:
        return "nothing", ["it ran out of time"]
    # The last exception decides, not any one in the output: a tool's own test may print a SyntaxError it was written to provoke.
    last = TOOL_EXCEPTION.findall(output)[-1:]
    if last and last[0] in TOOL_BROKEN:
        return "nothing", ["the code didn't compile with this fault"]
    if code in (126, 127):
        return "nothing", ["the command could not be run"]
    if TOOL_NO_TESTS.search(output):
        return "nothing", ["no test ran"]
    if code == 2 and TOOL_NOT_RUN.search(output):  # Python's own exit status for a script it cannot open
        return "nothing", ["the command could not be run"]
    if code == 0:
        return "passed", []
    shown = (lambda line: line) if whole else cut  # `whole`: the lines uncut, for same_cut
    found = [shown(line.strip()) for line in TOOL_FAILURE.findall(output)]
    return "caught", found or [shown(line.strip()) for line in output.splitlines()[-3:] if line.strip()]


def read(output):
    failures = [line for line in output.splitlines() if re.search(r" failed at |AssertionFailedError|FAILED$", line)]
    passed = re.search(r"All \d+ required tests passed", output) is not None
    compiled = "error:" not in output and "Compilation failed" not in output
    ran = passed or bool(re.search(r"\d+ required tests? failed", output)) or bool(failures)
    return failures, passed, compiled, ran


def main():
    if sys.argv[1:] == ["--restore"]:
        left = restore()
        if restore_generated():
            print("Put src/generated back.")
        if left is None:
            print("No fault to put back.")
        elif left:
            fail(f"Put back what still held the fault; changed since, so left alone: {', '.join(left)}. "
                 f"Put them right by hand from {BACKUP}, then delete it.", 1)
        else:
            print("Put the code back.")
        return
    if sys.argv[1:2] == ["--lane"]:
        kind, tools = lane(expand(sys.argv[2:]))
        print(kind)
        for words in tools:
            print("tool " + " ".join(words))
        return
    if sys.argv[1:2] == ["--check"]:
        check(sys.argv[2:])
        return
    global FULL, LIGHT, BASELINE_RAN
    LIGHT = os.environ.get("VR_LIGHT_LANE") == "1"
    argv = expand(sys.argv[1:])
    if LIGHT and lane(argv)[0] != "light":
        fail("This chain has a fault that starts a game (main, aero, restart or datagen), or a unit filter that may match a class fastTest "
             "leaves out: run it under tools/heavy.sh, not the light lane.", 2)
    warm, no_baseline, FULL, args = options(argv)
    # Its GameTest runs are scratch ones: tools/gametest.sh keeps the log from before them as build/gametest-SUITE.log.prev, so a bench
    # run's numbers outlive the whole chain (n1201d-gametest-log-prev).
    os.environ.setdefault("VR_GAMETEST_SCRATCH", "1")
    faults = faults_of(args)
    group = wants_groups(argv)
    if group and warm:
        fail("--group is for a cold run: a warm server starts once for them all.", 2)
    # Every fault is checked before the first runs: a typing mistake in the last one must not cost the minutes of the others.
    for target, edits in faults:
        command(target, warm)
        plan(edits)
        suite = warm_suite(target, warm)
        if suite and unswappable(edits):
            fail(f"A warm server cannot take a fault in {', '.join(unswappable(edits))}: only what a method does, in a class under "
                 "src/main/java that is no mixin. Run this one without --warm.", 2)
        if suite and target.crash:
            fail("A named crash would end the warm server: run this one without --warm.", 2)
        if suite and subprocess.run(["tools/gametest-warm.sh", "status", suite], cwd=ROOT, capture_output=True).returncode != 0:
            fail(f"No warm {suite} server: tools/gametest-warm.sh start {suite}, or run without --warm.", 2)
    if warm:
        print("Warm: for iterating only. The fault check before a ship is run cold, without --warm.", flush=True)
    if not no_baseline:
        for target in group_baselines(faults) if group else distinct(faults):
            status = baseline(target, warm)
            if status:
                sys.exit(status)
        BASELINE_RAN = True
    if len(faults) == 1:
        sys.exit(one(*faults[0], warm))
    codes = run_groups(faults) if group else []
    for number, (target, edits) in enumerate([] if group else faults, 1):
        print(f"== fault {number} of {len(faults)}: {' '.join(target)}, {', '.join(sorted({path.name for path, _, _ in edits}))}", flush=True)
        codes.append(chained(number, target, edits, warm))
    caught = codes.count(0)
    print(f"== {caught} of {len(faults)} faults caught" + ("." if caught == len(faults) else
          f"; not caught: {[i for i, code in enumerate(codes, 1) if code == 1]}, proved nothing: {[i for i, code in enumerate(codes, 1) if code == 3]}."))
    sys.exit(worst(codes))


def snapshot_generated(source=GENERATED, saved=GENERATED_BACKUP):
    """Copies `source` to `saved`, to be put back by `restore_generated`. Refuses while an earlier run's copy is there."""
    if saved.exists():
        fail(f"A copy of src/generated from an earlier run is still there ({saved.name}): run tools/fault.py --restore first.", 2)
    shutil.copytree(source, saved, symlinks=True)


def restore_generated(source=GENERATED, saved=GENERATED_BACKUP):
    """Puts `source` back as `saved` holds it, and deletes the copy. Returns whether there was one."""
    if not saved.is_dir():
        return False
    if source.exists():
        shutil.rmtree(source)
    shutil.move(str(saved), str(source))
    return True


def generated_changes(before, after):
    """The files (relative paths) added, removed or changed between two trees, sorted."""
    found = set()

    def walk(left, right, base):
        compared = filecmp.dircmp(left, right, ignore=filecmp.DEFAULT_IGNORES + [DATAGEN_CACHE])
        found.update(base + name for name in compared.left_only + compared.right_only)
        for name in compared.diff_files + compared.funny_files:
            found.add(base + name)
        # dircmp compares by size and time; a file of equal size and time that differs is read here
        for name in compared.common_files:
            if (left / name).read_bytes() != (right / name).read_bytes():
                found.add(base + name)
        for name in compared.common_dirs:
            walk(left / name, right / name, base + name + "/")

    walk(Path(before), Path(after), "")
    return sorted(found)


def datagen_verdict(output, code, changed):
    """What a datagen run says of its fault: ("caught", the changed files), ("passed", []) when runData wrote the same files, or
    ("nothing", why) when it failed or ran out of time."""
    if code is None:
        return "nothing", ["it ran out of time"]
    if code != 0:
        return "nothing", ["runData failed with this fault"] + [cut(line.strip()) for line in output.splitlines()[-3:] if line.strip()]
    return ("caught", [f"src/generated/{name}" for name in changed]) if changed else ("passed", [])


def keep_output(keep, output):
    """Writes a run's whole output to `keep`, when given (a chain's first run of a fault, known issue L211)."""
    if keep:
        keep.parent.mkdir(parents=True, exist_ok=True)
        keep.write_text(output or "")


def one_datagen(run, changes, backup, generated=GENERATED, saved=GENERATED_BACKUP, keep=None):
    """One fault in code datagen reads, read from what `run` (runData) did to `generated`; the tree is put back after. Returns 0 caught,
    1 not caught, 3 proved nothing."""
    snapshot_generated(generated, saved)
    try:
        output, code = run_faulted(run, changes, backup)
        changed = generated_changes(saved, generated) if code == 0 else []
    finally:
        restore_generated(generated, saved)
    keep_output(keep, output)
    verdict, lines = datagen_verdict(output, code, changed)
    if verdict == "nothing":
        return say(f"Proved nothing: {lines[0]}. The last lines were:\n" + "\n".join(lines[1:] or output.splitlines()[-6:]), 3)
    for line in lines[:8]:
        print(line)
    if verdict == "caught":
        print(f"Caught: {len(lines)} files differ in src/generated.", flush=True)
        return 0
    return say("NOT caught: runData wrote the same files with the fault in.", 1)


def one_tool(run, changes, backup, keep=None):
    """One fault in a tool, read from its exit status and traceback (`tool_verdict`). Returns 0 caught, 1 not caught, 3 proved nothing."""
    output, code = run_faulted(run, changes, backup, env=tool_env(), clean=drop_pycache)
    keep_output(keep, output)
    verdict, lines = tool_verdict(output, code)
    if verdict == "nothing":
        return say(f"Proved nothing: {lines[0]}. The last lines were:\n" + "\n".join(output.splitlines()[-6:]), 3)
    for line in lines:
        print(line)
    if verdict == "caught":
        print(f"Caught: {len(lines)} failed.", flush=True)
        same_cut(tool_verdict(output, code, whole=True)[1])
        return 0
    return say("NOT caught: the tool's test passed with the fault in.", 1)


def crash_text(log):
    """What the server crash in a GameTest log says: the exception the server ended on, its causes and their frames. Not the rest of the
    crash report, whose lists of mods and system facts hold words of any kind. Empty when the server did not crash."""
    lines, inside = [], False
    for line in log.splitlines():
        if "Encountered an unexpected exception" in line:
            inside = True
        elif re.match(r"\[\d\d:\d\d:\d\d\] \[", line):
            inside = False
        elif inside:
            lines.append(line)
    return "\n".join(lines)


def crash_of_run(suite, since, folder=None):
    """`crash_text` of the suite's GameTest log, or nothing when that log is older than the run."""
    log = (folder or ROOT / "build") / f"gametest-{suite}.log"
    if not log.is_file() or log.stat().st_mtime < since:
        return ""
    return crash_text(log.read_text(errors="replace"))


def one(target, edits, warm=False, backup=BACKUP, keep=None, faulted=None, logs=None):
    """Runs one fault and prints what came of it. Returns its exit status: 0 caught, 1 not caught, 3 proved nothing. `keep`, if given,
    is a file to write the run's whole output to; `faulted` stands in for `run_faulted` in a test, and `logs` for build/."""
    run = command(target, warm)
    changes = plan(edits)
    if target[0] == "tool":
        return one_tool(run, changes, backup, keep)
    if target[0] == "datagen":
        return one_datagen(run, changes, backup, keep=keep)
    started = time.time()
    suite = warm_suite(target, warm)
    try:
        output, code = (faulted or run_faulted)(run, changes, backup)
    finally:
        # The files are back, but the running server still holds the fault until the good classes are swapped in again.
        if suite and subprocess.run(["tools/gametest-warm.sh", "swap", suite], cwd=ROOT, capture_output=True).returncode != 0:
            print(f"The warm {suite} server may still hold the fault: tools/gametest-warm.sh stop {suite}, then start.", file=sys.stderr, flush=True)
    keep_output(keep, output)
    if suite and "cannot be swapped in" in output:
        return say("Proved nothing: this fault cannot be swapped into a running server. Run it without --warm.", 3)
    failures, passed, compiled, ran = read(output)
    named = getattr(target, "crash", None)
    if named and not passed:
        crash = crash_of_run(target[1] if target[0] == "restart" else target[0], started, logs)
        line = next((line.strip() for line in crash.splitlines() if named in line), None)
        if line:
            print(cut(line))
            print("Caught: the server crashed as named.", flush=True)
            return 0
        if crash and not failures:
            return say(f"Proved nothing: the server crashed, but not with {named!r}." + died_of(crash, changes), 3)
    whole = []
    for line in failures:
        message = line.split("] ", 2)[-1] if "] " in line else line
        whole.append(message.split(": ", 1)[-1])
    if target[0] == "unit" and compiled:
        count, found = unit_results(started)
        if LIGHT and not count:
            last = "\n".join(output.splitlines()[-6:])
            if BASELINE_RAN:
                return say("Proved nothing: the run wrote no test results, though the baseline did: fastTest's JVM may have died, hung or "
                           "run out of time with the fault in. The last lines were:\n" + last, 3)
            return say(f"Proved nothing: the run {OFF_FAST_LIST}, or it died before writing its results. The last lines were:\n" + last, 3)
        ran = ran or count > 0
        passed = passed or (count > 0 and not found and code == 0)
        failures = failures or found
        whole = whole if whole else list(found)
    for line in whole:
        print(cut(line))
    if not compiled:
        return say("Proved nothing: the code didn't compile with this fault.", 3)
    if failures:
        print(f"Caught: {len(failures)} failed.", flush=True)
        same_cut(whole)
        tests = tests_of(target) or []
        # A run prints the lines of ten tests at most: past that a missing one says nothing.
        passed = by_test(tests, failures)[1] if 1 < len(tests) <= GROUP_TESTS else []
        if passed:
            print(unseen(passed), flush=True)
        return 0
    if passed:
        if LIGHT and target[0] == "unit":
            print(LIGHT_SKIPS, file=sys.stderr, flush=True)
        return say("NOT caught: every test passed with the fault in.", 1)
    if not ran:
        return say("Proved nothing: no test ran." + died_of(output, changes) + " The last lines were:\n" + "\n".join(output.splitlines()[-6:]), 3)
    # A server that died on the fault ran its tests and never got to report them.
    return say("Proved nothing it can read: the run ended with no result." + died_of(output, changes) + " The last lines were:\n"
               + "\n".join(output.splitlines()[-6:]), 3)


VERDICTS = {0: "caught", 1: "NOT caught", 3: "proved nothing"}

EXCEPTION = re.compile(r"^(?:Caused by: |Exception in thread \"[^\"]*\" )?((?:[a-z_][\w$]*\.)+[A-Z][\w$]*(?:Exception|Error)\b)(?::\s*(.*))?$")
FRAME = re.compile(r"^\s+at (?:\S*/)?([\w$.<>]+)\(([\w$]+\.java):(\d+)\)")


def crash_cause(output, files=()):
    """The exception a run that proved nothing died of, and where (n1217q-idea-fault-crash-cause: a server that crashed on the
    fault said only "no test ran", and finding the crash took a log hunt): the first exception with a stack frame in a faulted
    file, else the first with a frame of ours, else the first, as "Name: message, at Class.method(File.java:N)". None when the
    output names no exception."""
    names = {Path(f).name for f in files}
    blocks = []
    for line in output.splitlines():
        found = EXCEPTION.match(line.strip())
        if found:
            blocks.append([found.group(1), (found.group(2) or "").strip(), []])
        elif blocks and FRAME.match(line):
            frame = FRAME.match(line)
            blocks[-1][2].append((frame.group(1), frame.group(2), frame.group(3)))
    if not blocks:
        return None

    def said(block, frame):
        name, message, _ = block
        return cut(name + (f": {message}" if message else "")) + (f", at {frame[0]}({frame[1]}:{frame[2]})" if frame else "")

    for keep in (lambda f: f[1] in names, lambda f: f[0].startswith("com.voidreclaimer.")):
        for block in blocks:
            frame = next((f for f in block[2] if keep(f)), None)
            if frame:
                return said(block, frame)
    return said(blocks[0], blocks[0][2][0] if blocks[0][2] else None)


def died_of(output, changes):
    """The line naming what a run died of, or nothing."""
    cause = crash_cause(output, list(changes))
    return f"\nIt died of {cause}." if cause else ""


def chained(number, target, edits, warm=False, run_one=None, logs=None):
    """One fault of a chain: run once with its whole output kept, and once more if it was not caught or proved nothing (known issue
    L211), the second run being its verdict. Returns that verdict's exit status."""
    global CHAIN_AT
    CHAIN_AT = number
    try:
        return chained_run(number, target, edits, warm, run_one, logs)
    finally:
        CHAIN_AT = None


def chained_run(number, target, edits, warm, run_one, logs):
    run_one = run_one or one
    log = (logs or CHAIN_LOGS) / f"fault-chain-{number}.log"
    first = run_one(target, edits, warm, keep=log)
    if first == 0:
        log.unlink(missing_ok=True)
        return 0
    print(f"== fault {number} again ({VERDICTS.get(first, first)} in the chain; a fault missed in a chain has been caught alone, known issue "
          f"L211; the first run's output is in {log})", flush=True)
    again = run_one(target, edits, warm)
    if again != first:
        print(f"== fault {number}: {VERDICTS.get(first, first)} in the chain, {VERDICTS.get(again, again)} run again: keep {log} for "
              "known issue L211", flush=True)
    return again


def say(message, code):
    print(message, file=sys.stderr, flush=True)
    return code


if __name__ == "__main__":
    main()
