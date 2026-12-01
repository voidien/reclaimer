#!/usr/bin/env python3
"""One JSON line for every check that tools/verify.sh and tools/ci-local.sh run, and a reader for them.

    python3 tools/run_log.py append TOOL SUITE RESULT SECONDS [LOG] [--sha COMMIT]
    python3 tools/run_log.py read [--since YYYY-MM-DD] [--tool verify|ci] [--json]
    python3 tools/run_log.py slow SUITE SECONDS

The log is void-reclaimer-runs.jsonl in the repository's common git directory, beside the list tools/verified.sh reads: every worktree
shares it, no checkout tracks it, and no merge can conflict on it. A line holds the time, the commit, the branch, the machine, the tool
(verify or ci), the suite (the check's name: build, data, main, aero, a restart test, or "all" for the whole run), the batch-order seed
when one was set (VR_SHUFFLE), the seconds, the result (ok or fail) and, from the check's own log, the tests that failed.
VR_RUN_LOG moves the file (the tool's own test uses it). Appending never fails a run: any error here is printed and swallowed.

read prints, for the lines it keeps: runs and failures by suite with the median and 90th-percentile seconds, the tests that failed most,
and the flaky ones: a suite that both failed and passed on one commit.

slow is what tools/verify.sh asks after its main GameTest suite passes (the owner's answer n1201a-i-tests, 2026-11-30): it prints one
warning line, and never fails, when SECONDS is more than 20% over the median of that suite's passing verify runs on this machine in the
last 7 days, and says nothing when there are fewer than 10 such runs to judge by."""
import fcntl
import json
import os
import re
import socket
import statistics
import subprocess
import sys
import time
from datetime import datetime, timedelta

FAILED = re.compile(r"LogTestReporter\]: (\S+) failed at|^(\S+Test\S*) > (\S+)\(\) FAILED|^FAIL +(\S+)", re.M)


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True).stdout.strip()


def path():
    return os.environ.get("VR_RUN_LOG") or os.path.join(git("rev-parse", "--git-common-dir"), "void-reclaimer-runs.jsonl")


def failing(log):
    try:
        with open(log, errors="replace") as handle:
            text = handle.read()
    except OSError:
        return []
    names = []
    for match in FAILED.finditer(text):
        name = match.group(1) or (match.group(2) + "." + match.group(3) if match.group(2) else match.group(4))
        if name and name not in names:
            names.append(name)
    return names[:20]


def append(argv):
    tool, suite, result, seconds = argv[:4]
    rest = argv[4:]
    sha = None
    if "--sha" in rest:
        at = rest.index("--sha")
        sha = rest[at + 1]
        rest = rest[:at] + rest[at + 2:]
    log = rest[0] if rest else None
    line = {
        "time": time.strftime("%Y-%m-%dT%H:%M:%S%z"),
        "sha": git("rev-parse", "--short=10", sha or "HEAD"),
        "branch": git("rev-parse", "--abbrev-ref", "HEAD"),
        "dirty": bool(git("status", "--porcelain", "--", "src", "tools", "build.gradle", "gradle.properties")),
        "machine": socket.gethostname(),
        "tool": tool,
        "suite": suite,
        "seed": os.environ.get("VR_SHUFFLE") or None,
        "seconds": int(seconds),
        "result": result,
        "failing": failing(log) if log and result != "ok" else [],
    }
    with open(path(), "a") as handle:
        fcntl.flock(handle, fcntl.LOCK_EX)
        handle.write(json.dumps(line) + "\n")


def lines(since=None, tool=None):
    kept = []
    try:
        with open(path()) as handle:
            for raw in handle:
                try:
                    line = json.loads(raw)
                except ValueError:
                    continue
                if since and line["time"][:10] < since:
                    continue
                if tool and line["tool"] != tool:
                    continue
                kept.append(line)
    except OSError:
        pass
    return kept


def summary(kept):
    suites = {}
    for line in kept:
        suites.setdefault((line["tool"], line["suite"]), []).append(line)
    rows = []
    for (tool, suite), runs in sorted(suites.items()):
        seconds = sorted(run["seconds"] for run in runs)
        rows.append({
            "tool": tool, "suite": suite, "runs": len(runs), "failed": sum(run["result"] != "ok" for run in runs),
            "p50": int(statistics.median(seconds)), "p90": seconds[min(len(seconds) - 1, int(0.9 * len(seconds)))],
        })
    tests = {}
    for line in kept:
        for name in line["failing"]:
            tests[name] = tests.get(name, 0) + 1
    by_commit = {}
    for line in kept:
        if not line.get("dirty"):
            by_commit.setdefault((line["sha"], line["tool"], line["suite"]), set()).add(line["result"])
    flaky = sorted(key for key, results in by_commit.items() if len(results) > 1)
    return {"suites": rows, "failing_tests": sorted(tests.items(), key=lambda item: -item[1])[:30], "flaky": flaky}


SLOW_OVER = 1.2
SLOW_DAYS = 7
SLOW_RUNS = 10


def slow(suite, seconds, now=None):
    """The warning for a passing verify run of SUITE that took SECONDS, or None: more than 20% over the median of the suite's passing
    verify runs on this machine over the last week, and only with at least SLOW_RUNS of them. The run itself is not in the log yet."""
    now = now or datetime.now().astimezone()
    machine = socket.gethostname()
    runs = []
    for line in lines(tool="verify"):
        if line.get("suite") != suite or line.get("result") != "ok" or line.get("machine") != machine:
            continue
        try:
            when = datetime.strptime(line["time"], "%Y-%m-%dT%H:%M:%S%z")
        except (KeyError, ValueError):
            continue
        if now - when <= timedelta(days=SLOW_DAYS):
            runs.append(line["seconds"])
    if len(runs) < SLOW_RUNS:
        return None
    median = statistics.median(runs)
    if seconds <= SLOW_OVER * median:
        return None
    return (f"slow  {suite} took {seconds} s, {round(100 * (seconds / median - 1))}% over its median of {median:g} s "
            f"({len(runs)} passing runs on this machine in the last {SLOW_DAYS} days): compare the batch start times "
            f"(\"Running test batch\") in build/gametest-{suite}.log with a run from before to find the batch that grew")


def read(argv):
    since = argv[argv.index("--since") + 1] if "--since" in argv else None
    tool = argv[argv.index("--tool") + 1] if "--tool" in argv else None
    kept = lines(since, tool)
    result = summary(kept)
    if "--json" in argv:
        print(json.dumps(result))
        return
    print(f"{len(kept)} lines in {path()}")
    for row in result["suites"]:
        print(f"{row['tool']:7} {row['suite']:28} runs {row['runs']:5}  failed {row['failed']:4}  p50 {row['p50']:5} s  p90 {row['p90']:5} s")
    if result["failing_tests"]:
        print("tests that failed most:")
        for name, count in result["failing_tests"]:
            print(f"  {count:4}  {name}")
    if result["flaky"]:
        print("failed and passed on one clean commit (flaky, or fixed without a commit):")
        for sha, tool, suite in result["flaky"]:
            print(f"  {sha} {tool} {suite}")


if __name__ == "__main__":
    if len(sys.argv) >= 6 and sys.argv[1] == "append":
        try:
            append(sys.argv[2:])
        except Exception as error:  # a log line must never fail a run
            print(f"run_log: not written: {error}", file=sys.stderr)
    elif len(sys.argv) == 4 and sys.argv[1] == "slow":
        try:
            warning = slow(sys.argv[2], int(sys.argv[3]))
            if warning:
                print(warning)
        except Exception as error:  # a warning must never fail a run
            print(f"run_log: no slow check: {error}", file=sys.stderr)
    elif len(sys.argv) >= 2 and sys.argv[1] == "read":
        read(sys.argv[2:])
    else:
        print(__doc__, file=sys.stderr)
        sys.exit(2)
