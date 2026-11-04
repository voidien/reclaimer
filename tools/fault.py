#!/usr/bin/env python3
"""Breaks something on purpose, runs its test, reads how it failed and puts the code back.

A test nobody has seen fail proves little (CLAUDE.md, "Testing"). This does that check in one step:

    tools/fault.py "main aShotNeedsAllItsParts" src/.../Launcher.java 'old text' 'new text' [file old new ...]

The first argument is what to run: "main FILTER" or "aero FILTER" for tools/gametest.sh, "restart main NAME" or "restart aero NAME" for
tools/restart-test.sh, and "unit FILTER" for ./gradlew test --tests. Each old text has to be in its file exactly once, and the new text
can be empty. Files go back afterwards, whatever happens. It prints the failures, and exits:

    0  the fault was caught: a test failed
    1  the fault was NOT caught: everything passed
    2  it was used wrongly, or the old text isn't there
    3  it proved nothing: the code didn't compile, or no test ran
"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TIMEOUT_SECONDS = 500
LINE = 200


def fail(message, code):
    print(message, file=sys.stderr)
    sys.exit(code)


def parse(argv):
    if len(argv) < 5 or (len(argv) - 2) % 3 != 0:
        fail(__doc__, 2)
    edits = [(ROOT / argv[i], argv[i + 1], argv[i + 2]) for i in range(2, len(argv), 3)]
    return argv[1].split(), edits


def command(target):
    kind = target[0]
    if kind in ("main", "aero") and len(target) == 2:
        return ["tools/gametest.sh", kind, target[1]]
    if kind == "restart" and len(target) == 3:
        return ["tools/restart-test.sh", target[1], target[2]]
    if kind == "unit" and len(target) == 2:
        return ["./gradlew", "test", "-q", "--tests", target[1]]
    fail("Run what? Use 'main FILTER', 'aero FILTER', 'restart main NAME' or 'unit FILTER'.", 2)


def apply(edits):
    originals = {}
    for path, old, new in edits:
        if not path.is_file():
            fail(f"No such file: {path}", 2)
        text = path.read_text()
        count = text.count(old)
        if count != 1:
            fail(f"{path.name}: the old text is there {count} times, and has to be there once: {old[:70]!r}", 2)
        originals.setdefault(path, text)
        path.write_text(text.replace(old, new, 1))
    return originals


def unit_results(since, folder=ROOT / "build" / "test-results" / "test"):
    """What a unit run wrote, from JUnit's XML: Gradle's -q prints no test names, so the output alone can't say. Tests run, and each failure."""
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


def read(output):
    failures = [line for line in output.splitlines() if re.search(r" failed at |AssertionFailedError|FAILED$", line)]
    passed = re.search(r"All \d+ required tests passed", output) is not None
    compiled = "error:" not in output and "Compilation failed" not in output
    ran = passed or bool(re.search(r"\d+ required tests? failed", output)) or bool(failures)
    return failures, passed, compiled, ran


def main():
    target, edits = parse(sys.argv)
    run = command(target)
    originals = apply(edits)
    started = time.time()
    try:
        done = subprocess.run(run, cwd=ROOT, capture_output=True, text=True, timeout=TIMEOUT_SECONDS)
        output = done.stdout + done.stderr
    except subprocess.TimeoutExpired as expired:
        output = str(expired.stdout or "")
        done = None
    finally:
        for path, text in originals.items():
            path.write_text(text)
    failures, passed, compiled, ran = read(output)
    shown = []
    for line in failures:
        message = line.split("] ", 2)[-1] if "] " in line else line
        shown.append(message.split(": ", 1)[-1][:LINE])
    if target[0] == "unit" and compiled:
        count, found = unit_results(started)
        ran = ran or count > 0
        passed = passed or (count > 0 and not found and done is not None and done.returncode == 0)
        failures = failures or found
        shown = shown if shown else [line[:LINE] for line in found]
    for line in shown:
        print(line)
    if not compiled:
        fail("Proved nothing: the code didn't compile with this fault.", 3)
    if failures:
        print(f"Caught: {len(failures)} failed.")
        sys.exit(0)
    if passed:
        fail("NOT caught: every test passed with the fault in.", 1)
    if not ran:
        fail("Proved nothing: no test ran. The last lines were:\n" + "\n".join(output.splitlines()[-6:]), 3)
    # A server that died on the fault ran its tests and never got to report them.
    fail("Proved nothing it can read: the run ended with no result. The last lines were:\n" + "\n".join(output.splitlines()[-6:]), 3)


if __name__ == "__main__":
    main()
