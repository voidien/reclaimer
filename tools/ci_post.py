#!/usr/bin/env python3
"""Posts a full test run's result to Mission Control's inbox (the owner's go, 2026-12-04, ci-post-result), at no model cost.

tools/ci-local.sh calls it once when a run ends:

    python3 tools/ci_post.py --machine HOST --result green|red --commit HASH --seconds N --seed N --scope all|no-restart [--failed STEPS]

It sends {machine, kind, text, hash} to URL/api/event?t=KEY (tools/mission/inbox.py reads that shape). The kind is `full-ci` at the whole
scope and `ci-partial` for anything less (a --no-restart run), so only a whole run can count as "passed". It never raises, never changes
the CI's exit status (it always exits 0), gives up after 5 seconds and prints one line.

Where it posts (settings stay in ~/.config, never in the repository):
  the address   VR_MISSION_URL, else the first line of ~/.config/void-reclaimer/mission-url (for example http://omen:8765);
                with neither it prints "not posted: no Mission address set"
  the key       the file VR_MISSION_KEY_FILE, else ~/.config/void-reclaimer/mission-token (the key tools/mission/server.py --lan prints)
A missing key file is not an error: the post goes without a key, which a server that wants one answers with 403 (one line says so).
The key and the full address are never printed. Python standard library only.
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

sys.dont_write_bytecode = True

TIMEOUT = 5            # seconds the whole post may take
CONFIG_DIR = os.path.join(os.path.expanduser("~"), ".config", "void-reclaimer")
KIND_FULL = "full-ci"
KIND_PARTIAL = "ci-partial"
MAX_TEXT = 500         # inbox.MAX_TEXT
NAME = re.compile(r"[^A-Za-z0-9._-]+")


def kind_for(scope):
    """full-ci only for the whole scope: a run that skipped anything is ci-partial, whatever its result."""
    return KIND_FULL if scope == "all" else KIND_PARTIAL


def duration(seconds):
    """A run's length as a reader says it: "45 s" under a minute and a half, else whole minutes ("23 min")."""
    try:
        seconds = int(seconds)
    except (TypeError, ValueError):
        return ""
    return "%d s" % seconds if seconds < 90 else "%d min" % round(seconds / 60)


def make_text(result, seconds, seed, scope, failed=""):
    """A plain sentence for the page (the owner's presentation rule, 12-04): "Full test run passed in 23 min", "... failed in 23 min:
    aeronautics", "Partial test run (no restart tests) passed in 15 min", with the batch-order seed last. tools/mission/collect.py reads
    the tone of a full-ci or ci-partial event from its word "passed" or "failed"."""
    run = "Full test run" if scope == "all" else "Partial test run (no restart tests)"
    text = "%s %s" % (run, "passed" if result == "green" else "failed")
    took = duration(seconds)
    if took:
        text += " in " + took
    failed = " ".join(str(failed or "").split())
    if failed:
        text += ": " + failed
    if seed not in (None, ""):
        text += " (test order seed %s)" % seed
    return text[:MAX_TEXT]


def make_body(machine, kind, result, commit, seconds, seed, scope, failed=""):
    """The JSON bytes of the event. The machine is cut to the inbox's word shape and the hash dropped when it is not one."""
    word = NAME.sub("-", str(machine or "")).strip("-.")[:40] or "unknown"
    event = {"machine": word, "kind": kind, "text": make_text(result, seconds, seed, scope, failed)}
    if re.fullmatch(r"[0-9A-Za-z]{4,64}", str(commit or "")):
        event["hash"] = commit
    return json.dumps(event).encode("utf-8")


def settings_url(environ=None, config_dir=None):
    environ = os.environ if environ is None else environ
    url = (environ.get("VR_MISSION_URL") or "").strip()
    if url:
        return url
    try:
        with open(os.path.join(config_dir or CONFIG_DIR, "mission-url")) as handle:
            return (handle.readline() or "").strip()
    except OSError:
        return ""


def settings_key_file(environ=None, config_dir=None):
    environ = os.environ if environ is None else environ
    return (environ.get("VR_MISSION_KEY_FILE") or "").strip() or os.path.join(config_dir or CONFIG_DIR, "mission-token")


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None   # the key must go to the address that was set and nowhere else


def post(url, key_file, machine, kind, result, commit, seconds, seed, scope, failed="", timeout=TIMEOUT):
    """The one line to print. Never raises."""
    try:
        return _post(url, key_file, machine, kind, result, commit, seconds, seed, scope, failed, timeout)
    except Exception as problem:  # noqa: BLE001: a post must never change the CI's outcome
        return "not posted: %s" % type(problem).__name__


def _post(url, key_file, machine, kind, result, commit, seconds, seed, scope, failed, timeout):
    if not url:
        return "not posted: no Mission address set"
    parts = urllib.parse.urlsplit(url.strip())
    if parts.scheme not in ("http", "https") or not parts.hostname:
        return "not posted: the Mission address must start with http:// or https://"
    key = ""
    missing_key = False
    if key_file:
        try:
            with open(key_file) as handle:
                key = handle.read().strip()
        except OSError:
            missing_key = True
    query = "t=" + urllib.parse.quote(key, safe="") if key else ""
    target = urllib.parse.urlunsplit((parts.scheme, parts.netloc, parts.path.rstrip("/") + "/api/event", query, ""))
    request = urllib.request.Request(target, data=make_body(machine, kind, result, commit, seconds, seed, scope, failed),
                                     headers={"Content-Type": "application/json"}, method="POST")
    where = parts.hostname
    try:
        with urllib.request.build_opener(_NoRedirect).open(request, timeout=timeout) as answer:
            status = answer.status
    except urllib.error.HTTPError as problem:
        hint = " (no key file found; set VR_MISSION_KEY_FILE)" if missing_key and problem.code == 403 else ""
        return "not posted: %s answered %d%s" % (where, problem.code, hint)
    except (urllib.error.URLError, OSError, ValueError) as problem:
        reason = getattr(problem, "reason", problem)
        return "not posted: could not reach %s (%s)" % (where, type(reason).__name__)
    return "posted %s to %s (%d)" % (kind, where, status)


def main(argv=None):
    ask = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    ask.add_argument("--machine", required=True)
    ask.add_argument("--result", required=True, choices=("green", "red"))
    ask.add_argument("--commit", default="")
    ask.add_argument("--seconds", type=int, default=0)
    ask.add_argument("--seed", default="")
    ask.add_argument("--scope", default="all", choices=("all", "no-restart"))
    ask.add_argument("--failed", default="")
    try:
        args = ask.parse_args(argv)
    except SystemExit:
        print("not posted: bad arguments")
        return 0
    print(post(settings_url(), settings_key_file(), args.machine, kind_for(args.scope), args.result, args.commit, args.seconds,
               args.seed, args.scope, args.failed))
    return 0


if __name__ == "__main__":
    sys.exit(main())
