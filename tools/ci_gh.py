#!/usr/bin/env python3
"""The full CI on the GitHub mirror's Actions (the owner, 2026-12-09: the full CI moves off the Omen to GitHub), read and started
through gh, which the guard lets read runs and start the Build workflow on main.

    python3 tools/ci_gh.py [--status]       main's last finished Build run: green or red, its commit, seed and time, and what runs now
    python3 tools/ci_gh.py --record [--run ID]
                                            writes the newest green run on main (or run ID) into the record through tools/ci_reset.py,
                                            as a run of tools/ci-local.sh was: then ship the three files it names as their own PR
    python3 tools/ci_gh.py --start [--seed N]
                                            starts the Build workflow on main: gh workflow run build.yml --ref main [-f seed=N]

--status exits 3 when the last finished run is red, so a watcher sees a red main at once; 0 when green or nothing has finished; 2 when
gh cannot be read. A cancelled or skipped run is passed over: a newer push took its place. A run's seed is the one it was started with
(its title, "Build on main, seed N"), else the first 8 hex digits of its commit as a number, as the workflow's GameTests step takes it.
VR_GH_RUNS=FILE reads the runs from FILE (gh run list's JSON) in place of GitHub, for the tests.
"""
import datetime
import json
import os
import re
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import ci_reset  # noqa: E402

REPO = os.environ.get("VR_GH_REPO", "voidien/reclaimer")
FIELDS = "databaseId,headSha,status,conclusion,event,displayTitle,startedAt,updatedAt,url"
PASSED_OVER = ("cancelled", "skipped")
MACHINE = "GitHub Actions"
USAGE = "usage: python3 tools/ci_gh.py [--status] | --record [--run ID] | --start [--seed N]"


class GhError(Exception):
    pass


def runs(limit=30):
    """main's Build runs, newest first, as gh run list gives them."""
    path = os.environ.get("VR_GH_RUNS")
    if path:
        try:
            with open(path, encoding="utf-8") as handle:
                return json.load(handle)
        except (OSError, ValueError) as error:
            raise GhError(str(error)) from error
    try:
        done = subprocess.run(["gh", "run", "list", "-R", REPO, "-w", "build.yml", "-b", "main", "-L", str(limit), "--json", FIELDS],
                              capture_output=True, text=True, timeout=60)
    except (OSError, subprocess.SubprocessError) as error:
        raise GhError(str(error)) from error
    if done.returncode != 0:
        raise GhError((done.stderr or done.stdout).strip().splitlines()[-1] if (done.stderr or done.stdout).strip() else "gh failed")
    return json.loads(done.stdout or "[]")


def seed_of(run):
    found = re.search(r"\bseed (\d+)\b", run.get("displayTitle") or "")
    if run.get("event") == "workflow_dispatch" and found:
        return int(found.group(1))
    return int(run["headSha"][:8], 16)


def when(stamp):
    return datetime.datetime.fromisoformat(stamp.replace("Z", "+00:00"))


def seconds_of(run):
    return max(0, int((when(run["updatedAt"]) - when(run["startedAt"])).total_seconds()))


def finished(all_runs):
    """The finished runs that count, newest first: not cancelled or skipped."""
    return [run for run in all_runs if run.get("status") == "completed" and run.get("conclusion") not in PASSED_OVER]


def ago(run, now):
    minutes = int((now - when(run["updatedAt"])).total_seconds() // 60)
    return f"{minutes} min ago" if minutes < 120 else f"{minutes // 60} h ago"


def status_line(all_runs, now=None):
    """(line, red): the last finished run and what is running."""
    now = now or datetime.datetime.now(datetime.timezone.utc)
    done = finished(all_runs)
    going = [run for run in all_runs if run.get("status") in ("queued", "in_progress", "waiting", "pending", "requested")]
    parts = []
    red = False
    if done:
        last = done[0]
        red = last.get("conclusion") != "success"
        word = "green" if not red else f"RED ({last.get('conclusion')})"
        parts.append(f"{word} on {last['headSha'][:9]}, {seconds_of(last)} s, seed {seed_of(last)}, {ago(last, now)}: {last.get('url', '')}")
    else:
        parts.append("no finished run on main")
    if going:
        parts.append("running: " + ", ".join(f"{run['headSha'][:9]} ({run.get('status')})" for run in going))
    return "GitHub: " + "; ".join(parts), red


def record(all_runs, run_id=None):
    """tools/ci_reset.py's arguments for the newest green run on main, or run_id's; raises GhError when there is none."""
    done = [run for run in finished(all_runs) if run.get("conclusion") == "success"]
    if run_id is not None:
        done = [run for run in all_runs if str(run.get("databaseId")) == str(run_id)]
        if not done or done[0].get("conclusion") != "success":
            raise GhError(f"run {run_id} is not a green run on main")
    if not done:
        raise GhError("no green run on main among the last runs")
    run = done[0]
    return ["--seed", str(seed_of(run)), run["headSha"], str(seconds_of(run)), MACHINE, f"run {run['databaseId']}"]


def start(seed=None):
    command = ["gh", "workflow", "run", "build.yml", "-R", REPO, "--ref", "main"]
    if seed is not None:
        command += ["-f", f"seed={seed}"]
    return subprocess.run(command).returncode


def main(argv):
    if argv[:1] in ([], ["--status"]) and len(argv) <= 1:
        try:
            line, red = status_line(runs())
        except GhError as error:
            print(f"GitHub: not read ({error})")
            return 2
        print(line)
        return 3 if red else 0
    if argv[:1] == ["--record"] and len(argv) in (1, 3) and (len(argv) == 1 or argv[1] == "--run"):
        try:
            args = record(runs(), argv[2] if len(argv) == 3 else None)
        except GhError as error:
            print(f"nothing recorded: {error}", file=sys.stderr)
            return 1
        return ci_reset.main(args)
    if argv[:1] == ["--start"] and (len(argv) == 1 or (len(argv) == 3 and argv[1] == "--seed" and argv[2].isdigit())):
        return start(int(argv[2]) if len(argv) == 3 else None)
    print(USAGE, file=sys.stderr)
    return 2


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
