#!/usr/bin/env python3
"""Breaks something on purpose, runs its test, reads how it failed and puts the code back.

A test nobody has seen fail proves little (CLAUDE.md, "Testing"). This does that check in one step:

    tools/fault.py "main aShotNeedsAllItsParts" src/.../Launcher.java 'old text' 'new text' [file old new ...]

The first argument is what to run: "main FILTER" or "aero FILTER" for tools/gametest.sh, "restart main NAME" or "restart aero NAME" for
tools/restart-test.sh, and "unit FILTER" for ./gradlew test --tests. Each old text has to be in its file exactly once, and the new text
can be empty. Files go back afterwards, whatever happens: an error, its timeout, or SIGTERM, SIGINT or SIGHUP (a Bash timeout sends
one), which also stops the run it started. Before the fault goes in, the files are written to .fault-backup.json, so even a SIGKILL
loses nothing: `tools/fault.py --restore` puts them back, and tools/ship.sh and tools/verify.sh refuse to run while that file is there.
It prints the failures, and exits:

    0  the fault was caught: a test failed
    1  the fault was NOT caught: everything passed
    2  it was used wrongly, or the old text isn't there
    3  it proved nothing: the code didn't compile, or no test ran
"""
import json
import os
import re
import signal
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BACKUP = ROOT / ".fault-backup.json"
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


def apply(changes, backup=BACKUP):
    """Writes the backup, then the fault. Refuses while an earlier run's backup is there: its fault may still be in."""
    if backup.exists():
        fail(f"A fault from an earlier run may still be in ({backup.name} is there): run tools/fault.py --restore first.", 2)
    backup.write_text(json.dumps([{"path": str(path), "original": original, "faulted": faulted}
                                  for path, (original, faulted) in changes.items()]))
    for path, (_, faulted) in changes.items():
        path.write_text(faulted)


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
            path.write_text(entry["original"])
        elif now != entry["original"]:
            left.append(str(path))
    if not left:
        backup.unlink()
    return left


def _stop(signum, frame):
    raise SystemExit(128 + signum)


def run_faulted(run, changes, backup=BACKUP, timeout=TIMEOUT_SECONDS):
    """Puts the fault in, runs `run` in its own process group and puts the code back, whatever happens. Returns the run's output and
    its exit code, None if it ran out of time. A signal stops the whole group (Gradle under a shell script too) and exits 128 + its number, after the restore."""
    for sig in (signal.SIGTERM, signal.SIGHUP):
        signal.signal(sig, _stop)
    apply(changes, backup)
    try:
        process = subprocess.Popen(run, cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, start_new_session=True)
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
        if left:
            print(f"Changed since the fault went in, so left alone: {', '.join(left)}. Put them right by hand from {backup}, "
                  "then delete it.", file=sys.stderr)


def _kill(process):
    try:
        os.killpg(process.pid, signal.SIGKILL)
    except ProcessLookupError:
        pass
    process.wait()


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
    if sys.argv[1:] == ["--restore"]:
        left = restore()
        if left is None:
            print("No fault to put back.")
        elif left:
            fail(f"Put back what still held the fault; changed since, so left alone: {', '.join(left)}. "
                 f"Put them right by hand from {BACKUP}, then delete it.", 1)
        else:
            print("Put the code back.")
        return
    target, edits = parse(sys.argv)
    run = command(target)
    changes = plan(edits)
    started = time.time()
    output, code = run_faulted(run, changes)
    failures, passed, compiled, ran = read(output)
    shown = []
    for line in failures:
        message = line.split("] ", 2)[-1] if "] " in line else line
        shown.append(message.split(": ", 1)[-1][:LINE])
    if target[0] == "unit" and compiled:
        count, found = unit_results(started)
        ran = ran or count > 0
        passed = passed or (count > 0 and not found and code == 0)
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
