"""Mission Control at a glance (the owner's words, 2026-12-04: "There is a lot of data on the screen, but it's hard to know what I am
looking at exactly"; the phone is the main screen). Pure functions over a collect.py snapshot, no files and no commands:

  right_now   one plain sentence per lane that has an agent working, and the heavy lock (one big job at a time): free, or busy with
              what and for how long, and how many wait.
  needs_you   only what waits on the owner: a failed agent whose PR has not landed and whose step was not redone and finished since
              (redone_map), work handed back unmerged that has not landed later
              (once its lane stopped), a red or overdue full CI, a heavy job holding the lock too long (or far past its usual time),
              the lock held with no job it can name, an agent quiet too long while still marked working, a worktree holding work
              not on main with no agent in it, a plan change that could start now but would change files live work holds (plan_overlap_items),
              a source that could not be read. Each item says how it waits ("how", HOW): failed,
              stalled, heads_up or unread. The page draws it as the attention strip at the top, hidden when empty.
  health      the last full CI and when the next one is due, and the PR plans' progress.
  last_12h    counts: landed on main, failed agents, and "stalled": the stalled items of needs_you (one definition, stalled_items).
  lanes       the work grouped by lane (a workflow run, or one Agent-tool agent alone), newest first, and inside a lane one line per PR:
              the agents that share the slug after the ':' of their label (build, check, land, fix), its plain title (from its merge on
              main when it landed) and its stages.
  problems    the problems the finished agents listed, split into the ones worth a look and the routine ones (a builder's "Not shipped,
              as asked", "not seen in a browser", "the full CI is due", a fold-size warning and the like).
"""
import fnmatch
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
if HERE not in sys.path:
    sys.path.insert(0, HERE)
import sections  # noqa: E402  (title_plain: a title as the owner reads it)
import cost  # noqa: E402  (its pure sums over the cards' own cost: no file is read here)

LOOK_HOURS = 12.0            # the "last 12 hours" counts, and how far back a failure or unshipped work still needs the owner
SILENT_AGENT_S = 15 * 60     # an agent still marked working that has been quiet this long, and is in no known wait, is counted silent
BASH_CEILING_S = 600         # the most a foreground Bash call can run: has_ended's limit for one that names no timeout
SILENT_GRACE_S = 2 * 60      # a call still running this long past its own timeout is raised even in a known wait
QUIET_S = 120                # quieter than this, a working agent's sentence says how long
STUCK_LOCK_S = 75 * 60       # the heavy lock held longer than this needs the owner (a full CI is about 25 minutes, a ship under an hour)
STUCK_FACTOR = 3             # a job also counts as stuck past this many times its kind's usual run (tools/heavy.sh --queue's guess), and
STUCK_SLACK_S = 15 * 60      # at least this long past it (a 2-minute job held for 7 minutes is not stuck), when the guess comes from
USUAL_RUNS = 3               # at least this many past runs of its kind
WORKTREE_HOURS = 24.0        # a worktree with commits not on main needs a look when its newest commit is this recent (one with changed files always)
PAGE_HOURS = 12.0            # the slim snapshot keeps an older finished lane when it ended this recently (server.page_view)
LATE_REFRESH_S = 20          # the page's "updated" line turns red when the last good refresh is older than this
STALE_FETCH_HOURS = 6        # the age of the last fetch of origin/main that the page colours amber (no alert: a quiet night is not a fault)

DOC_STALE_WINDOW = 20        # a section's design notes are checked against its last this many code merges (no alert: an amber mark on its panel)
DOC_STALE_UNTOUCHED = 14     # ... and are marked as possibly out of date when this many of them did not touch the notes (replayed on real history: 14 splits the sections 12 or fewer from the 7 with 14 to 20)
SUMMARY_STALE_MERGES = 5     # a section's written summary is greyed as out of date once this many of its merges landed after it was written
CHECKOUT_BEHIND_MAX = 0      # the main checkout counts as behind main past this many changes (no alert: the Sources list shows it amber)
CHECKOUT_BEHIND_MIN = 30     # ... once it has been behind this many minutes
OVERLAP_IGNORE = ["src/generated/*", "docs/known-issues.md", "docs/recipes.md", "docs/reachability.md",
                  "src/generated/resources/assets/void_reclaimer/lang/en_us.json", "PROGRESS.md", "docs/progress/*"]
# ^ the files every branch changes (generated data, the lists the tools build, the notes): two trees on them are no clash. Globs (a * takes a /).

# The alert limits as tools/mission/thresholds.json writes them (minutes for the long ones), with the constants above as the defaults.
# collect.snapshot() reads the file and hands its dict to glance(); read_limits() keeps every good key and falls back on a bad one.
MAIN_CHECKOUT = "the main checkout"  # how the page names the tree that has main checked out (never its folder name)
DEFAULTS = {"look_hours": LOOK_HOURS, "silent_agent_min": SILENT_AGENT_S // 60, "quiet_s": QUIET_S, "stuck_lock_min": STUCK_LOCK_S // 60,
            "stuck_factor": STUCK_FACTOR, "stuck_slack_min": STUCK_SLACK_S // 60, "usual_runs": USUAL_RUNS,
            "worktree_hours": WORKTREE_HOURS, "page_hours": PAGE_HOURS, "late_refresh_s": LATE_REFRESH_S,
            "stale_fetch_hours": STALE_FETCH_HOURS, "checkout_behind_max": CHECKOUT_BEHIND_MAX, "checkout_behind_min": CHECKOUT_BEHIND_MIN,
            "overlap_ignore": OVERLAP_IGNORE, "doc_stale_untouched": DOC_STALE_UNTOUCHED, "doc_stale_window": DOC_STALE_WINDOW,
            "summary_stale_merges": SUMMARY_STALE_MERGES}
LISTS = ("overlap_ignore",)              # a list of text, not a number
WHOLE = ("usual_runs", "checkout_behind_max", "doc_stale_untouched", "doc_stale_window", "summary_stale_merges")  # a count: a whole number
ZERO_OK = ("checkout_behind_max",)      # zero is a real limit here: any change behind counts
NOTES = ("as_of", "comment")             # the file's own notes, not limits
SHIPPERS = ("build", "land", "fix", "apply")  # the kinds of agent that merge: only they ever say merged or not merged
CHECKERS = ("check", "review", "rereview", "verify", "critic", "critique", "probe", "audit", "judge", "quality")
STAGE_ORDER = ("build", "fix", "check", "land")
GERUNDS = {"build": "building", "fix": "fixing", "check": "checking", "land": "landing", "plan": "planning", "read": "reading"}
VERBS = {"Bash": "running a command", "Read": "reading a file", "Edit": "editing", "Write": "writing a file", "Grep": "searching",
         "Glob": "searching", "Agent": "waiting on a helper", "Task": "waiting on a helper", "Skill": "loading a skill",
         "WebFetch": "reading a web page", "WebSearch": "searching the web", "ToolSearch": "loading a tool",
         "StructuredOutput": "handing in its answer", "SubagentHandback": "handing in its answer"}
MERGE_SUBJECT = re.compile(r"^Merge ([\w.+-]+(?:/[\w.+-]+)*):\s*(.*)$")
HELD = re.compile(r"(?:(\d+)d)?(?:(\d+)h)?(?:(\d+)m)?(?:(\d+)s)?$")
GUESS = re.compile(r"\bguess:.*?\bruns about (\S+?)\s*\(guess from (\d+) runs? of '([^']*)'\)")  # heavy.sh --queue's line under the holder

# Lines a builder writes on almost every run: true, but nothing for the owner to do. They stay one tap away, out of the count.
ROUTINE = [re.compile(pattern, re.I) for pattern in (
    r"\bnot shipped\b", r"\bnot ship(?:ped)? by design\b", r"\bas asked\b.*\b(?:check|ship)",
    r"\bnot (?:yet )?(?:been )?(?:seen|opened) in a (?:real )?browser\b", r"\bno browser\b",
    r"\bfull CI (?:is |was )?(?:due|overdue)\b", r"\bfull CI is due\b", r"\bdue now\b.*\bgame-code merges\b",
    r"\bfold(?:ing|ed)?\b.*\b(?:cap|over)\b", r"\bDecisions pending\b.*\bcap\b", r"__pycache__|\.pyc\b",
    r"\blight(?:\.sh)?'?s? (?:light )?list\b", r"\bdecided-alone rows?\b", r"\bRunning Decisions page\b",
    r"\bnot seen in a client\b", r"\bClient look\b",
)]


OWNER = re.compile(r"\bthe owner\b|\bowner's\b|\bmain session\b|\bneeds? (?:you|a decision|an answer)\b", re.I)


def read_limits(raw):
    """The alert limits from thresholds.json's dict: (limits, errors). Every key of DEFAULTS is there; a missing one, or one that is not
    a positive number (a whole one for usual_runs), takes its default and gets one plain line in `errors`, as does a key nobody reads."""
    limits, errors = dict(DEFAULTS), []
    if raw is None:
        return limits, errors
    if not isinstance(raw, dict):
        return limits, ["the limits are not a JSON object, so every limit is its default"]
    for key, default in DEFAULTS.items():
        if key not in raw:
            errors.append("%s is missing, so it is %s" % (key, default))
            continue
        value = raw[key]
        if key in LISTS:
            if isinstance(value, list) and all(isinstance(item, str) and item for item in value):
                limits[key] = list(value)
            else:
                errors.append("%s is %s, not a list of file patterns, so it is the built-in list" % (key, json_words(value)))
            continue
        good = isinstance(value, (int, float)) and not isinstance(value, bool) and (value >= 0 if key in ZERO_OK else value > 0) and value == value and value != float("inf")
        if good and key in WHOLE and value != int(value):
            good = False
        if not good:
            kind = ("whole number, zero or more" if key in ZERO_OK else "positive whole number") if key in WHOLE else "positive number"
            errors.append("%s is %s, not a %s, so it is %s" % (key, json_words(value), kind, default))
            continue
        limits[key] = int(value) if key in WHOLE else value
    for key in raw:
        if key not in DEFAULTS and key not in NOTES:
            errors.append("%s is not a limit anything reads" % key)
    return limits, errors


def json_words(value):
    """A bad value as short text for an error line."""
    return repr(value)[:40]


def problem_text(line):
    """A problem as one line of text: a reviewer's {"issue": ...} gives its issue."""
    if isinstance(line, dict):
        for key in ("issue", "problem", "text", "summary"):
            if isinstance(line.get(key), str):
                return line[key]
    return str(line)


def short(sha):
    return sha[:7] if isinstance(sha, str) and sha else None


def is_routine(text):
    """Whether a problem line is one of a builder's routine lines (see ROUTINE)."""
    return isinstance(text, str) and any(pattern.search(text) for pattern in ROUTINE)


def stage_of(card):
    """The stage an agent is in a PR: build, fix, check, land, or its own kind ("plan", "read"); a label with no tag ("Review L32 diff")
    goes by its first word."""
    kind = (card.get("kind") or card.get("label") or "").strip()
    word = (re.split(r"[\s\[:]", kind)[0] or "agent").lower()
    if word in ("apply",):
        return "fix"
    if word in CHECKERS:
        return "check"
    return word


def is_shipper(card):
    """An agent that merges or reports a merge: a build, land or fix agent, or any whose result says merged."""
    result = card.get("result") if isinstance(card.get("result"), dict) else {}
    return stage_of(card) in ("build", "land", "fix") or bool(result.get("merged"))


def merge_titles(merges):
    """{slug: {sha, time, title}} of main's merges ("Merge <slug>: <slug>: title" as tools/land.sh writes them), the newest of a slug."""
    out = {}
    for merge in merges or []:
        match = MERGE_SUBJECT.match(merge.get("subject") or "")
        if not match or match.group(1) in out:
            continue
        slug, title = match.group(1), match.group(2).strip()
        if title.startswith(slug + ":"):
            title = title[len(slug) + 1:].strip()
        out[slug] = {"sha": merge.get("sha"), "time": merge.get("time"), "title": title or slug}
    return out


def pr_slug(card):
    """The key a card shares with the other agents of its PR: the slug after the ':' of its label, else its whole label."""
    return card.get("slug") or card.get("label") or card.get("id")


def lane_key(card):
    """A workflow agent's lane is its run; an Agent-tool agent is a lane of its own."""
    if card.get("source") == "workflow" and card.get("run"):
        return "run:" + card["run"]
    return "agent:" + str(card.get("id"))


def doing(card, limits=None):
    """What a working agent is doing now, in words: its last tool as a verb, and how long it has been quiet."""
    limits = limits or DEFAULTS
    verb = VERBS.get(card.get("last_tool") or "", "working" if not card.get("last_tool") else "using " + str(card["last_tool"]))
    idle = card.get("idle_s")
    if isinstance(idle, int) and idle >= limits["quiet_s"]:
        return "%s, quiet for %s" % (verb, words_span(idle))
    return verb


def words_span(seconds):
    if seconds is None:
        return "?"
    if seconds < 90:
        return "%d s" % seconds
    if seconds < 5400:
        return "%d min" % round(seconds / 60)
    return "%.1f h" % (seconds / 3600)


def pending_overdue(card):
    """The card's pending call when it is still out more than its own timeout plus SILENT_GRACE_S (the wait should have ended), else None."""
    pending = card.get("pending_tool") if isinstance(card.get("pending_tool"), dict) else None
    if pending and isinstance(pending.get("age_s"), (int, float)) and isinstance(pending.get("timeout_s"), (int, float)) \
            and pending["age_s"] > pending["timeout_s"] + SILENT_GRACE_S:
        return pending
    return None


def wait_may_hold(card):
    """Whether the card's own pending call may still be running: it has one, and it is not out past its limit plus SILENT_GRACE_S. The
    limit is the timeout the call names, else BASH_CEILING_S for a Bash call (the most a foreground one can run). A helper or monitor
    call that names none has no limit to hold it to, so it cannot vouch for a card whose session is over. A card with no pending call
    (a folder-level queue wait from collect.fill_waits, which may be another agent's job in the same worktree) has nothing to vouch either."""
    pending = card.get("pending_tool") if isinstance(card.get("pending_tool"), dict) else None
    if not pending:
        return False
    limit = pending.get("timeout_s")
    if not isinstance(limit, (int, float)) or isinstance(limit, bool):
        limit = BASH_CEILING_S if pending.get("tool") == "Bash" else None
    if limit is None:
        return False
    age = pending.get("age_s")
    return not isinstance(age, (int, float)) or age <= limit + SILENT_GRACE_S


def has_ended(card, limits=None):
    """Whether a started card ended without a result: its session is over (session_ended) and it has been quiet for quiet_s. The one gate
    for the PR line's tick, the lanes, the worktrees and the Needs strip, so they change together; a card flagged session_ended while
    it still writes (a wrong flag, or the first seconds after a real end) stays working until it has been quiet that long. A card in a
    known wait (card["wait"]: a command polling tools/heavy.sh --wait, the heavy queue) stays working however long it is quiet, as
    silent_reason exempts it, but only while its own pending call may still be running (wait_may_hold): past its limit the wait should
    have ended, and a wait with no call of its own or no limit cannot keep a dead session's card alive."""
    limits = limits or DEFAULTS
    idle = card.get("idle_s")
    if card.get("wait") and wait_may_hold(card):
        return False
    return card.get("state") == "started" and bool(card.get("session_ended")) and isinstance(idle, (int, float)) and idle >= limits["quiet_s"]


def is_working(card, limits=None):
    """Whether a card is an agent at work now: started and not ended (has_ended). One that ended without a result is not working, redone
    or not: the Needs strip says "ended without a result" and the lanes and PR lines must not call it busy."""
    return card.get("state") == "started" and not has_ended(card, limits)


def pr_line(slug, cards, titles, limits=None):
    """One PR's line from the agents that share its slug (oldest first)."""
    cards = sorted(cards, key=lambda card: card.get("started") or card.get("last_activity") or "")
    merge = titles.get(slug)
    merged_hash = None
    for card in cards:
        result = card.get("result") if isinstance(card.get("result"), dict) else {}
        if result.get("merged"):
            merged_hash = result.get("mergeHash") or merged_hash
    shipping = any(is_shipper(card) for card in cards)
    landed = bool(merge) or bool(merged_hash)
    stages = []
    for card in cards:
        state = card.get("state")
        # A failed or ended agent whose step was redone and finished since (redone_by, set by glance()) is history: "redone", not red.
        # One that ended with no redo is "ended" (the Needs strip asks about it), never "running".
        stages.append({"stage": stage_of(card), "state": "redone" if card.get("redone_by") else "ended" if has_ended(card, limits)
                       else "running" if state == "started" else "failed" if state in ("failed", "unreadable") else "done", "id": card.get("id")})
    stages.sort(key=lambda item: STAGE_ORDER.index(item["stage"]) if item["stage"] in STAGE_ORDER else len(STAGE_ORDER))
    working = [card for card in cards if is_working(card, limits)]
    problems = []
    for card in cards:
        result = card.get("result") if isinstance(card.get("result"), dict) else {}
        for line in result.get("problems") or []:
            text = problem_text(line)
            # A PR that landed shipped with its notes in its progress note, so its lines are routine unless one asks for the owner.
            routine = is_routine(text) or (landed and not OWNER.search(text))
            problems.append({"text": text, "routine": routine, "agent": card.get("id"), "ended": card.get("last_activity")})
    return {
        "slug": slug, "title": merge["title"] if merge else slug,
        # Only a PR with an agent that merges says landed or not; a lane of readers says neither.
        "landed": landed if shipping or landed else None,
        "hash": short(merge["sha"] if merge else merged_hash),
        "stages": stages, "agents": [card.get("id") for card in cards],
        "running": bool(working), "now": doing(working[-1], limits) if working else None,
        "failed": any(card.get("state") in ("failed", "unreadable") and not card.get("redone_by") for card in cards) and not landed,
        "ended": max((card.get("last_activity") or "" for card in cards), default="") or None,
        "problems": problems,
    }


def build_lanes(cards, titles, limits=None):
    """The lanes, newest first, each with its PR lines (newest first) and its tally."""
    groups = {}
    for card in cards:
        groups.setdefault(lane_key(card), []).append(card)
    lanes = []
    for key, members in groups.items():
        by_slug = {}
        for card in members:
            by_slug.setdefault(pr_slug(card), []).append(card)
        prs = [pr_line(slug, group, titles, limits) for slug, group in by_slug.items()]
        prs.sort(key=lambda line: line["ended"] or "", reverse=True)
        prs.sort(key=lambda line: not line["running"])
        first = members[0]
        shipping = [line for line in prs if line["landed"] is not None]
        lanes.append({
            "key": key, "name": (first.get("workflow") or first.get("run")) if key.startswith("run:") else "Helper agent: " + str(pr_slug(first)),
            "workflow": key.startswith("run:"), "running": any(is_working(card, limits) for card in members),
            "agents": len(members), "prs": prs, "landed": sum(1 for line in shipping if line["landed"]), "total": len(shipping),
            "failed": sum(1 for line in prs if line["failed"]),
            "ended": max((card.get("last_activity") or "" for card in members), default="") or None,
            "cost": cost.lane_cost([card.get("cost") for card in members]),
        })
    lanes.sort(key=lambda lane: lane["ended"] or "", reverse=True)
    lanes.sort(key=lambda lane: not lane["running"])
    return lanes


def held_seconds(text):
    """Seconds from heavy.sh's span ("45s", "12m30s", "1h02m", "2d03h"), or None."""
    if not isinstance(text, str) or not text:
        return None
    match = HELD.match(text)
    if not match or not any(match.groups()):
        return None
    days, hours, minutes, seconds = (int(part or 0) for part in match.groups())
    return days * 86400 + hours * 3600 + minutes * 60 + seconds


def usual_run(queue):
    """What `tools/heavy.sh --queue` says the holder's kind of job usually takes: {seconds, runs, kind}, or None. It is the median of the
    last 15 runs of that kind in the job log, which heavy.sh already works out; its line is read here, nothing is counted again."""
    for line in (queue or {}).get("lines") or []:
        found = GUESS.search(line) if isinstance(line, str) else None
        if found:
            seconds = held_seconds(found.group(1))
            if seconds:
                return {"seconds": seconds, "runs": int(found.group(2)), "kind": found.group(3)}
    return None


def lock_state(queue, limits=None):
    """The heavy lock in words: {busy, what, folder, held_s, waiting, stuck, usual_s, idle}. `stuck`: held over stuck_lock_min, or over
    stuck_factor times its kind's usual run (and stuck_slack_min past it) when usual_runs or more past runs give that run. `idle`: the lock
    is held but no job it can name is running (heavy.sh sees a holder with no command)."""
    limits = limits or DEFAULTS
    queue = queue or {}
    holder = queue.get("holder")
    waiting = len(queue.get("waiters") or [])
    if not holder:
        return {"busy": False, "known": bool(queue.get("free")), "what": None, "folder": None, "held_s": None, "waiting": waiting, "stuck": False,
                "usual_s": None, "idle": False, "pid": None}
    held = held_seconds(holder.get("held_for"))
    usual = usual_run(queue)
    usual_s = usual["seconds"] if usual and usual["runs"] >= limits["usual_runs"] else None
    over_usual = held is not None and usual_s is not None and held > max(limits["stuck_factor"] * usual_s, usual_s + limits["stuck_slack_min"] * 60)
    return {"busy": True, "known": True, "what": job_words(holder.get("command")), "folder": holder.get("folder"), "held_s": held,
            "waiting": waiting, "stuck": held is not None and (held > limits["stuck_lock_min"] * 60 or over_usual), "usual_s": usual_s,
            "idle": not holder.get("command"), "pid": holder.get("pid")}


def job_words(command):
    """A heavy job's command in a few plain words: "a ship of <slug>", "a full CI", "a verify", else the command, cut."""
    text = " ".join(str(command or "").split())
    if not text:
        return "a job it cannot name"
    if "ci-local.sh" in text:
        return "a full CI run"
    if "ship.sh" in text:
        found = re.search(r'ship\.sh\s+"?([^":]+?):', text)
        return "shipping %s" % found.group(1) if found else "a ship"
    if "verify.sh" in text:
        return "a verify"
    if "gametest" in text.lower():
        return "a GameTest run"
    if "fault.py" in text:
        return "a fault check"
    return text if len(text) <= 60 else text[:57] + "..."


def ci_health(last_ci, due_line, green=None):
    """{passed, time, sha, failing, due, more, text_due, green} from the last full-CI record, ci_due.py's line and collect.last_green_ci's
    answer (the last green full run from the run log, HANDOFF.md and the inbox, each only when it is on main). `green` is {time, sha, source,
    text, waiting: {count}, last_red_text} or None. With no run-log record, a green run found elsewhere stands as the last result."""
    due_line = due_line or ""
    out = {"passed": None, "time": None, "sha": None, "failing": [], "due": "unknown", "more": None, "green": None}
    if isinstance(last_ci, dict):
        out.update(passed=last_ci.get("result") == "ok", time=last_ci.get("time"), sha=short(last_ci.get("sha")),
                   failing=[str(name) for name in last_ci.get("failing") or []][:3])
    if isinstance(green, dict):
        waiting = (green.get("waiting") or {}).get("count") or 0
        out["green"] = {"time": green.get("time"), "sha": short(green.get("sha")), "source": green.get("source"), "text": green.get("text"),
                        "waiting": waiting, "last_red_text": green.get("last_red_text"),
                        "text_waiting": "%d merge%s waiting for the next full test run" % (waiting, "" if waiting == 1 else "s")}
        if not isinstance(last_ci, dict):
            out.update(passed=True, time=green.get("time"), sha=short(green.get("sha")))
    tally = re.search(r"(\d+) of (\d+) game-code merges", due_line)
    soon = re.search(r"in (\d+) more game-code merge", due_line)
    if "overdue" in due_line:
        out["due"] = "overdue"
    elif "due now" in due_line:
        out["due"] = "now"
    elif "due soon" in due_line:
        out["due"], out["more"] = "soon", int(soon.group(1)) if soon else None
    elif "not due" in due_line:
        out["due"] = "later"
        if tally:
            out["more"] = max(0, int(tally.group(2)) - int(tally.group(1)))
    if out["due"] == "later" and out["more"] is not None:
        out["text_due"] = "next due after %d more game-code merge%s" % (out["more"], "" if out["more"] == 1 else "s")
    elif out["due"] == "later":
        out["text_due"] = "not due yet"
    elif out["due"] == "soon":
        out["text_due"] = "due soon" + (" (in %d more game-code merge%s)" % (out["more"], "" if out["more"] == 1 else "s") if out["more"] else "")
    elif out["due"] == "now":
        out["text_due"] = "due now"
    elif out["due"] == "overdue":
        out["text_due"] = "overdue: the machine that is shipping should stop and run it"
    else:
        out["text_due"] = "when it is due is unknown"
    return out


def unshipped_events(timeline, since):
    """The agents the timeline says handed back work unmerged that has not landed later, since `since`."""
    return [event["agent"] for event in timeline or [] if event.get("kind") == "agent-finished" and isinstance(event.get("agent"), dict)
            and event["agent"].get("unshipped") and (event.get("ts") or 0) >= since]


def tree_name(tree):
    """A tree's folder name."""
    return os.path.basename(str(tree.get("path") or "").rstrip("/")) or "a worktree"


def is_main_checkout(tree):
    """Whether a tree is the checkout of main itself (its branch is main: git lets only one tree have it)."""
    return tree.get("branch") == "main"


def tree_agents(tree, cards, limits=None):
    """The started agents working in a tree (one whose session ended is not working): by its folder, or by its branch when that names work (never main or a detached head, which
    any number of trees share). A reader never works in a tree (its worktree is None, its branch only a folder it looked at). Both
    live_work and the worktree alert ask this, so they never disagree on who works where."""
    name = tree_name(tree)
    branch = tree.get("branch") if tree.get("branch") not in (None, "main", "(detached)") else None
    return [card for card in cards or [] if is_working(card, limits) and not card.get("reader")
            and (card.get("worktree") == name or (branch and card.get("branch") == branch))]


def unshipped_worktrees(worktrees, cards, now, limits=None):
    """The worktrees that hold work not on main with no started shipper working in them, to be looked at: ones with changed files, and
    ones with commits ahead whose newest commit is under worktree_hours old (an older parked branch is not news).
    [{name, branch, ahead, dirty, main}] (`main`: the main checkout itself)."""
    limits = limits or DEFAULTS
    out = []
    for tree in worktrees or []:
        if not isinstance(tree, dict):
            continue
        if any(is_shipper(card) for card in tree_agents(tree, cards, limits)):
            continue
        ahead, dirty = tree.get("ahead") or 0, tree.get("dirty_files") or 0
        newest = tree.get("last_commit_ts")
        recent = isinstance(newest, (int, float)) and newest >= now - limits["worktree_hours"] * 3600
        if dirty or (ahead and recent):
            out.append({"name": tree_name(tree), "branch": tree.get("branch"), "ahead": ahead, "dirty": dirty, "main": is_main_checkout(tree)})
    return out


def live_work(worktrees, cards, lanes, plan_titles, now, limits=None):
    """The trees that hold work, each as [{tree, branch, slug, files, files_more, agents, live, label}] (a tree is a worktree's folder name).
    `agents` are the ids of the agents working in it (tree_agents). `stacked_on` names the trees below it in a stack. A tree is live when a started
    shipper works in it, it has changed files, or its newest commit is under worktree_hours old. The label is the plan PR's title when the
    slug is a plan PR (then `plan_pr` is true), else the name of the lane working in it, else the branch in words; it goes through
    sections.title_plain."""
    limits = limits or DEFAULTS
    lane_of = lanes_by_agent(lanes or [])
    out = []
    for tree in worktrees or []:
        if not isinstance(tree, dict):
            continue
        name = tree_name(tree)
        branch = tree.get("branch") if tree.get("branch") not in (None, "main", "(detached)") else None
        working = tree_agents(tree, cards, limits)
        shippers = [card for card in working if is_shipper(card)]
        newest = tree.get("last_commit_ts")
        recent = isinstance(newest, (int, float)) and newest >= now - limits["worktree_hours"] * 3600
        slugs = [card.get("slug") for card in shippers if card.get("slug")]
        slug = branch if branch in slugs else (slugs[0] if slugs else branch)  # a finished run may leave a stale started card in the same folder
        lane = next((lane_of[card.get("id")][0] for card in shippers + working if card.get("id") in lane_of
                     and not str(lane_of[card.get("id")][0]["name"]).startswith("wf_")), None)  # a run with no workflow name is only its id
        if is_main_checkout(tree):
            label = MAIN_CHECKOUT
        elif slug in (plan_titles or {}):
            label = plan_titles[slug]
        elif lane:
            label = lane["name"]
        else:
            label = (branch or name).replace("-", " ").replace("_", " ")
        out.append({"tree": name, "branch": tree.get("branch"), "slug": slug, "files": list(tree.get("files") or []),
                    "files_more": tree.get("files_more") or 0, "agents": [card.get("id") for card in working],
                    "live": bool(shippers or tree.get("dirty_files") or recent), "stacked_on": list(tree.get("stacked_on") or []),
                    "plan_pr": label != MAIN_CHECKOUT and slug in (plan_titles or {}),
                    "label": label if label == MAIN_CHECKOUT else sections.title_plain(label)[0] or label})
    return out


def count_words(count, thing):
    return "%d %s%s" % (count, thing, "" if count == 1 else "s")


def worktree_words(trees):
    """Worktrees in one sentence: "2 worktrees hold work that is not on main: w3 (a-branch, 2 commits ahead, 3 changed files), w9 (...)".
    The main checkout is its own sentence, first, without its folder or branch: "The main checkout has 1 changed file not committed."."""
    sentences = []
    for tree in trees:
        if tree.get("main"):
            sentences.append("The main checkout has %s not committed." % count_words(tree["dirty"], "changed file"))
    others = [tree for tree in trees if not tree.get("main")]
    named = []
    for tree in others[:3]:
        bits = []
        if tree["ahead"]:
            bits.append(count_words(tree["ahead"], "commit") + " ahead")
        if tree["dirty"]:
            bits.append(count_words(tree["dirty"], "changed file"))
        named.append("%s (%s%s)" % (tree["name"], tree["branch"] + ", " if tree["branch"] and tree["branch"] != "(detached)" else "", ", ".join(bits)))
    more = len(others) - len(named)
    if others:
        sentences.append("%s hold%s work that is not on main: %s%s." % (
            "%d worktrees" % len(others) if len(others) != 1 else "One worktree", "" if len(others) != 1 else "s", ", ".join(named),
            " and %d more" % more if more > 0 else ""))
    return " ".join(sentences)


def worktree_detail(trees):
    """Where the main checkout is, for behind the tap: "the main checkout is reclaimer, on main" (empty when it is not among them)."""
    return "; ".join("%s is %s, on %s" % (MAIN_CHECKOUT, tree["name"], tree["branch"]) for tree in trees if tree.get("main"))


def overlap_groups(live, limits=None):
    """The live trees that change the same files: [{trees: [live_work entries], files: [paths]}], one group for each set of trees that
    share files, biggest first. A tree stacked on another (`stacked_on`, collect_worktrees) never overlaps it. A file in
    `overlap_ignore` (generated data, the lists the tools build, the progress notes) never counts;
    a tree is in only when it is live (a shipper works in it, it has changed files or its newest commit is recent)."""
    limits = limits or DEFAULTS
    patterns = limits.get("overlap_ignore") or []
    owners = {}
    below = {}
    for tree in live or []:
        if not isinstance(tree, dict) or not tree.get("live"):
            continue
        below[tree["tree"]] = set(tree.get("stacked_on") or [])
        for path in tree.get("files") or []:
            if not any(fnmatch.fnmatchcase(path, pattern) for pattern in patterns):
                owners.setdefault(path, []).append(tree["tree"])
    by_trees = {}
    for path, trees in owners.items():
        # A branch stacked on another carries the lower branch's files in its diff against main: one stack is one piece of work, so a
        # tree stacked on another owner of the file leaves it to that one.
        trees = [name for name in trees if not below.get(name, set()) & set(trees)]
        if len(set(trees)) >= 2:
            by_trees.setdefault(frozenset(trees), []).append(path)
    order = [tree["tree"] for tree in live or [] if isinstance(tree, dict) and tree.get("live")]  # the trees keep the order live_work gave
    names = {tree["tree"]: tree for tree in live or [] if isinstance(tree, dict)}
    groups = [{"trees": [names[name] for name in order if name in trees], "files": sorted(files)} for trees, files in by_trees.items()]
    groups.sort(key=lambda group: (-len(group["trees"]), -len(group["files"]), group["trees"][0]["tree"]))
    return groups


NUMBER_WORDS = {2: "Two", 3: "Three", 4: "Four", 5: "Five", 6: "Six", 7: "Seven", 8: "Eight", 9: "Nine", 10: "Ten"}


def overlap_words(group):
    """One group in a sentence: "Three lanes are changing the same 3 files: Helm controls, Held bodies fixes and CC item 4." The lane
    labels are up front (a label two trees share gets its folder after it); the file names are not (they are the item's `detail`)."""
    trees = group["trees"]
    labels = [tree.get("label") or tree["tree"] for tree in trees]
    labels = ["%s (in %s)" % (label, tree["tree"]) if labels.count(label) > 1 else label for label, tree in zip(labels, trees)]
    named = labels[:4]
    more = len(labels) - len(named)
    who_ = ", ".join(named[:-1]) + " and " + named[-1] if len(named) > 1 else named[0]
    if more > 0:
        who_ = ", ".join(named) + " and %d more" % more
    count = len(group["files"])
    return "%s lanes are changing the same %s: %s." % (NUMBER_WORDS.get(len(trees), str(len(trees))),
                                                        "file" if count == 1 else "%d files" % count, who_)


def overlap_detail(group, cap=12):
    """The files of a group, for behind the tap: "a, b, c and 2 more"."""
    files = group["files"]
    shown = ", ".join(files[:cap])
    return shown + (" and %d more" % (len(files) - cap) if len(files) > cap else "")


def tree_labels(trees):
    """The lane labels of some live trees, a label two of them share getting its folder after it."""
    labels = [tree.get("label") or tree["tree"] for tree in trees]
    return ["%s (in %s)" % (label, tree["tree"]) if labels.count(label) > 1 else label for label, tree in zip(labels, trees)]


def trees_phrase(trees, cap=4):
    """Who is changing the files, as the subject of a sentence and its verb: the main checkout is a place ("the main checkout"), a tree
    building a plan PR is named by its work ('the lane building "Helm keeps its target"') and the other lanes by name together ("the Held
    bodies and CC item 4 lanes"); past `cap` trees, "and N more". ("the main checkout", "is") for one tree, (..., "are") for more."""
    labels = tree_labels(trees)
    shown = list(zip(trees, labels))[:cap]
    places = [MAIN_CHECKOUT for tree, _ in shown if tree.get("label") == MAIN_CHECKOUT]
    lanes = [label for tree, label in shown if tree.get("label") != MAIN_CHECKOUT and not tree.get("plan_pr")]
    plans = ['the lane building "%s"' % label for tree, label in shown if tree.get("label") != MAIN_CHECKOUT and tree.get("plan_pr")]
    if lanes:
        joined = ", ".join(lanes[:-1]) + " and " + lanes[-1] if len(lanes) > 1 else lanes[0]
        places.append("the %s %s" % (joined, "lane" if len(lanes) == 1 else "lanes"))
    places += plans
    more = len(trees) - len(shown)
    if more > 0:
        places.append("%d more" % more)
    subject = ", ".join(places[:-1]) + " and " + places[-1] if len(places) > 1 else places[0]
    return subject, "is" if len(trees) == 1 else "are"


def plan_overlap_words(plan, pr, trees, first=True):
    """One plan PR's heads-up in a sentence: 'The next Ships plan change, "Helm keeps its target", would change files the Held bodies
    lane is changing now.' `first` is false when another PR of the same plan can start now too; then it is not "the next" but "a Ships
    plan change that can start now". The files are the item's detail, not the sentence."""
    name = plan_name(plan)
    name = name if name.lower().endswith("plan") else name + " plan"
    title = sections.title_plain(pr.get("title") or pr["slug"])[0] or pr["slug"]
    subject, verb = trees_phrase(trees)
    lead = "The next %s change" % name if first else "A %s change that can start now" % name
    return '%s, "%s", would change files %s %s changing now.' % (lead, title, subject, verb)


def path_hit(pr_path, path):
    """Whether a plan PR's path names a changed file: the same path, a glob it matches, or a folder (a path ending in "/") it is in."""
    pr_path = str(pr_path)
    return pr_path == path or fnmatch.fnmatchcase(path, pr_path) or (pr_path.endswith("/") and path.startswith(pr_path))


def plan_overlap_items(plans, live, lanes, limits=None):
    """One heads-up for each plan PR that could start now (not landed, in no lane, every dependsOn landed) and would change files a live
    tree is changing: [needs_you item, kind "plan_overlap"]. A changed file in `overlap_ignore` never counts; the item's
    `detail` is the shared files. A dependency no plan PR names is not landed (no alert: it may not be startable)."""
    limits = limits or DEFAULTS
    patterns = limits.get("overlap_ignore") or []
    trees = [tree for tree in live or [] if isinstance(tree, dict) and tree.get("live")]
    if not trees:
        return []
    landed = {pr.get("slug") for plan in plans or [] for pr in plan.get("prs") or [] if (pr.get("stages") or {}).get("landed", pr.get("landed"))}
    busy = {line.get("slug") for lane in lanes or [] for line in lane.get("prs") or []} | {tree.get("slug") for tree in trees}
    out = []
    for plan in plans or []:
        ready = [pr for pr in plan.get("prs") or [] if not (pr.get("stages") or {}).get("landed", pr.get("landed"))
                 and pr.get("slug") not in busy and all(dep in landed for dep in pr.get("depends_on") or [])]
        for pr in ready:
            mine = pr.get("files") or []
            shared, owners = [], []
            for tree in trees:
                hit = [path for path in tree.get("files") or []
                       if not any(fnmatch.fnmatchcase(path, pattern) for pattern in patterns) and any(path_hit(own, path) for own in mine)]
                if hit:
                    owners.append(tree)
                    shared.extend(path for path in hit if path not in shared)
            if owners:
                out.append(need_item("plan_overlap", plan_overlap_words(plan, pr, owners, first=len(ready) == 1), {"box": "branches"},
                                     detail=overlap_detail({"files": sorted(shared)}), slug=pr["slug"]))
    return out


# How each kind of needs_you item waits on the owner, a closed set: "failed" (something broke), "stalled" (something may be stuck),
# "heads_up" (worth a look, nothing broke) and "unread" (Mission Control could not read it). A kind missing here fails need_item.
HOW = {"ci": "failed", "failed": "failed",
       "lock": "stalled", "silent": "stalled",
       "ended": "heads_up", "ci_due": "heads_up", "unshipped": "heads_up", "worktree": "heads_up", "overlap": "heads_up",
       "plan_overlap": "heads_up",
       "unreadable": "unread", "source": "unread"}
HOWS = ("failed", "stalled", "heads_up", "unread")


def need_item(kind, text, target, **more):
    """One needs_you item, its "how" looked up in HOW (a KeyError for a kind with none: every alert says how it waits)."""
    item = {"kind": kind, "how": HOW[kind], "text": text, "target": target}
    item.update(more)
    return item


def stalled_items(lanes, cards, lock, limits=None):
    """The needs_you items that may be stuck: the heavy lock held too long or with no job it can name, and each agent still marked
    working that has gone silent (silent_reason). The 12 h box's "maybe stalled" count is the length of this list."""
    limits = limits or DEFAULTS
    out = []
    if lock["stuck"]:
        usual = "; that kind of job usually takes about %s" % words_span(lock["usual_s"]) if lock.get("usual_s") else ""
        out.append(need_item("lock", "The heavy lock (one big job at a time) has been held by %s for %s%s; it may be stuck."
                             % (lock["what"], words_span(lock["held_s"]), usual), {"box": "now"}))
    elif lock.get("idle"):
        out.append(need_item("lock", "The heavy lock is held (pid %s) but no job it can name is running; it may be left over."
                             % (lock.get("pid") or "?"), {"box": "now"}))
    lane_of = lanes_by_agent(lanes)
    for card in cards:
        lane, line = lane_of.get(card.get("id"), (None, None))
        reason = silent_reason(card, limits, plain_who(card, line))
        if reason is None:
            continue
        pending = card.get("pending_tool") if isinstance(card.get("pending_tool"), dict) else {}
        out.append(need_item("silent", reason, {"lane": lane["key"], "slug": line["slug"]} if line is not None else {"box": "now"},
                             lane=lane["name"] if lane else None, slug=line["slug"] if line else None,
                             detail=(pending.get("arg") or card.get("last_tool_arg") or "")[:200] or None))
    return out


def plain_who(card, line):
    """who(card) with the PR's plain title (its merge title, else its slug read as words) where who() names the slug: no slug up front."""
    slug = card.get("slug")
    if not slug or slug == card.get("label"):
        return who(card)
    title = (line or {}).get("title") or slug
    return "The %s agent of %s" % (stage_of(card), title.replace("-", " ") if title == slug else title)


def silent_reason(card, limits, name=None):
    """The plain sentence for a working agent that has gone silent, or None when it has not. Silent: no word for silent_agent_min while in
    no known wait (card["wait"]: a command that waits on a lock or runs a check, a monitor, a helper, the heavy queue). A call still
    running past its own timeout plus SILENT_GRACE_S is silent even in a wait: the wait should have ended."""
    name = name or who(card)
    idle = card.get("idle_s")
    if card.get("state") != "started" or card.get("session_ended") or not isinstance(idle, (int, float)):
        return None
    pending = card.get("pending_tool") if isinstance(card.get("pending_tool"), dict) else None
    if pending_overdue(card):
        return "%s has waited %s on %s that should have ended after %s; it may be stalled." % (
            name, words_span(pending["age_s"]), "a command" if pending.get("tool") == "Bash" else "a " + str(pending.get("tool")).lower() + " call",
            words_span(pending["timeout_s"]))
    if card.get("wait") or idle < limits["silent_agent_min"] * 60:
        return None
    doing = VERBS.get(pending["tool"], "using " + str(pending["tool"])) if pending and pending.get("tool") else "still marked working"
    return "%s has been quiet for %s while %s; it may be stalled." % (name, words_span(idle), doing)


def ended_items(lanes, cards, limits=None):
    """An agent (a subagent or a workflow's) whose session has ended and that never handed anything back: heads-up, nothing broke that
    Mission Control can see. One whose step was redone and finished since (`redone_by`, set on each card by glance() from redone_map) asks nothing."""
    limits = limits or DEFAULTS
    lane_of = lanes_by_agent(lanes)
    out = []
    for card in cards:
        if not has_ended(card, limits):
            continue
        if card.get("redone_by"):
            continue  # its step was redone and finished (glance() set redone_by on the card)
        lane, line = lane_of.get(card.get("id"), (None, None))
        out.append(need_item("ended", "%s ended without a result: the conversation that started it is over." % plain_who(card, line),
                             {"lane": lane["key"], "slug": line["slug"]} if line is not None else {"box": "now"},
                             lane=lane["name"] if lane else None, slug=line["slug"] if line else None))
    return out


def lanes_by_agent(lanes):
    """{agent id: (its lane, its PR line)}."""
    lane_of = {}
    for lane in lanes:
        for line in lane["prs"]:
            for agent in line["agents"]:
                lane_of[agent] = (lane, line)
    return lane_of


def needs_you(lanes, cards, timeline, ci, lock, now, worktrees=(), limits=None, sources=None, live=None, plans=()):
    """What waits on the owner, newest first in each kind: [{kind, how, text, lane, slug, target}] (`how`: HOW). Empty when nothing does. `target` is where
    a tap on the page jumps: {"lane": a lane's key, "slug": its PR line} for an agent's item, else {"box": "health"} for the CI,
    {"box": "now"} for the lock, {"box": "branches"} for worktrees holding work, {"box": "sources"} for a source that failed to read and
    {"box": "timeline"} for unshipped work whose lane is not in the snapshot. A data source that failed to read (`sources`, the snapshot's) is a "source" item, so a blank part of the page is
    never taken for "nothing to report"; an old source alone is not one."""
    limits = limits or DEFAULTS
    since = now - limits["look_hours"] * 3600
    out = []
    if ci["passed"] is False:
        out.append(need_item("ci", "The last full CI failed" + (": " + ", ".join(ci["failing"]) if ci["failing"] else "."), {"box": "health"}))
    if ci["due"] == "overdue":
        out.append(need_item("ci_due", "The full CI is overdue: nobody has run it yet.", {"box": "health"}))
    out.extend(stalled_items(lanes, cards, lock, limits))
    out.extend(ended_items(lanes, cards, limits))
    lane_of = lanes_by_agent(lanes)
    for card in cards:
        if card.get("state") not in ("failed", "unreadable"):
            continue
        if card.get("redone_by"):
            continue  # its step was redone and finished: the card stays in the agent list, the 12 h count and the report, but asks nothing
        ended = card.get("_ended_ts")
        lane, line = lane_of.get(card.get("id"), (None, None))
        if ended is not None and ended < since or line is None or line["landed"]:
            continue
        why = card.get("error") or "no reason given"
        if card.get("state") == "unreadable":
            out.append(need_item("unreadable", "%s left a record Mission Control could not read: %s" % (who(card), why[:160]),
                                 {"lane": lane["key"], "slug": line["slug"]}, lane=lane["name"], slug=line["slug"]))
            continue
        out.append(need_item("failed", "%s failed: %s" % (who(card), why[:160]), {"lane": lane["key"], "slug": line["slug"]},
                             lane=lane["name"], slug=line["slug"]))
    by_label = {}
    for card in cards:
        by_label.setdefault(card.get("label"), card)
    for agent in unshipped_events(timeline, since):
        card = by_label.get(agent.get("label")) or {}
        lane, line = lane_of.get(card.get("id"), (None, None))
        if lane is not None and lane["running"]:
            continue  # its lane may still land it: a builder hands back and a checker lands
        if line is not None and line["landed"]:
            continue
        out.append(need_item("unshipped", "%s handed back commit %s without merging it, and it has not landed since."
                             % (who(card or agent), short(agent.get("commit")) or "?"),
                             {"lane": lane["key"], "slug": line["slug"]} if lane is not None and line is not None else {"box": "timeline"},
                             lane=lane["name"] if lane else None, slug=agent.get("slug")))
    trees = unshipped_worktrees(worktrees, cards, now, limits)
    if trees:
        detail = worktree_detail(trees)
        out.append(need_item("worktree", worktree_words(trees), {"box": "branches"}, **({"detail": detail} if detail else {})))
    folded = {tree["name"] for tree in trees}
    for group in overlap_groups(live, limits):
        sentence, detail = overlap_words(group), overlap_detail(group)
        home = next((item for item in out if item["kind"] == "worktree"), None)
        if home is not None and folded & {tree["tree"] for tree in group["trees"]}:
            # a tree the worktree item already names: the same sentence, one item (its files behind the tap, one group after the other)
            home["text"] += " " + sentence
            home["detail"] = (home["detail"] + "; " if home.get("detail") else "") + detail
        else:
            out.append(need_item("overlap", sentence, {"box": "branches"}, detail=detail))
    out.extend(plan_overlap_items(plans, live, lanes, limits))
    for name, source in sorted((sources or {}).items()):
        if isinstance(source, dict) and source.get("ok") is False:
            # One plain sentence: the raw error (a path, an errno, a script's stderr) stays behind the sources box's details tap.
            out.append(need_item("source", "Mission Control could not read %s; the reason is under Where the data comes from."
                                 % (source.get("label") or "one of its sources"), {"box": "sources"}))
    return out


def step_of(card):
    """The step an agent was doing, to tell a redo from a different job: (kind, slug) of its label, the tier tag ignored, so
    `read[sonnet-high]:x` and `read[opus-medium]:x` are one step, in any run or session. None when the card names no kind or slug, or
    when its label has no colon: a plain label ("critic", "report") is a generic name that unrelated workflows reuse, not a step."""
    kind, slug, label = card.get("kind"), card.get("slug"), card.get("label")
    if not isinstance(label, str) or ":" not in label:
        return None
    return (kind, slug) if kind and slug else None


def redone_map(cards, limits=None):
    """{failed or ended agent id: id of the card that finished its step later}. A failed (never an unreadable) card, or a started one whose
    session ended without a result (has_ended: session_ended and quiet for quiet_s; its last activity is its end), is redone when another card of the same step (step_of)
    finished after it ended; the newest finished card is named. A finish that ended before it clears nothing."""
    finished = {}
    for card in cards:
        step, ended = step_of(card), card.get("_ended_ts")
        if card.get("state") == "finished" and step and ended is not None and (step not in finished or ended >= finished[step][0]):
            finished[step] = (ended, card.get("id"))
    out = {}
    for card in cards:
        step, ended = step_of(card), card.get("_ended_ts")
        gone = card.get("state") == "failed" or has_ended(card, limits)
        if gone and step and ended is not None and step in finished and finished[step][0] > ended:
            out[card.get("id")] = finished[step][1]
    return out


def who(card):
    """An agent in words: "The build agent of vkit-merchant" for a tagged label, else its own label ("Review L32 diff")."""
    slug, label = card.get("slug"), card.get("label") or card.get("id") or "An agent"
    if slug and slug != label:
        return "The %s agent of %s" % (stage_of(card), slug)
    return str(label)


def right_now(lanes, lock):
    """One sentence per lane with an agent working, and the lock's sentence."""
    sentences = []
    for lane in lanes:
        if not lane["running"]:
            continue
        working = [line for line in lane["prs"] if line["running"]]
        parts = ["%s %s, %s" % (" and ".join(GERUNDS.get(stage["stage"], stage["stage"]) for stage in line["stages"]
                                            if stage["state"] == "running"), line["title"], line["now"]) for line in working]
        sentences.append({"lane": lane["name"], "text": "; ".join(parts) or "an agent is working"})
    if lock["busy"]:
        text = "The heavy lock (one big job at a time) is busy: %s%s, for %s." % (
            lock["what"], " in " + lock["folder"].rstrip("/").split("/")[-1] if lock["folder"] else "",
            words_span(lock["held_s"]) if lock["held_s"] is not None else "a time it cannot tell")
    elif lock["known"]:
        text = "The heavy lock (one big job at a time) is free."
    else:
        text = "The heavy lock's state is unknown."
    if lock["waiting"]:
        text += " %d job%s waiting for it." % (lock["waiting"], " is" if lock["waiting"] == 1 else "s are")
    return {"lanes": sentences, "lock": text, "lock_busy": lock["busy"]}


def problems(lanes):
    """Every problem the agents listed, with its lane (its name and its key: two lanes can share a name) and PR, worth-a-look ones first."""
    out = []
    for lane in lanes:
        for line in lane["prs"]:
            for item in line["problems"]:
                out.append({"lane": lane["name"], "key": lane["key"], "slug": line["slug"], "title": line["title"], "text": item["text"], "routine": item["routine"]})
    out.sort(key=lambda item: item["routine"])
    return {"worth": sum(1 for item in out if not item["routine"]), "routine": sum(1 for item in out if item["routine"]), "items": out}


def plan_name(plan):
    """A PR plan's name in words, from its folder ("control-panel-plan-1203" is "Control panel plan"), else its own name."""
    folder = str(plan.get("file") or "").replace("\\", "/").rstrip("/").split("/")
    name = folder[-2] if len(folder) >= 2 else str(plan.get("name") or "plan")
    name = re.sub(r"-\d{4}[a-z]?$", "", name).replace("-", " ").strip() or str(plan.get("name"))
    return name[:1].upper() + name[1:]


def plan_titles(pipe):
    """The plans' PR titles by slug, as live_work wants them."""
    return {slug: title for plan in (pipe or {}).get("plans") or [] for slug, title in (plan.get("titles") or {}).items()}


def plan_key(plan):
    """A plan's key: the stem of its folder (collect.plan_key), else of its file's folder, else its own name."""
    if plan.get("key"):
        return str(plan["key"])
    folder = str(plan.get("file") or "").replace("\\", "/").rstrip("/").split("/")
    return folder[-2] if len(folder) >= 2 and folder[-2] else str(plan.get("name") or "plan")


def plan_health(plan, live):
    """One plan for Health: {key, name, landed, total, counts, working_now, warnings}. `counts` is how many of its PRs reached each stage
    ({planned, in_lane, landed, ci, looked}: a PR in a lane now or landed counts for in_lane; ci is a green full test run covering it;
    looked is a client look seen, or a landed PR with no player text) plus `to_look`, the landed PRs with player text that no client
    look covers, so looked and to_look add up to the landed PRs whose look is known. Counts and lists, never
    a percent. `working_now` is the titles of the PRs a live work folder holds now. `live` is live_work's trees."""
    working = {tree["slug"] for tree in live or [] if tree.get("live") and tree.get("slug")}
    prs = plan.get("prs") or []
    counts = {stage: 0 for stage in ("planned", "in_lane", "landed", "ci", "looked", "to_look")}
    now_in = []
    for pr in prs:
        stages = pr.get("stages") or {}
        here = pr.get("slug") in working and not stages.get("landed")
        counts["planned"] += 1
        counts["in_lane"] += 1 if here or stages.get("in_lane") else 0
        counts["landed"] += 1 if stages.get("landed") else 0
        counts["ci"] += 1 if stages.get("ci") else 0
        counts["looked"] += 1 if stages.get("looked") else 0
        needs = pr.get("needs_look", pr.get("player_text", True))  # an older snapshot with neither: every landed PR, as before
        counts["to_look"] += 1 if stages.get("landed") and needs and pr.get("look") in ("not seen", "missing") else 0
        if here:
            now_in.append(sections.title_plain(pr.get("title") or pr["slug"])[0] or pr["slug"])
    if not prs:  # a plan with no PR records (an older snapshot): only the landed count is known
        counts.update(planned=plan.get("total") or 0, landed=plan.get("landed") or 0)
    return {"key": plan_key(plan), "name": plan_name(plan), "landed": plan.get("landed"), "total": plan.get("total"), "counts": counts,
            "working_now": now_in, "warnings": list(plan.get("warnings") or [])}


def section_view(data):
    """The sections as the slim snapshot carries them (collect.collect_sections' answer cut down; the panel reads the whole one): {sections:
    [{id, label, group, landed_7d, landed_30d, last_landed_at, live: [{tree, branch, slug, agent_ids}], open_issues, ideas_exact, cuts_across}] in the map's order, sections_unplaced:
    the live work no section claims, sections_next: HANDOFF.md's Next list and
    sections_any_area: the problems of the two areas that cut across every section (each {total, rows}, at most 10 rows), sections_rev,
    sections_aliases: the words a link may name a section by, {id: [word]} (sections.SectionMap.link_words; the page's router reads it),
    sections_worlds: the showcase world each section is shown in, {id: world}, a section in none left out (the page's 'By showcase world'
    view; kept beside the list, not in each entry, so the list stays under its 4 KB).
    `open_issues` and `ideas_exact` count only the rows placed exactly (collect.collect_section_notes); each is None when its source could
    not be read, and `open_issues` also for a section the map gives no known-issue area (None is "no source", never 0). A map that could not
    be read gives empty lists and a None rev. It holds no idle time or alert, so its rev changes only when the answer does."""
    if not isinstance(data, dict) or not data.get("ok"):
        return {"sections": [], "sections_unplaced": [], "sections_rev": None, "sections_next": None, "sections_any_area": None,
                "sections_aliases": {}, "sections_worlds": {}}
    out = []
    for sid in data.get("order") or []:
        entry = data["by_id"][sid]
        out.append({"id": sid, "label": entry["label"], "group": entry["group"], "landed_7d": entry["landed_7d"],
                    "landed_30d": entry["landed_30d"], "last_landed_at": entry["last_landed_at"],
                    "live": [{"tree": item["tree"], "branch": item["branch"], "slug": item["slug"], "agent_ids": item["agents"]}
                             for item in entry["live"]],
                    "open_issues": exact_count(entry, "broken"), "ideas_exact": exact_count(entry, "ideas"), "cuts_across": entry["cuts_across"]})
    notes = data.get("notes") or {}
    labels = {sid: data["by_id"][sid]["label"] for sid in data.get("order") or []}
    any_area = notes.get("any_area") if notes.get("ok") else None
    return {"sections": out, "sections_unplaced": [{"tree": item["tree"], "slug": item["slug"], "label": item["label"], "why": item["why"]}
                                                   for item in data.get("unplaced") or []],
            "sections_next": notes.get("next") if notes.get("ok") else None,
            "sections_any_area": {"total": any_area["total"], "rows": [{"title": row["title"], "section": labels.get(row.get("section"))}
                                                                       for row in any_area["rows"]]} if any_area else None,
            "sections_rev": data.get("rev"), "sections_aliases": data.get("link_words") or {},
            "sections_worlds": {sid: data["by_id"][sid]["world"] for sid in data.get("order") or []
                                if data["by_id"][sid].get("world") not in (None, "none")}}


def exact_count(entry, kind):
    """The rows of one kind of a section's notes placed exactly, or None when its source was not read (or, for problems, the map gives the
    section no known-issue area)."""
    group = (entry.get("notes") or {}).get(kind)
    return group["exact"] if group and group.get("tracked") else None


def glance(snap, parse_time, history=None, limits=None, limits_errors=()):
    """The at-a-glance part of a snapshot. `parse_time` turns the snapshot's ISO times into seconds (collect.parse_time); `history` is
    main's first-parent merges, newest first (more than the pipeline's 15), for titles and the landed count. `limits` is
    thresholds.json's dict (None: the defaults); `limits_errors` are the reader's own lines (the file could not be read), put first."""
    limits, errors = read_limits(limits)
    now = parse_time(snap.get("generated")) or 0
    cards, originals = [], snap.get("agents") or []
    for card in originals:
        copy = dict(card)
        copy["_ended_ts"] = parse_time(card.get("last_activity"))
        cards.append(copy)
    # A failed or ended agent whose step was redone and finished gains `redone_by` (that card's id), on the snapshot's own card as well as
    # the copy: the page reads it there to say "failed (or ended), then redone and finished" and to draw its tick and lane grey (history
    # keeps the card; only the ask and the red go).
    redone = redone_map(cards, limits)
    for original, copy in zip(originals, cards):
        if copy.get("id") in redone:
            original["redone_by"] = copy["redone_by"] = redone[copy["id"]]
    # One that ended without a result and was not redone gains `ended_no_result` the same way (has_ended, the gate the tick and the Needs
    # strip use): the page's Details say "ended without a result" and "ended HH:MM" for it, never "started ... quiet".
    for original, copy in zip(originals, cards):
        if has_ended(copy, limits) and not copy.get("redone_by"):
            original["ended_no_result"] = copy["ended_no_result"] = True
    history = history if history is not None else (snap.get("pipeline") or {}).get("merges") or []
    titles = merge_titles(history)
    lanes = build_lanes(cards, titles, limits)
    lock = lock_state(snap.get("queue"), limits)
    pipe = snap.get("pipeline") or {}
    ci = ci_health(pipe.get("last_ci"), pipe.get("ci_due"), pipe.get("green"))
    since = now - limits["look_hours"] * 3600
    live = live_work(pipe.get("worktrees"), cards, lanes, plan_titles(pipe), now, limits)
    return {
        "right_now": right_now(lanes, lock),
        "needs_you": needs_you(lanes, cards, snap.get("timeline"), ci, lock, now, pipe.get("worktrees"), limits, snap.get("sources"),
                               live, pipe.get("plans")),
        "health": {"ci": ci, "plans": [plan_health(plan, live) for plan in pipe.get("plans") or []]},
        "last_12h": {"hours": limits["look_hours"],
                     "landed": sum(1 for merge in history if (parse_time(merge.get("time")) or 0) >= since),
                     "failed": sum(1 for card in cards if card.get("state") in ("failed", "unreadable")
                                   and (card["_ended_ts"] or 0) >= since),
                     "stalled": len(stalled_items(lanes, cards, lock, limits))},
        "lanes": lanes,
        "problems": problems(lanes),
        "limits": limits,
        "limits_errors": list(limits_errors) + errors,
    }
