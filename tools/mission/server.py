#!/usr/bin/env python3
"""Mission Control's web server (the owner's go, 2026-12-03): the dashboard page and the collector's snapshot, read only but for one inbox.

    python3 tools/mission/server.py [--port 8765] [--lan [--token-file FILE | --new-token]] [--hours N]

It serves tools/mission/index.html at / and tools/mission/collect.py's snapshot at /api/snapshot (cached for 3 s, so any number of
tabs cost one collect; /api/snapshot?slim=1 is the smaller one the page asks for, see page_view), an agent's last tool calls at /api/agent?id=ID (read on open, not in the snapshot), a plan's PRs with their evidence at
/api/plan?id=STEM (read on open; STEM is the plan's folder, glance.plan_key), a section's panel in plain sentences at /api/section?id=ID (words.py; read
on open, kept for each sections_rev) and one period of its Earlier fold at /api/section?id=ID&week=YYYY-MM-DD or &month=YYYY-MM, and the overnight report at /api/overnight?since=HH:MM (or 12h, or handoff; see collect.resolve_since). It
costs no model tokens. Its one write is the event inbox: POST /api/event with a JSON body {machine, kind, text, hash?} (at most 4 KB,
Content-Type application/json, the --lan token) appends a line to a capped file in the git common dir (inbox.py), which the timeline
shows. Every other method and path is answered 405. The page and the JSON answers of 1 KB or more are gzipped for a request whose
Accept-Encoding allows it (Vary: Accept-Encoding always). Python standard library only.

  default  binds 127.0.0.1 and answers only a Host of localhost, 127.0.0.1 or [::1] (a web page on another site cannot read it
           through a rebound name).
  --lan    binds 0.0.0.0, for a phone on the home network, and needs the access key: the link printed at the start (and drawn as a
           QR code when qrencode is installed) ends in ?t=KEY, and a request without the key is refused with 403, because the
           snapshot names branches and tasks (a browser gets a small page that says to open the printed link; a script, plain text).
           The key is never logged, never answered and never in the start lines, which say how old the default key file is and that
           --new-token replaces a leaked key. It is the same across restarts (mission-phone-key, the owner,
           2026-12-04): --token-file names a file the owner made (read, never written), else VR_MISSION_TOKEN, else the default key
           file ~/.config/void-reclaimer/mission-token, made once at 0600 and refused if others may read it (access.py);
           --new-token writes a new key there when the link leaked. It must be 16 or more of A-Z a-z 0-9 _ -.
           When tailscale is installed and up, a second line gives the same link at this machine's tailnet address (mission-tailscale);
           access.classify() names a peer address local, tailnet, lan or other, for the buttons to come (local and tailnet only).
           The phone keeps the key after its first visit: the page asked for with a right ?t= sets an HttpOnly, SameSite=Strict
           cookie (mission_key_PORT, 400 days), and the page then takes ?t= out of its address (history.replaceState), so the key
           leaves the address bar, the history entry and a screenshot. GET and HEAD take the key from ?t= or that cookie; the one
           POST takes it from ?t= only, so no page of another site can ride on the cookie.
"""
import argparse
import gzip
import hmac
import http.server
import json
import os
import re
import socket
import sys
import threading
import time
import urllib.parse

sys.dont_write_bytecode = True  # read only: not even a .pyc

HERE = os.path.dirname(os.path.abspath(__file__))
if HERE not in sys.path:
    sys.path.insert(0, HERE)
import access  # noqa: E402
import collect  # noqa: E402
import inbox  # noqa: E402
import summaries  # noqa: E402  (the written summaries' store: read only here)
import words  # noqa: E402

INDEX = os.path.join(HERE, "index.html")
CACHE_SECONDS = 3.0
LOCAL_HOSTS = ("localhost", "127.0.0.1", "::1")
ALLOWED = "GET, HEAD"
SHOWN_EVENTS = 150     # of the timeline, /api/snapshot sends the page this many newest events that are not heavy jobs...
SHOWN_HEAVY = 60       # ...and this many newest heavy-job ends (a busy day has hundreds)
SHOWN_VERIFY = 40      # ...and this many newest verify results (over a hundred a day)
DRAIN_MAX = 65536      # of a refused body, this much is read and dropped so the client sees the answer, not a reset
POLICY = ("default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; "
          "base-uri 'none'; form-action 'none'; frame-ancestors 'none'")


GZIP_MIN = 1024        # a body under this many bytes is sent as it is (an error line, the 204): gzip would not make it smaller
GZIP_LEVEL = 6
GZIP_TYPES = ("text/html", "application/json")  # what is worth compressing: the page and the JSON answers


def accepts_gzip(header):
    """True when an Accept-Encoding header allows gzip: `gzip` or `x-gzip` (or `*` when gzip is not named) with a quality above 0
    (`gzip;q=0` forbids it). A malformed quality counts as 0, so a broken header gets the plain body."""
    allowed = {}
    for part in (header or "").lower().split(","):
        coding, _, params = part.partition(";")
        quality = 1.0
        for param in params.split(";"):
            key, _, value = param.partition("=")
            if key.strip() == "q":
                try:
                    quality = float(value.strip())
                except ValueError:
                    quality = 0.0
        allowed[coding.strip()] = quality
    named = [allowed[name] for name in ("gzip", "x-gzip") if name in allowed]
    return max(named) > 0 if named else allowed.get("*", 0) > 0


def slim(snap):
    """The snapshot as the page gets it: the timeline cut to the newest events (the cache keeps the whole list for the overnight report)."""
    events = snap.get("timeline") if isinstance(snap, dict) else None
    if not isinstance(events, list):
        return snap
    heavy = [event for event in events if event.get("kind") == "heavy"][:SHOWN_HEAVY]
    verify = [event for event in events if event.get("kind") == "verify"][:SHOWN_VERIFY]
    other = [event for event in events if event.get("kind") not in ("heavy", "verify")][:SHOWN_EVENTS]
    return dict(snap, timeline=sorted(heavy + verify + other, key=lambda event: -event["ts"]))


PAGE_LANES = 6        # the page shows this many lanes before "older lanes" (LANES_SHOWN in index.html)...
PAGE_HOURS = 12.0     # ...and the slim snapshot keeps an older finished lane only when it ended in the last 12 hours: the default of
                      # page_hours in tools/mission/thresholds.json, which the glance carries as limits.page_hours
PAGE_LIMITS = ("silent_agent_min", "stuck_lock_min", "late_refresh_s", "stale_fetch_hours")  # the alert limits index.html draws; the slim snapshot keeps only these
ARG_MOST = 160        # of an agent's last tool argument, the slim snapshot keeps this many characters
TEXT_MOST = 400       # ...and of an error, a summary or a timeline line
CARD_FIELDS = ("id", "label", "state", "model", "effort", "tier_tag", "worktree", "branch", "reader", "read_tree", "context_tokens",
               "output_tokens", "output_partial", "idle_s", "last_activity", "last_tool", "last_tool_arg", "error", "run", "redone_by",
               "ended_no_result")  # what Details shows
EVENT_FIELDS = ("ts", "kind", "tone", "text", "machine", "hash")  # what the timeline shows


def cut(value, most):
    """`value` as text of at most `most` characters (an ellipsis marks a cut), or None."""
    if value is None:
        return None
    value = str(value)
    return value if len(value) <= most else value[:most - 1] + "\u2026"


def page_card(card):
    """An agent as the page's Details draws it: its fields, the tool argument and error cut short, the result's summary alone."""
    out = {key: card.get(key) for key in CARD_FIELDS if key in card}
    cost = card.get("cost") if isinstance(card.get("cost"), dict) else {}
    out["cost_usd"] = cost.get("usd")  # what the agent probably cost (cost.py), for Details
    out["cost_unpriced"] = list(cost.get("unpriced") or [])  # its models with no price ([] when every one has one): the page never shows $0.00 for them
    out["last_tool_arg"] = cut(card.get("last_tool_arg"), ARG_MOST)
    out["error"] = cut(card.get("error"), TEXT_MOST)
    result = card.get("result") if isinstance(card.get("result"), dict) else {}
    out["result"] = {"summary": cut(result["summary"], TEXT_MOST)} if result.get("summary") else None
    return out


def page_line(line):
    """A PR line without what the page does not draw (its stages' agent ids, its notes' agent and time)."""
    return dict(line, stages=[{"stage": stage.get("stage"), "state": stage.get("state")} for stage in line.get("stages") or []],
                problems=[{"text": item.get("text"), "routine": item.get("routine")} for item in line.get("problems") or []])


def page_hours(glance):
    """How far back the slim snapshot keeps an older finished lane: the glance's limits.page_hours, else PAGE_HOURS."""
    limits = glance.get("limits")
    hours = limits.get("page_hours") if isinstance(limits, dict) else None
    return hours if isinstance(hours, (int, float)) and not isinstance(hours, bool) and hours > 0 else PAGE_HOURS


def page_view(snap):
    """The smaller snapshot the page asks for (/api/snapshot?slim=1; the owner, 2026-12-04, "a smaller snapshot for the phone"): the
    timeline cut as slim() does, each event with only what the timeline draws; the lanes the page shows (the newest PAGE_LANES, a
    running one, one a Needs you item jumps to, and any that ended in the last page_hours of the limits; `lanes_left_out` counts the rest) and only their agents and problems (`problems.left_out` counts the problems of the lanes left out; the page fetches them from the whole snapshot on a tap); every
    agent as Details draws it (page_card); the pipeline and the live work without what the page does not draw (page_pipeline). The
    whole snapshot stays at /api/snapshot."""
    snap = slim(snap)
    if not isinstance(snap, dict):
        return snap
    agents = [card for card in snap.get("agents") or [] if isinstance(card, dict)]
    out = dict(snap, slim=True)
    glance = snap.get("glance")
    if isinstance(glance, dict) and isinstance(glance.get("lanes"), list):
        since = (collect.parse_time(snap.get("generated")) or 0) - page_hours(glance) * 3600
        needed = {(item.get("target") or {}).get("lane") for item in glance.get("needs_you") or [] if isinstance(item, dict)}
        kept = [lane for index, lane in enumerate(glance["lanes"])
                if index < PAGE_LANES or lane.get("running") or lane.get("key") in needed
                or (collect.parse_time(lane.get("ended")) or 0) >= since]
        wanted = {agent for lane in kept for line in lane.get("prs") or [] for agent in line.get("agents") or []}
        agents = [card for card in agents if card.get("id") in wanted]
        shown = {(lane.get("key"), line.get("slug")) for lane in kept for line in lane.get("prs") or []}
        problems = glance.get("problems") if isinstance(glance.get("problems"), dict) else {}
        items = [{key: item.get(key) for key in ("lane", "key", "title", "text", "routine")} for item in problems.get("items") or []
                 if (item.get("key"), item.get("slug")) in shown]
        out["glance"] = dict(glance, lanes=[dict(lane, prs=[page_line(line) for line in lane.get("prs") or []]) for lane in kept],
                             lanes_left_out=len(glance["lanes"]) - len(kept),
                             limits={key: value for key, value in (glance.get("limits") or {}).items() if key in PAGE_LIMITS}
                             if isinstance(glance.get("limits"), dict) else None,
                             problems={"worth": sum(1 for item in items if not item["routine"]),
                                       "routine": sum(1 for item in items if item["routine"]), "items": items,
                                       "left_out": {"worth": (problems.get("worth") or 0) - sum(1 for item in items if not item["routine"]),
                                                    "routine": (problems.get("routine") or 0) - sum(1 for item in items if item["routine"])}})
    out["agents"] = [page_card(card) for card in agents]
    out.pop("sections", None)  # the whole sections answer is for the section panel (the cache keeps it); the glance carries the slim one
    if isinstance(snap.get("pipeline"), dict):
        out["pipeline"] = page_pipeline(snap["pipeline"])
    if isinstance(snap.get("live_work"), list):
        out["live_work"] = [without(tree, TREE_FILES) for tree in snap["live_work"]]
    if isinstance(snap.get("timeline"), list):
        out["timeline"] = [dict({key: event.get(key) for key in EVENT_FIELDS}, text=cut(event.get("text"), TEXT_MOST))
                           for event in snap["timeline"] if isinstance(event, dict)]
    return out


TREE_FILES = ("files", "files_more", "stacked_on")  # a tree's file lists: the alerts are built from them, the page draws none yet
PLAN_FIELDS = ("name", "key", "landed", "total")  # of a plan, what the slim snapshot keeps (Health carries its counts)


def without(item, keys):
    return {key: value for key, value in item.items() if key not in keys} if isinstance(item, dict) else item


def page_pipeline(pipe):
    """The pipeline as the page draws it: each plan as its name and counts only (its PRs, their stages and titles are in the whole
    snapshot and, counted, in the glance's Health), each worktree without its file lists, and the last green run's waiting merges as
    a count (their hashes stay in the whole snapshot)."""
    out = dict(pipe)
    if isinstance(pipe.get("plans"), list):
        out["plans"] = [{key: plan.get(key) for key in PLAN_FIELDS if key in plan} if isinstance(plan, dict) else plan
                        for plan in pipe["plans"]]
    if isinstance(pipe.get("worktrees"), list):
        out["worktrees"] = [without(tree, TREE_FILES) for tree in pipe["worktrees"]]
    green = pipe.get("green")
    if isinstance(green, dict) and isinstance(green.get("waiting"), dict):
        out["green"] = dict(green, waiting=without(green["waiting"], ("merges",)))
    return out


TICKS = (("planned", "planned"), ("in_lane", "being built"), ("landed", "landed"), ("ci", "tested"), ("looked", "looked"))


def plan_pr(pr, working):
    """One plan PR as the plan's list draws it: its title in words (sections.title_plain; the slug only when it has none), five ticks
    in words (planned, being built, landed, tested, looked; 'no screen change' for a landed PR that owes no client look), and the
    slug, merge and time for the details tap."""
    stages = pr.get("stages") if isinstance(pr.get("stages"), dict) else {}
    landed = bool(stages.get("landed"))
    now = pr.get("slug") in working and not landed
    short, full = collect.glance.sections.title_plain(pr.get("title") or "")
    ticks = []
    for stage, word in TICKS:
        done = bool(stages.get(stage)) or (stage == "in_lane" and now)
        if stage == "looked" and landed and pr.get("needs_look") is False:
            word = "no screen change"
        ticks.append({"stage": stage, "word": word, "done": done})
    return {"slug": pr.get("slug"), "title": short or pr.get("slug"), "title_full": full or pr.get("slug"), "order": pr.get("order"),
            "landed": landed, "building_now": now, "sha": pr.get("sha"), "landed_at": pr.get("landed_at"), "ticks": ticks}


def plan_detail(snap, key):
    """/api/plan?id=STEM: {key, name, prs} for the plan whose key (glance.plan_key, its folder's stem) is `key`, its PRs in the plan's
    order (plan_pr), or None for an unknown key. A PR a live work folder holds counts as being built, as in Health."""
    if not isinstance(key, str) or not key or not isinstance(snap, dict):
        return None
    pipe = snap.get("pipeline") if isinstance(snap.get("pipeline"), dict) else {}
    working = {tree.get("slug") for tree in snap.get("live_work") or [] if isinstance(tree, dict) and tree.get("live") and tree.get("slug")}
    for plan in pipe.get("plans") or []:
        if isinstance(plan, dict) and collect.glance.plan_key(plan) == key:
            prs = sorted((pr for pr in plan.get("prs") or [] if isinstance(pr, dict)),
                         key=lambda pr: pr.get("order") if isinstance(pr.get("order"), int) else 1 << 30)
            return {"key": key, "name": collect.glance.plan_name(plan), "prs": [plan_pr(pr, working) for pr in prs]}
    return None


SECTION_MEMO = 64     # section panels kept (by id and sections_rev)


def section_key(snap, sid):
    """What a section panel is kept by: the id and the sections' rev (collect.collect_sections: the origin sha, the map, the last green
    run, a newer failed one, the day, the plans and the live work), the same rev the page fetches again on; None when the snapshot has
    no sections."""
    data = snap.get("sections") if isinstance(snap, dict) else None
    if not isinstance(data, dict) or not data.get("ok"):
        return None
    return (sid, data.get("rev"))


# ---- the written summary of a section (mission-summary-page): read from summaries.py's store, never written, no model call ---------------
SUMMARY_NONE = "No summary written yet; one is written at the end of a work stretch."
COUNT_WORDS = {"landed_7d": "Changes in 7 days", "landed_30d": "Changes in 30 days", "waiting_ci": "Changes waiting for a full test run",
               "verified_tests": "Game tests that passed in the last full test run", "open_issues": "Known problems open",
               "planned": "Planned items", "ideas": "Ideas", "found_week": "Problems found in 7 days", "fixed_week": "Problems fixed in 7 days"}
KIND_WORDS = {"m": "Change", "ki": "Known problem", "plan": "Planned work", "ci": "Full test run", "doc": "Design notes"}
REASONS = {"fixed": "A problem it mentions has since been fixed.", "plan_landed": "Work it says is planned has since landed.",
           "idea_built": "An idea it mentions has since been built.", "ci_green": "A change it mentions has since passed a full test run.",
           "ci_moved": "A change it mentions has a newer test result."}
_STORED = {}           # a summary file's path -> ((mtime_ns, size), its JSON or None): read again only when the file changes
_FOLDERS = {}          # repo -> the store folder (summaries.store_dir asks git once)
_SINCE = {}            # (repo, data_sha, tip) -> the 9-character shas of main's merges after data_sha, or None when git cannot say


def summary_folder(repo):
    if repo not in _FOLDERS:
        _FOLDERS[repo] = summaries.store_dir(repo) if repo else None
    return _FOLDERS[repo]


def stored_summary(folder, sid):
    """(stamp, the stored paragraph of `sid` or None): the file is read once for each (mtime, size)."""
    path = os.path.join(folder, "%s.json" % sid) if folder and re.fullmatch(r"[\w-]+", sid) else None
    try:
        stat = os.stat(path) if path else None
    except OSError:
        stat = None
    if stat is None:
        return None, None
    stamp = (stat.st_mtime_ns, stat.st_size)
    kept = _STORED.get(path)
    if kept is None or kept[0] != stamp:
        data = summaries.read_stored(folder, sid)
        if len(_STORED) > 64:
            _STORED.clear()
        kept = _STORED[path] = (stamp, data if isinstance(data, dict) and isinstance(data.get("sentences"), list) else None)
    return stamp, kept[1]


def merges_after(repo, data_sha, tip):
    """The merges on main after `data_sha` up to `tip` (git rev-list --first-parent), as 9-character shas, or None when git cannot say."""
    if not repo or not data_sha or not tip:
        return None
    key = (repo, data_sha, tip)
    if key not in _SINCE:
        out, error = collect.git_checked(repo, "rev-list", "--first-parent", "%s..%s" % (data_sha, tip))
        if len(_SINCE) > 64:
            _SINCE.clear()
        _SINCE[key] = None if error else {line.strip()[:9] for line in out.splitlines() if line.strip()}
    return _SINCE[key]


def section_merges_since(entry, stored, repo, tip):
    """(how many of the section's merges landed after the paragraph's records, whether that is only the most the list can show): by git
    from the stored data_sha when it can, else by the merge times against the time it was written."""
    landed = entry.get("landed") or []
    after = merges_after(repo, stored.get("data_sha"), tip)
    if after is not None:
        count = sum(1 for row in landed if str(row.get("sha") or "")[:9] in after)
    else:
        written = collect.parse_time(stored.get("written_at"))
        count = sum(1 for row in landed if written is not None and (collect.parse_time(row.get("time")) or 0) > written)
    return count, bool(landed) and count == len(landed) and len(landed) >= collect.SECTION_ROWS


def note_keys(entry, kind):
    """Every row key of a section's notes of `kind` (collect.note_group), or None when they were not read or not listed."""
    group = (entry.get("notes") or {}).get(kind)
    return set(group["keys"]) if isinstance(group, dict) and isinstance(group.get("keys"), list) else None


def stamp_words(stored, now):
    """'Written 4 December, 23:10, from the records up to "Title".' in this machine's time (the year only when it is not this one)."""
    written = collect.parse_time(stored.get("written_at"))
    if written is None:
        return "Written at a time the file does not say."
    when = time.localtime(written)
    day = "%d %s%s" % (when.tm_mday, summaries.MONTHS[when.tm_mon - 1], "" if when.tm_year == time.localtime(now).tm_year else " %d" % when.tm_year)
    title = stored.get("newest_merge_title")
    return "Written %s, %02d:%02d%s." % (day, when.tm_hour, when.tm_min, ', from the records up to "%s"' % title if title else "")


def cite_row(cite, kept, entry, counts, checked, keys):
    """One cited record as the page lists it, and what moved since: ({id, text}, a status reason key or None, a 'was, now' text or None)."""
    prefix, _sep, rest = cite.partition(":")
    kept = kept if isinstance(kept, dict) else {}
    if prefix == "n":
        was, now = kept.get("value"), counts.get(rest)
        label = COUNT_WORDS.get(rest, "A count")
        if isinstance(was, int) and isinstance(now, int) and was != now:
            return {"id": cite, "text": "%s: %d (%d when it was written)" % (label, now, was)}, None, "was %d when written, now %d" % (was, now)
        return {"id": cite, "text": "%s: %s" % (label, now if now is not None else was if was is not None else "not known")}, None, None
    title = str(kept.get("title") or "a record no longer listed")
    date = summaries.human_day(kept["date"]) if summaries.day_of(kept.get("date")) else None
    kind, reason = KIND_WORDS.get(prefix), None
    if prefix == "m":
        row = next((row for row in entry.get("landed") or [] if str(row.get("sha") or "")[:8] == rest), None)
        was = (kept.get("flags") or {}).get("ci")
        now = (True if row.get("ci") == "green" else False if row.get("ci") == "waiting" else None) if row and checked else None
        if isinstance(was, bool) and now is not None and now != was:
            reason = "ci_green" if now else "ci_moved"
    elif prefix == "ki":
        if keys["broken"] is not None and rest not in keys["broken"]:
            reason = "fixed"
    elif prefix == "plan":
        slug = rest.partition("/")[2]
        if slug and any(row.get("slug") == slug for row in entry.get("landed") or []):
            reason = "plan_landed"
    elif prefix == "row":
        kind = "Approved idea" if rest in (keys["planned"] or set()) | (keys["built"] or set()) else "Idea"
        if keys["built"] is not None and rest in keys["built"]:
            reason = "idea_built"
    text = "%s: %s%s" % (kind or "Record", title, ", " + date if date else "")
    if reason:
        text += " (%s)" % {"fixed": "fixed since", "plan_landed": "landed since", "idea_built": "built since"}.get(reason, "its test result moved since")
    return {"id": cite, "text": text}, reason, None


def summary_view(snap, sid, stored, smap=None, repo=None, now=None):
    """The `summary` of /api/section: {sentences: [{text, cites, changed, was_now}], stamp, stale, stale_reason, tech} from a stored
    paragraph and the snapshot, or {empty} with none. Greyed (stale) only when a cited record's status moved (each reason its own
    sentence) or summary_stale_merges of the section's merges landed after it; a cited count that moved only says 'was, now' on its
    sentence. Live lanes are never read."""
    if not stored:
        return {"empty": SUMMARY_NONE, "sentences": [], "stamp": None, "stale": False, "stale_reason": None}
    now = time.time() if now is None else now
    data = (snap or {}).get("sections") or {}
    entry = (data.get("by_id") or {}).get(sid) or {}
    smap = smap or summaries.sections.load_map()
    green = ((snap or {}).get("pipeline") or {}).get("green")
    checked = words.checked_by_full_run(smap, sid) if sid in smap.by_id else False
    counts = summaries.counts_of(entry, checked, green)
    keys = {kind: note_keys(entry, kind) for kind in ("broken", "planned", "built")}
    values = stored.get("cited_values") if isinstance(stored.get("cited_values"), dict) else {}
    sentences, reasons = [], []
    for sentence in stored.get("sentences") or []:
        if not isinstance(sentence, dict):
            continue
        rows, changed, moved = [], False, []
        for cite in [cite for cite in sentence.get("cites") or [] if isinstance(cite, str)][:summaries.CITES[1]]:
            row, reason, was_now = cite_row(cite, values.get(cite), entry, counts, checked, keys)
            rows.append(row)
            if reason:
                changed = True
                if reason not in reasons:
                    reasons.append(reason)
            if was_now:
                moved.append(was_now)
        sentences.append({"text": str(sentence.get("text") or ""), "cites": rows, "changed": changed, "was_now": "; ".join(moved) or None})
    limits = ((snap or {}).get("glance") or {}).get("limits") or {}
    most = limits.get("summary_stale_merges")
    most = int(most) if isinstance(most, (int, float)) and not isinstance(most, bool) and most >= 1 else collect.glance.SUMMARY_STALE_MERGES
    landed, capped = section_merges_since(entry, stored, repo, data.get("tip"))
    said = [REASONS[reason] for reason in reasons]
    if landed >= most:   # most is 1 or more, so '0 changes landed' is never said
        label = entry.get("label") or (smap.by_id.get(sid) or {}).get("label") or "this part"
        said.append("Out of date: %s landed in %s since it was written." % (
            "%d or more changes" % landed if capped else "1 change" if landed == 1 else "%d changes" % landed, label))
    return {"sentences": sentences, "stamp": stamp_words(stored, now), "stale": bool(said), "stale_reason": " ".join(said) or None,
            "tech": {"model": stored.get("model"), "data_sha": stored.get("data_sha"), "written_at": stored.get("written_at"),
                     "evidence_rev": stored.get("evidence_rev")}}


def section_answer(snap, sid, memo, lock=None, repo=None, store=None):
    """/api/section?id=ID: (status, JSON bytes). The panel (words.build, cut to words.BODY_LIMIT) with the section's written summary
    (summary_view; `store` is the summaries' folder, else the repo's) is built once for each section_key, summary file stamp and
    summary_stale_merges, and kept in `memo`; an unknown id is 404, a snapshot with no sections 503."""
    if not isinstance(sid, str) or not sid:
        return 404, b'{"error":"no section with that id"}'
    rev = section_key(snap, sid)
    if rev is None:
        return 503, json.dumps({"error": "the sections could not be read: %s" % (((snap or {}).get("sections") or {}).get("error") or "not collected")}).encode("utf-8")
    folder = store if store is not None else summary_folder(repo)
    stamp, stored = stored_summary(folder, sid)
    key = rev + ("summary", stamp, (((snap or {}).get("glance") or {}).get("limits") or {}).get("summary_stale_merges"))
    with lock or threading.Lock():
        if key in memo:
            return 200, memo[key]
    found = words.build(snap, sid, repo=repo)
    if found is None:
        return 404, b'{"error":"no section with that id"}'
    found["rev"] = rev[1]
    found["summary"] = summary_view(snap, sid, stored, repo=repo)
    body = words.fit(found)
    with lock or threading.Lock():
        if len(memo) >= SECTION_MEMO:
            memo.clear()
        memo[key] = body
    return 200, body


def period_answer(snap, sid, query, memo, lock=None, repo=None, now=None):
    """/api/section?id=ID&week=YYYY-MM-DD or &month=YYYY-MM (mission-section-history): (status, JSON bytes), one period of the section's
    Earlier fold (collect.section_period, words.period_answer): its merges' plain titles, days and full-run ticks, at most 50 and the rest
    counted. Kept in `memo` for each section_key and period; a period the section does not have, or both or a bad one, is 404."""
    weeks, months = query.get("week") or [], query.get("month") or []
    if not isinstance(sid, str) or not sid or len(weeks) + len(months) != 1:
        return 404, b'{"error":"no such period in that section"}'
    kind, key = ("week", weeks[0]) if weeks else ("month", months[0])
    rev = section_key(snap, sid)
    if rev is None:
        return 503, json.dumps({"error": "the sections could not be read: %s" % (((snap or {}).get("sections") or {}).get("error") or "not collected")}).encode("utf-8")
    memo_key = rev + (kind, key)
    with lock or threading.Lock():
        if memo_key in memo:
            return 200, memo[memo_key]
    found = collect.section_period(repo or collect.ROOT, snap, sid, kind, key, time.time() if now is None else now)
    if found is None:
        return 404, b'{"error":"no such period in that section"}'
    body = json.dumps(dict(words.period_answer(found), rev=rev[1]), ensure_ascii=False, separators=(",", ":")).encode("utf-8")
    with lock or threading.Lock():
        if len(memo) >= SECTION_MEMO:
            memo.clear()
        memo[memo_key] = body
    return 200, body


class SnapshotCache:
    """The collector's answer, kept for `ttl` seconds as the whole dict and as the page's encoded JSON; one lock, so tabs asking
    together cost one collect."""

    def __init__(self, collect_fn, ttl=CACHE_SECONDS, clock=time.monotonic):
        self.collect_fn = collect_fn
        self.ttl = ttl
        self.clock = clock
        self.lock = threading.Lock()
        self.stamp = None
        self.body = None
        self.page_body = None
        self.snap = None
        self.error = None

    def refresh(self):
        # the caller holds the lock
        if self.stamp is None or self.clock() - self.stamp >= self.ttl:
            try:
                self.snap = self.collect_fn()
                self.body = json.dumps(slim(self.snap), ensure_ascii=False).encode("utf-8")
                try:
                    self.page_body = json.dumps(page_view(self.snap), ensure_ascii=False, separators=(",", ":")).encode("utf-8")
                except Exception as error:  # the smaller view is a convenience: when it fails the page gets the whole snapshot, and the request lives
                    sys.stderr.write("page_view failed, sending the whole snapshot: %s: %s\n" % (type(error).__name__, error))
                    self.page_body = self.body
                self.error = None
            except Exception as error:  # a broken file must not take the server down
                self.snap = self.body = self.page_body = None
                self.error = "%s: %s" % (type(error).__name__, error)
            self.stamp = self.clock()

    def get(self, page=False):
        """(body bytes, error text): exactly one of them is None; `page` asks for the page's smaller one (page_view). A failed collect
        is kept for the same few seconds."""
        with self.lock:
            self.refresh()
            return self.page_body if page else self.body, self.error

    def get_snapshot(self):
        """(the snapshot dict, error text): the same collect as get(), whole."""
        with self.lock:
            self.refresh()
            return self.snap, self.error

    def invalidate(self):
        """The next request collects again (after an event was posted, so the timeline shows it at once)."""
        with self.lock:
            self.stamp = None


def host_name(header):
    """The host part of a Host header: "localhost:8765" gives localhost, "[::1]:8765" gives ::1."""
    header = (header or "").strip().lower()
    if header.startswith("["):
        return header[1:].split("]", 1)[0]
    return header.rsplit(":", 1)[0] if header.count(":") == 1 else header


COOKIE_DAYS = 400  # the longest a browser keeps a cookie


def cookie_name(port):
    """The key's cookie, one per port: a browser shares cookies across the ports of one host, so two servers do not clobber each other."""
    return "mission_key_%d" % port


def query_key_ok(query, token):
    """True when the query's t= is the token (compared in constant time)."""
    given = (urllib.parse.parse_qs(query).get("t") or [""])[0]
    return hmac.compare_digest(given.encode("utf-8"), token.encode("utf-8"))


def cookie_keys(header, name):
    """Every value of the cookie `name` in a Cookie header (a malformed part is skipped)."""
    keys = []
    for part in (header or "").split(";"):
        key, sep, value = part.strip().partition("=")
        if sep and key == name:
            keys.append(value.strip().strip('"'))
    return keys


def token_ok(query, token, cookie_header=None, name=None):
    """True when no token is needed, else when the query's t= matches it, or (when `name` is given) one of the Cookie header's values
    for `name` does; every comparison is in constant time."""
    if token is None:
        return True
    if query_key_ok(query, token):
        return True
    if name is None:
        return False
    found = False
    for given in cookie_keys(cookie_header, name):
        found = hmac.compare_digest(given.encode("utf-8"), token.encode("utf-8")) or found
    return found


def key_cookie(name, token):
    """The Set-Cookie value that lets the phone keep the key: HttpOnly (no script reads it), SameSite=Strict (no other site sends it)."""
    return "%s=%s; Path=/; Max-Age=%d; HttpOnly; SameSite=Strict" % (name, token, COOKIE_DAYS * 86400)


KEY_PAGE = (
    "<!doctype html><html lang=en><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
    "<meta name=color-scheme content='light dark'><title>Mission Control needs its key</title>"
    "<style>body{font:17px/1.5 system-ui,sans-serif;max-width:30em;margin:0 auto;padding:1.2em}h1{font-size:1.3em}"
    "code{background:#8884;padding:0 .3em;border-radius:4px;white-space:nowrap}</style>"
    "<h1>Mission Control needs its key</h1>"
    "<p>This address has no access key, or the wrong one. Open the link, or scan the QR code, that the server printed in its terminal "
    "when it started. Once opened, this phone keeps the key and the plain address works again.</p>"
    "<p>If the link is lost, start the server again: it prints it again. If it leaked, start it with <code>--new-token</code>.</p>"
).encode("utf-8")


def wants_page(path, accept):
    """True when a refused request is one a person opened in a browser (the page itself, or an Accept that names text/html), not a script."""
    return route(path) == "page" or "text/html" in (accept or "").lower()


def route(path):
    """"page", "snapshot", "overnight", "agent", "plan", "section", "event", "icon" or None for a request path."""
    if path in ("/", "/index.html"):
        return "page"
    if path == "/api/snapshot":
        return "snapshot"
    if path == "/api/overnight":
        return "overnight"
    if path == "/api/agent":
        return "agent"
    if path == "/api/plan":
        return "plan"
    if path == "/api/section":
        return "section"
    if path == "/api/event":
        return "event"
    if path == "/favicon.ico":
        return "icon"
    return None


class Handler(http.server.BaseHTTPRequestHandler):
    server_version = "MissionControl"
    protocol_version = "HTTP/1.1"
    # a bad request line still gets a status line: older 3.14 patches leave HTTP/0.9 here, which writes none
    default_request_version = "HTTP/1.0"
    timeout = 10  # a client that stalls does not hold a thread for ever

    cache = None   # set by make_server
    store = None   # the inbox.Inbox
    token = None
    lan = False
    index = INDEX
    section_memo = None  # section panels by section_key (make_server gives each server its own)
    summary_store = None  # the written summaries' folder; None is the repo's own
    section_lock = None
    repo = None      # the checkout whose git the section panel reads (what each section is built from)
    projects = None  # where the agent transcripts live: None reads the base folder and every worktree's own (as the snapshot does)

    def log_message(self, format, *args):  # noqa: A002
        # The default line holds the whole request, token included: log the method and the path only.
        # The standard library also calls this before a request is read (an idle connection timing out, a bad request line),
        # when the handler has no path or command yet; its message is left out too, since a bad request line it quotes can hold the token.
        path = urllib.parse.urlsplit(getattr(self, "path", "") or "").path or "-"
        command = getattr(self, "command", None) or "-"
        sys.stderr.write("%s %s %s\n" % (self.log_date_time_string(), command, path))

    def send(self, status, body=b"", content_type="text/plain; charset=utf-8", head=False, extra=()):
        # The page and the JSON answers go out gzipped to a client that asks (the slim snapshot is about 121 KB, about 20 KB gzipped,
        # sent every 5 s to a phone). Vary tells a cache the body depends on the request's Accept-Encoding, gzipped or not. HEAD says
        # the length of the body a GET would send. The bodies hold nothing a request wrote, so compressing them leaks nothing (BREACH).
        compressible = content_type.split(";")[0].strip() in GZIP_TYPES
        zipped = compressible and len(body) >= GZIP_MIN and accepts_gzip(self.headers.get("Accept-Encoding"))
        if zipped:
            body = gzip.compress(body, GZIP_LEVEL, mtime=0)
        self.send_response(status)
        if compressible:
            self.send_header("Vary", "Accept-Encoding")
        if zipped:
            self.send_header("Content-Encoding", "gzip")
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Content-Security-Policy", POLICY)
        self.send_header("Referrer-Policy", "no-referrer")
        for name, value in extra:
            self.send_header(name, value)
        self.end_headers()
        if not head:
            self.wfile.write(body)

    def serve(self, head):
        split = urllib.parse.urlsplit(self.path)
        kind = route(split.path)
        if not self.lan and host_name(self.headers.get("Host")) not in LOCAL_HOSTS:
            return self.send(403, b"forbidden host\n", head=head)
        name = cookie_name(self.server.server_address[1])
        if not token_ok(split.query, self.token, self.headers.get("Cookie"), name):
            if wants_page(split.path, self.headers.get("Accept")):
                return self.send(403, KEY_PAGE, "text/html; charset=utf-8", head)
            return self.send(403, b"forbidden: this address needs the key printed when the server started\n", head=head)
        if kind == "icon":
            return self.send(204, head=head)
        if kind == "page":
            try:
                with open(self.index, "rb") as handle:
                    page = handle.read()
            except OSError:
                return self.send(500, b"index.html is missing\n", head=head)
            # The page asked for with the key in its address hands the key to a cookie, so the page can drop ?t= from the address.
            keep = (("Set-Cookie", key_cookie(name, self.token)),) if self.token and query_key_ok(split.query, self.token) else ()
            return self.send(200, page, "text/html; charset=utf-8", head, extra=keep)
        if kind == "snapshot":
            body, error = self.cache.get(page=(urllib.parse.parse_qs(split.query).get("slim") or [""])[0] == "1")
            if body is None:
                return self.send(500, json.dumps({"error": error}).encode("utf-8"), "application/json; charset=utf-8", head)
            return self.send(200, body, "application/json; charset=utf-8", head)
        if kind == "overnight":
            return self.overnight(urllib.parse.parse_qs(split.query), head)
        if kind == "agent":
            return self.agent(urllib.parse.parse_qs(split.query), head)
        if kind == "plan":
            return self.plan(urllib.parse.parse_qs(split.query), head)
        if kind == "section":
            return self.section(urllib.parse.parse_qs(split.query, keep_blank_values=True), head)
        if kind == "event":
            return self.send(405, b"post an event here\n", head=head, extra=(("Allow", "POST"),))
        return self.send(404, b"not found\n", head=head)

    def overnight(self, query, head):
        snap, error = self.cache.get_snapshot()
        if snap is None:
            return self.send(500, json.dumps({"error": error}).encode("utf-8"), "application/json; charset=utf-8", head)
        try:
            report = collect.overnight_report(snap, (query.get("since") or [None])[0])
        except ValueError as problem:
            return self.send(400, json.dumps({"error": str(problem)}).encode("utf-8"), "application/json; charset=utf-8", head)
        return self.send(200, json.dumps(report, ensure_ascii=False).encode("utf-8"), "application/json; charset=utf-8", head)

    def agent(self, query, head):
        """An agent's last tool calls, read on open (not in the snapshot). The id only picks among the transcripts the snapshot reads
        (collect.find_agent_transcript compares names): it never becomes part of a path."""
        found = collect.agent_tools(self.projects, (query.get("id") or [None])[0])
        if found is None:
            return self.send(404, b'{"error":"no agent with that id"}', "application/json; charset=utf-8", head)
        return self.send(200, json.dumps(found, ensure_ascii=False).encode("utf-8"), "application/json; charset=utf-8", head)

    def plan(self, query, head):
        """A plan's PRs with their evidence (plan_detail), read on open: the phone's snapshot carries only each plan's counts."""
        snap, error = self.cache.get_snapshot()
        if snap is None:
            return self.send(500, json.dumps({"error": error}).encode("utf-8"), "application/json; charset=utf-8", head)
        found = plan_detail(snap, (query.get("id") or [None])[0])
        if found is None:
            return self.send(404, b'{"error":"no plan with that id"}', "application/json; charset=utf-8", head)
        return self.send(200, json.dumps(found, ensure_ascii=False).encode("utf-8"), "application/json; charset=utf-8", head)

    def section(self, query, head):
        """A section's panel in plain sentences (words.py), read on open and kept for each sections_rev."""
        snap, error = self.cache.get_snapshot()
        if snap is None:
            return self.send(500, json.dumps({"error": error}).encode("utf-8"), "application/json; charset=utf-8", head)
        sid = (query.get("id") or [None])[0]
        if "week" in query or "month" in query:
            status, body = period_answer(snap, sid, query, self.section_memo, self.section_lock, self.repo)
        else:
            status, body = section_answer(snap, sid, self.section_memo, self.section_lock, self.repo, self.summary_store)
        return self.send(status, body, "application/json; charset=utf-8", head)

    def do_GET(self):
        self.serve(head=False)

    def do_HEAD(self):
        self.serve(head=True)

    def declared_length(self):
        try:
            return max(0, int(self.headers.get("Content-Length") or "0"))
        except ValueError:
            return 0

    def refuse(self):
        # 405 for every way to change something; the body of the request is never kept (a small one is read and dropped, so the
        # client gets this answer and not a reset connection).
        self.drain(self.declared_length())
        self.close_connection = True
        allowed = "POST" if route(urllib.parse.urlsplit(self.path).path) == "event" else ALLOWED
        self.send(405, b"read only\n", extra=(("Allow", allowed),))

    do_PUT = do_DELETE = do_PATCH = do_OPTIONS = refuse

    def reject(self, status, text):
        """An answer to a POST whose body is not kept: a small one is read and dropped, then the connection closes after the answer."""
        self.drain(self.declared_length())
        self.close_connection = True
        self.send(status, (text + "\n").encode("utf-8"))

    def drain(self, length):
        """Read and drop a refused body (up to DRAIN_MAX), so the client gets the answer and not a reset connection."""
        remaining = min(length, DRAIN_MAX)
        while remaining > 0:
            chunk = self.rfile.read(min(remaining, 8192))
            if not chunk:
                break
            remaining -= len(chunk)

    def do_POST(self):
        """The one write: POST /api/event. Every other path is refused like the other methods."""
        split = urllib.parse.urlsplit(self.path)
        if route(split.path) != "event":
            return self.refuse()
        if not self.lan and host_name(self.headers.get("Host")) not in LOCAL_HOSTS:
            return self.reject(403, "forbidden host")
        if not token_ok(split.query, self.token):  # ?t= only: a cookie would let a page of another site post
            return self.reject(403, "forbidden: this address needs the key printed when the server started")
        # A web page of another site can send a plain-text POST without asking first; JSON needs a preflight, which this answers 405.
        if (self.headers.get("Content-Type") or "").split(";")[0].strip().lower() != "application/json":
            return self.reject(415, "send Content-Type: application/json")
        try:
            length = int(self.headers.get("Content-Length") or "")
        except ValueError:
            return self.reject(411, "send a Content-Length")
        if length < 0:
            return self.reject(400, "bad Content-Length")
        if length > inbox.MAX_BODY:
            return self.reject(413, "an event is at most %d bytes" % inbox.MAX_BODY)
        body = self.rfile.read(length)
        event, why = inbox.parse_event(body)
        if event is None:
            return self.send(400, json.dumps({"error": why}).encode("utf-8"), "application/json; charset=utf-8")
        try:
            if self.store is None:
                raise FileNotFoundError("no inbox file")
            self.store.add(event)
        except OSError as problem:
            return self.send(500, json.dumps({"error": "could not store the event: %s" % type(problem).__name__}).encode("utf-8"),
                             "application/json; charset=utf-8")
        self.cache.invalidate()
        return self.send(201, b'{"ok":true}', "application/json; charset=utf-8")


def make_server(host="127.0.0.1", port=8765, token=None, lan=False, hours=24.0, collect_fn=None, index=INDEX, ttl=CACHE_SECONDS,
                clock=time.monotonic, inbox_file=None, projects=None, repo=None, summary_store=None):
    """The server, not yet serving. `collect_fn` (no arguments, returns the snapshot dict) defaults to the real collector;
    `inbox_file` is where posted events are kept (the git common dir's file by default); `summary_store` is the written summaries'
    folder (the repo's, summaries.store_dir, by default)."""
    inbox_file = inbox_file or collect.inbox_path(collect.ROOT)
    if collect_fn is None:
        def collect_fn():
            return collect.snapshot(hours=hours, inbox=inbox_file)
    handler = type("MissionHandler", (Handler,), {"cache": SnapshotCache(collect_fn, ttl, clock), "token": token, "lan": lan,
                                                  "index": index, "store": inbox.Inbox(inbox_file) if inbox_file else None,
                                                  "projects": projects, "section_memo": {}, "section_lock": threading.Lock(),
                                                  "repo": collect.ROOT if repo is None else repo, "summary_store": summary_store})
    server = http.server.ThreadingHTTPServer((host, port), handler)
    server.daemon_threads = True
    return server


def lan_address():
    """This machine's address on the home network (a UDP socket that sends nothing), or its host name."""
    probe = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        probe.connect(("10.255.255.255", 1))
        return probe.getsockname()[0]
    except OSError:
        return socket.gethostname()
    finally:
        probe.close()


def tailnet_line(address, port, token):
    """The start line with the tailnet link (mission-tailscale), or None when this machine has no tailnet address (tailscale missing or down)."""
    if not address:
        return None
    return "Mission Control on the tailnet: http://%s:%d/?t=%s" % (address, port, token)


STABLE_TOKEN = re.compile(r"[A-Za-z0-9_-]{16,256}")


class KeySource(str):
    """lan_token's `where`: the words for the start line, plus `kind` ("token-file", "env" or "default"), so a --token-file that names the
    default path is still a key the owner gave (a plain str has no kind; key_lines then goes by the path)."""

    def __new__(cls, text, kind):
        self = super().__new__(cls, text)
        self.kind = kind
        return self


def lan_token(token_file=None, environ=None, new=False):
    """(token, where) for --lan: the first line of `token_file`, else VR_MISSION_TOKEN, else the default key file (access.py), made
    once and remade when `new` is set. `where` says which, for the start line. A token that is too short or holds other characters is
    a ValueError (it goes in a URL), and so is a default file others may read; `new` with a file or the variable is a ValueError too
    (those are the owner's to change)."""
    environ = os.environ if environ is None else environ
    if token_file or environ.get("VR_MISSION_TOKEN"):
        if new:
            raise ValueError("--new-token writes only the default key file; change the key in %s yourself"
                             % ("--token-file" if token_file else "VR_MISSION_TOKEN"))
    if token_file:
        with open(token_file, encoding="utf-8") as handle:
            given, source = handle.readline().strip(), KeySource(token_file, "token-file")
    elif environ.get("VR_MISSION_TOKEN"):
        given, source = environ["VR_MISSION_TOKEN"].strip(), KeySource("VR_MISSION_TOKEN", "env")
    else:
        source = access.default_path(environ)
        given, made = access.load_or_make(source, new)
        if made:
            source = "%s, %s" % (source, "a new key: phones that kept the old one need this link once" if new else "made now")
        source = KeySource(source, "default")
    if not STABLE_TOKEN.fullmatch(given):
        raise ValueError("the token in %s must be 16 to 256 of A-Z a-z 0-9 _ -" % source)
    return given, source


def key_lines(where, environ=None, now=None):
    """The start lines about the key, below the link. `where` is lan_token's second value. They never hold the key itself. For the default
    key file they also say how old it is and that --new-token replaces it when the link leaked (a key the owner gave is theirs to change)."""
    lines = ["(the key is from %s; without it every address answers 403; the phone keeps it after the first visit)" % where]
    path = access.default_path(environ)
    kind = getattr(where, "kind", None)
    if kind == "default" or (kind is None and (where == path or where.startswith(path + ", "))):
        age = None if where != path else access.key_age(path, now)
        if age is not None:
            lines[0] = lines[0].replace("(the key is from %s;" % where, "(the key is from %s, %s;" % (where, access.age_text(age)), 1)
        lines.append("If this link leaked (a photo, a chat), restart with --new-token: it replaces the key, and phones need the new link once.")
    return lines


def main(argv=None):
    parser = argparse.ArgumentParser(description="Mission Control: a read-only dashboard of the mod's development.")
    parser.add_argument("--port", type=int, default=8765)
    parser.add_argument("--lan", action="store_true", help="bind 0.0.0.0 for a phone, with the access key in the link")
    parser.add_argument("--token-file", help="with --lan: read the key from this file (else VR_MISSION_TOKEN, else %s)"
                        % access.default_path().replace(os.path.expanduser("~"), "~"))
    parser.add_argument("--new-token", action="store_true", help="with --lan: write a new key to the default key file (the link leaked)")
    parser.add_argument("--hours", type=float, default=24.0, help="only agents and sessions changed in the last N hours (default 24)")
    args = parser.parse_args(argv)
    token, where = None, None
    if args.new_token and not args.lan:
        parser.error("--new-token goes with --lan")
    if args.lan:
        try:
            token, where = lan_token(args.token_file, new=args.new_token)
        except (OSError, ValueError) as error:
            parser.error(str(error))
    server = make_server("0.0.0.0" if args.lan else "127.0.0.1", args.port, token, args.lan, args.hours)
    port = server.server_address[1]
    if args.lan:
        link = "http://%s:%d/?t=%s" % (lan_address(), port, token)
        print("Mission Control on the home network: %s" % link)
        notes = key_lines(where)
        print(notes[0])
        tailnet = tailnet_line(access.tailnet_address(), port, token)
        if tailnet:
            print(tailnet)
        drawn = access.qr_lines(link)
        if drawn:
            print(drawn)
        else:
            print("(install qrencode to see this link as a QR code)")
        for line in notes[1:]:  # below the QR code, where the eye ends up
            print(line)
    else:
        print("Mission Control: http://127.0.0.1:%d/" % port)
    sys.stdout.flush()
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
