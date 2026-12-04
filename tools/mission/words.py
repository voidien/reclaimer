#!/usr/bin/env python3
"""The sentences of Mission Control's section panel (round 3, mission-section-page, 2026-12-04): fixed templates filled from the collected
data, so every sentence the owner reads is plain English and true by construction (the owner, 12-04: "plain English; he should not have to dig
through diffs, JSON or CI logs").

    python3 tools/mission/words.py --section ID [--json]

prints one section's panel as the page shows it (read only: it collects a snapshot as the server does and reads git; no file is written).

Every template gives lines {text, cites, ages, quoted} (and `row` for one problem or idea of a list, mission-section-ideas): `cites` are the
evidence ids (m:<sha8>, plan:<slug>, ci:<sha8>, doc:<section>, note:<id or file>, n:<count key>), `ages` the times behind '{age:KEY}' placeholders, which the browser fills (so an age is right at every render), and `quoted`
the cleaned titles a sentence quotes. plain_problems() is the plain-English lint: the quoted titles are taken out, then a hex run, a known
slug, a path, a file extension, a backtick or a brace is refused. Titles go through sections.title_plain; the full titles, slugs, hashes and
paths stay in `details`, behind a tap.

The templates are pure. section_facts() is the one reader: what the section is built from (git ls-tree at origin/main's sha) and its design
notes' own heading, cached for each sha and map.
"""
import argparse
import datetime
import json
import os
import re
import subprocess
import sys

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
import ci_due  # noqa: E402
import sections  # noqa: E402

GROUPS = (("now", "Now"), ("verified", "Verified"), ("unverified", "Unverified"), ("broken", "Broken"), ("active", "Active"),
          ("built", "Built lately"), ("planned", "Planned"), ("ideas", "Ideas"))
CODE_EXTENSIONS = (".java", ".py", ".sh", ".js", ".html")
PLANNED_SHOWN = 8     # plan PRs listed one by one; the rest are counted
ACTIVE_SHOWN = 8
GAMETEST_ROWS = 5     # the groups of game tests one section lists by name; the rest are counted
BODY_LIMIT = 30 * 1024  # /api/section's answer is cut to this (details first)
AGE = re.compile(r"\{age:[\w-]+\}")
_FACTS = {}           # (repo, sha, map stamp) -> {sid: facts}


# ---- the lint ------------------------------------------------------------------------------------------------------------------------
def plain_problems(text, quoted=(), known_slugs=()):
    """What makes `text` not plain English for the owner, as a list (empty when it is plain). The quoted titles (already cleaned by
    title_plain) and the '{age:KEY}' placeholders are taken out first; then a hex run of 7 or more with a digit, a word of the known slug set
    that has a hyphen (a one-word slug such as 'stowage' is also a plain word), a path ('/' between word characters, or HEAD~), a file
    extension, a backtick and a brace are refused; so are a code name (kept_unread), a flag (--answers), one of the owner's row ids (i089,
    n1204e-..., ap-...) and a doc's file name (approved-ideas). Bare 'origin' and 'HEAD' are allowed."""
    text = AGE.sub(" ", str(text))
    for title in quoted:
        if title:
            text = text.replace(title, " ")
    problems = []
    if re.search(r"(?<![0-9a-f])(?=[0-9a-f]*\d)[0-9a-f]{7,}(?![0-9a-f])", text):
        problems.append("a hex run")
    slugs = set(known_slugs)
    for word in re.findall(r"[\w.-]+", text):
        word = word.strip(".")
        if word in slugs and "-" in word:
            problems.append("the slug %s" % word)
    if re.search(r"\w/\w", text) or "HEAD~" in text:
        problems.append("a path")
    if re.search(r"\.(?:java|md|json|py|sh)\b", text):
        problems.append("a file extension")
    if re.search(r"[`{}]", text):
        problems.append("a backtick or a brace")
    if re.search(r"(?<![\w-])[a-z0-9]+(?:_[a-z0-9]+)+(?![\w-])", text):
        problems.append("a code name")
    if re.search(r"(?<![\w-])--[a-z][\w-]*", text):
        problems.append("a flag")
    if re.search(r"(?<![\w-])(?:i\d{3}|n\d{4}[a-z]+-[\w-]+|ap-[a-z0-9][\w-]*)(?![\w-])", text):
        problems.append("a row id")
    if re.search(r"(?<![\w-])(?:approved-ideas|known-issues|running-decisions|debug-commands)(?![\w-])", text):
        problems.append("a file's name")
    return problems


# ---- small words ---------------------------------------------------------------------------------------------------------------------
def count(number, one, many=None):
    """'1 change', '0 changes', '2 changes'."""
    return "%d %s" % (number, one if number == 1 else (many or one + "s"))


def verb(number, one, many):
    return one if number == 1 else many


def possessive(name):
    """A name as it owns something: Ships' and Held's."""
    return name + ("'" if name.endswith("s") else "'s")


def day_words(ts):
    """A time as the owner reads a day: '4 December' (the machine's own time zone)."""
    when = datetime.datetime.fromtimestamp(ts)
    return "%d %s" % (when.day, when.strftime("%B"))


def parse_time(value):
    """An ISO time ('2026-12-04T02:00:00Z', '+0000' or '+00:00') as seconds, or None."""
    if isinstance(value, (int, float)):
        return float(value)
    if not isinstance(value, str) or not value:
        return None
    text = value.strip().replace("Z", "+00:00")
    text = re.sub(r"([+-]\d\d)(\d\d)$", r"\1:\2", text)
    try:
        when = datetime.datetime.fromisoformat(text)
    except ValueError:
        return None
    if when.tzinfo is None:
        when = when.astimezone()
    return when.timestamp()


def line(text, cites=(), ages=None, quoted=()):
    return {"text": text, "cites": list(cites), "ages": dict(ages or {}), "quoted": [title for title in quoted if title]}


def quote(title, known_slugs=()):
    """A title as a sentence quotes it: cleaned and cut by title_plain (no quote marks inside)."""
    return sections.title_plain(str(title or "").replace('"', "'"), known_slugs)[0]


def checked_by_full_run(smap, sid):
    """Whether the full test run checks the section: one of its paths is game code by ci_due's rules (src/main or src/generated, not a
    GameTest or an area note). A section with no paths of its own (the catch-all) counts as checked."""
    patterns = [pattern for pattern, owner, _length in smap.rules if owner == sid]
    if not smap.by_id.get(sid, {}).get("paths"):
        return True
    return any(not pattern.startswith("*") and ci_due.GAME.search(pattern) and not ci_due.TESTS.search(pattern) for pattern in patterns)


# ---- the templates -------------------------------------------------------------------------------------------------------------------
def now_lines(sec, facts):
    """Now: the fixed 'about' line, what it is built from and its design notes' title."""
    sid = sec["id"]
    out = [line(sec.get("about") or "%s is a part of the mod." % (sec.get("label") or sid), ["doc:%s" % sid])]
    if facts:
        if facts.get("code"):
            out.append(line("It is built from %s in %s." % (count(facts["code"], "code file"),
                                                             count(facts["dirs"], "package" if facts.get("java") else "folder")), ["n:code_files"]))
        elif facts.get("files"):
            out.append(line("It holds %s in %s." % (count(facts["files"], "file"), count(facts["dirs"], "folder")), ["n:files"]))
        else:
            out.append(line("It has no files of its own yet.", ["n:files"]))
        title = quote(facts.get("doc_title")) if facts.get("doc_title") else None
        if title:
            out.append(line('Its design notes are "%s".' % title, ["doc:%s" % sid], quoted=[title]))
        else:
            out.append(line("It has no design notes of its own.", ["doc:%s" % sid]))
    return out


def gametest_lines(sec, entry, ts):
    """The game tests of a section that passed in the last full test run (ts: its day): 'About 84 game tests for Ships passed in the last full
    test run (3 December), 4 of them across a restart.' The count is of the tests the section's classes hold at that run, each restart test
    (a Before and an After half) once, and a bench and a generated test left out; 'About' because a generator can add tests the count cannot
    see. A section with none says so; a count that could not be read says that."""
    label = sec.get("label") or sec["id"]
    found = entry.get("gametests")
    if not found:
        return []
    if not found.get("ok"):
        return [line("The game tests of %s could not be counted just now." % label, ["n:gametests"])]
    cites = ["n:gametests", "ci:%s" % str(found.get("sha"))[:8]]
    total = found.get("tests", 0) + found.get("restart_pairs", 0)
    if not total:
        out = [line("No game test is mapped to %s." % label, cites)]
    else:
        text = "About %d game %s for %s passed in the last full test run (%s)" % (total, verb(total, "test", "tests"), label, day_words(ts))
        pairs = found.get("restart_pairs", 0)
        out = [line(text + (", %d of them across a restart." % pairs if pairs else "."), cites)]
    classes = sorted((item for item in found.get("classes") or [] if item.get("tests") or item.get("restart_pairs")),
                     key=lambda item: (-(item.get("tests", 0) + item.get("restart_pairs", 0)), item.get("name") or ""))
    for item in classes[:GAMETEST_ROWS]:
        number = item.get("tests", 0) + item.get("restart_pairs", 0)
        out.append(dict(line("%s: %s" % (item.get("name"), count(number, "test")), cites), row=True))
    if len(classes) > GAMETEST_ROWS:
        out.append(line("And %d more %s." % (len(classes) - GAMETEST_ROWS, verb(len(classes) - GAMETEST_ROWS, "group of tests", "groups of tests")), cites))
    if found.get("generated"):
        out.append(line("It also has generated showcase tests, which are not counted.", cites))
    return out


def verified_lines(sec, entry, green, checked):
    """Verified: how many of its changes of the last 30 days were in the game when the last full test run passed, how many game tests it
    holds and how many of its changes with screen text were looked at in a client. A section the full run does not check says so instead,
    or, when game tests are mapped to it, that the run checks only those."""
    label = sec.get("label") or sec["id"]
    out = []
    ts = parse_time((green or {}).get("time"))
    tests = entry.get("gametests") or {}
    mapped = tests.get("tests", 0) + tests.get("restart_pairs", 0) if tests.get("ok") else 0
    if not checked and mapped:   # its game tests still run in the full run, so 'does not check' would contradict the count below
        out.append(line("The full test run checks only %s game %s; its other changes passed their own checks before they landed."
                        % (possessive(label), verb(mapped, "test", "tests")), ["n:landed_30d", "n:gametests"]))
    elif not checked:
        out.append(line("The full test run does not check %s; every change passed its own checks before it landed." % label, ["n:landed_30d"]))
    elif not green or ts is None:
        return [line("No full test run is recorded as passed yet, so none of its changes are counted as tested by one.", ["n:ci_unknown"])]
    else:
        number = entry.get("verified_recent", 0)
        out.append(line("The last full test run that passed was on %s; %d of %s changes in the last 30 days %s in it."
                        % (day_words(ts), number, possessive(label), verb(number, "was", "were")), ["n:verified_recent", "ci:%s" % str(green.get("sha"))[:8]]))
    if green and ts is not None:
        out += gametest_lines(sec, entry, ts)
    seen = entry.get("looked_seen", 0)
    if seen:
        out.append(line("%d of its changes that %s the screen %s looked at in a client." % (seen, verb(seen, "changes", "change"), verb(seen, "was", "were")),
                        ["n:looked_seen"]))
    return out


def unverified_lines(sec, entry, green, checked):
    """Unverified: what landed in the last 7 days, how many came after the last full test run that passed, a newer run that failed, and
    the changes to the screen no one looked at in a client."""
    week = entry.get("landed_7d", 0)
    text = "%s landed in the 7 days before today" % count(week, "change")
    cites = ["n:landed_7d"]
    if checked and green:
        waiting = entry.get("waiting_ci", 0)
        text += "; %d landed after the last full test run that passed." % waiting
        cites.append("n:waiting_ci")
    else:
        text += "."
    out = [line(text, cites)]
    red = (green or {}).get("last_red") if checked else None
    red_ts = parse_time((red or {}).get("time"))
    if red and red_ts is not None:
        out.append(line("The run on %s failed." % day_words(red_ts), ["ci:%s" % str(red.get("sha"))[:8]]))
    looks = entry.get("not_looked", 0)
    if looks:
        out.append(line("Of its changes in the last 30 days, %d that %s the screen %s not looked at in a client."
                        % (looks, verb(looks, "changes", "change"), verb(looks, "was", "were")), ["n:not_looked"]))
    return out


def active_lines(entry, starts, known_slugs=()):
    """Active: one line for each live work folder placed here, its age filled by the browser."""
    live = entry.get("live") or []
    if not live:
        return [line("No lane is working on it right now.", ["n:live"])]
    out = []
    for index, item in enumerate(live[:ACTIVE_SHOWN]):
        title = quote(item.get("label") or str(item.get("slug") or "").replace("-", " "), known_slugs) or "a change"
        started = min((starts[agent] for agent in item.get("agents") or [] if starts.get(agent)), default=None, key=lambda v: parse_time(v) or 0)
        key = "a%d" % (index + 1)
        if started:
            out.append(line('A lane is working on "%s" right now (started {age:%s} ago).' % (title, key), ["live:%s" % item.get("tree")],
                            {key: started}, [title]))
        else:
            out.append(line('A lane is working on "%s" right now.' % title, ["live:%s" % item.get("tree")], quoted=[title]))
    if len(live) > ACTIVE_SHOWN:
        out.append(line("%s more %s working on it." % (count(len(live) - ACTIVE_SHOWN, "lane"), verb(len(live) - ACTIVE_SHOWN, "is", "are")), ["n:live"]))
    return out


def planned_lines(entry, known_slugs=()):
    """Planned: the plan PRs placed here and not built yet, the ones that can start now first in the count."""
    planned = entry.get("planned") or []
    if not planned:
        return [line("No planned change is waiting for it.", ["n:planned"])]
    ready = sum(1 for item in planned if item.get("ready"))
    out = [line("%s planned for it %s not built yet; %d can start now." % (count(len(planned), "change"), verb(len(planned), "is", "are"), ready),
                ["n:planned"])]
    for item in planned[:PLANNED_SHOWN]:
        title = quote(item.get("title") or str(item.get("slug") or "").replace("-", " "), known_slugs) or "a change"
        out.append(line('"%s" %s.' % (title, "can start now" if item.get("ready") else "waits for another change first"),
                        ["plan:%s" % item.get("slug")], quoted=[title]))
    if len(planned) > PLANNED_SHOWN:
        out.append(line("And %d more." % (len(planned) - PLANNED_SHOWN), ["n:planned"]))
    return out


def row_line(row, known_slugs=()):
    """One problem or idea as a row of its list: its plain title, quoted whole (a row is a title, not a sentence)."""
    title = quote(row.get("title"), known_slugs) or "an untitled note"
    return dict(line(title, ["note:%s" % (row.get("ref") or row.get("source") or "")], quoted=[title]), row=True)


def guessed_words(number, first):
    """'3 more were matched by keyword and may be wrong.' ('3 were ...' when nothing was placed exactly)."""
    return "%d %s%s matched by keyword and may be wrong." % (number, "more " if not first else "", verb(number, "was", "were"))


def rows_lines(group, known_slugs=()):
    """The rows of a group, exact first, and 'And N more.' for the rest of its total."""
    out = [row_line(row, known_slugs) for row in group.get("rows") or []]
    rest = group.get("total", 0) - len(group.get("rows") or [])
    if rest > 0:
        out.append(line("And %d more." % rest, ["n:notes"]))
    return out


def broken_lines(sec, notes, known_slugs=()):
    """Broken: how many known problems are open, the guessed ones counted apart, then one row each (its first clause)."""
    label = sec.get("label") or sec["id"]
    group = (notes or {}).get("broken")
    if group is None:
        return [line("The known problems could not be read.", ["n:broken"])]
    exact, guessed = group.get("exact", 0), group.get("guessed", 0)
    if not group.get("tracked"):
        text = "Problems are not tracked for %s." % label
        if guessed:
            text += " %s from other areas %s placed here by keyword and may be wrong." % (count(guessed, "problem"), verb(guessed, "was", "were"))
    elif exact:
        text = "%s %s open." % (count(exact, "known problem"), verb(exact, "is", "are"))
        if guessed:
            text += " " + guessed_words(guessed, False)
    else:
        text = "No known problems are open."
        if guessed:
            text += " " + guessed_words(guessed, True)
    return [line(text, ["n:broken"])] + rows_lines(group, known_slugs)


def trend_lines(trend):
    """The week's turnover of known problems as one sentence: 'In the 7 days before today 3 problems were found and 5 fixed.'; [] when the
    count could not be read (None)."""
    if not trend:
        return []
    found, fixed = trend.get("found_7d", 0), trend.get("fixed_7d", 0)
    if not found and not fixed:
        return [line("In the 7 days before today no problem was found or fixed.", ["n:issue_trend"])]
    return [line("In the 7 days before today %s %s found and %d fixed." % (found, verb(found, "problem was", "problems were"), fixed), ["n:issue_trend"])]


def trend_weeks(trend, today=None):
    """One sentence for each calendar week with a problem found or fixed, newest first: [{key, text}] such as 'Week of 24 November: 2
    problems found, 1 fixed.'; [] when there is none or the count could not be read."""
    out = []
    for item in (trend or {}).get("weeks") or []:
        name = period_words("week", item.get("key"), today)
        found, fixed = item.get("found", 0), item.get("fixed", 0)
        if name and (found or fixed):
            out.append({"key": item["key"], "text": "%s: %s found, %d fixed." % (name, count(found, "problem"), fixed)})
    return out


def approved_lines(notes, known_slugs=()):
    """The approved ideas and the handoff's Next items placed here, for the end of Planned; nothing when there are none."""
    group = (notes or {}).get("planned")
    if not group or not group.get("total"):
        return []
    exact, guessed = group.get("exact", 0), group.get("guessed", 0)
    if exact:
        text = "%s %s approved and %s to be built." % (count(exact, "idea"), verb(exact, "is", "are"), verb(exact, "waits", "wait"))
        if guessed:
            text += " " + guessed_words(guessed, False)
    else:
        text = "No approved idea is placed here for sure; %d %s matched by keyword and may be wrong." % (guessed, verb(guessed, "was", "were"))
    return [line(text, ["n:planned_ideas"])] + rows_lines(group, known_slugs)


def built_lines(notes, known_slugs=()):
    """Built lately: the approved ideas a landed note closed ('Closes: ID'), one row each as 'Built: "The idea", 2 December.'; nothing
    when none was."""
    group = (notes or {}).get("built")
    if not group or not group.get("rows"):
        return []
    out = []
    for row in group["rows"]:
        title = quote(row.get("title"), known_slugs) or "an approved idea"
        when = parse_time(row.get("built_at"))
        out.append(dict(line('Built: "%s"%s.' % (title, ", " + day_words(when) if when is not None else ""),
                             ["note:%s" % (row.get("ref") or row.get("source") or "")], quoted=[title]), row=True))
    rest = group.get("total", 0) - len(group["rows"])
    if rest > 0:
        out.append(line("And %d more." % rest, ["n:built"]))
    return out


def ideas_lines(notes, known_slugs=()):
    """Ideas: '5 ideas wait for later; 3 more were matched by keyword and may be wrong.', then one row each."""
    group = (notes or {}).get("ideas")
    if group is None:
        return [line("The ideas could not be read.", ["n:ideas"])]
    exact, guessed = group.get("exact", 0), group.get("guessed", 0)
    if exact:
        text = "%s %s for later" % (count(exact, "idea"), verb(exact, "waits", "wait"))
        text += "; %d more %s matched by keyword and may be wrong." % (guessed, verb(guessed, "was", "were")) if guessed else "."
    elif guessed:
        text = "No idea is placed here for sure; %d %s matched by keyword and may be wrong." % (guessed, verb(guessed, "was", "were"))
    else:
        text = "No idea waits for it."
    return [line(text, ["n:ideas"])] + rows_lines(group, known_slugs)


def doc_stale_text(entry):
    """'Its design notes may be out of date: 14 of its last 20 code changes did not touch them.' for a section whose notes lag (collect.doc_check
    says so), else None."""
    found = entry.get("doc_check")
    if not found or not found.get("stale"):
        return None
    return "Its design notes may be out of date: %d of its last %d code changes did not touch them." % (found["untouched"], found["merges"])


def marks(sec, entry, checked):
    """The small marks under the header, each a plain phrase."""
    out = []
    stale = doc_stale_text(entry)
    if stale:
        out.append(stale)
    if not checked:
        out.append("Not in the full test run")
    if entry.get("other_count"):
        out.append("%s placed by a guess" % count(entry["other_count"], "change"))
    if entry.get("moves_30d"):
        out.append("%s that only moved files left out" % count(entry["moves_30d"], "change"))
    return out


def covered_at(green, checked):
    """When the last full test run that passed was, for a section that run checks (the run covers it); else None."""
    ts = parse_time((green or {}).get("time"))
    return (green or {}).get("time") if checked and ts is not None else None


def doc_stale(entry):
    """The server's amber mark for a section whose design notes may lag, {tone, text}, or None; the page may colour it by its tone."""
    text = doc_stale_text(entry)
    return {"tone": "amber", "text": text} if text else None


# ---- Earlier: the section's changes before this week, by week and then by month (mission-section-history) ---------------------------
def period_words(kind, key, today=None):
    """A period of the Earlier fold as the owner reads it: 'Week of 24 November' (its Monday; the year added when it is not this one) or
    'October 2026'; None for a key that is no period."""
    today = today or datetime.date.today()
    try:
        if kind == "week":
            monday = datetime.date.fromisoformat(key)
            return "Week of %d %s" % (monday.day, monday.strftime("%B")) + ("" if monday.year == today.year else " %d" % monday.year)
        if kind == "month":
            first = datetime.date.fromisoformat(key + "-01")
            return "%s %d" % (first.strftime("%B"), first.year)
    except (TypeError, ValueError):
        return None
    return None


def earlier_lines(history, today=None):
    """One sentence for each period of a section's history (collect.history_counts), the weeks newest first and then the months:
    [{kind, key, count, text}] such as 'Week of 24 November: 12 changes.' or 'October 2026: 164 changes.'; [] with no history."""
    out = []
    for kind, many in (("week", "weeks"), ("month", "months")):
        for item in (history or {}).get(many) or []:
            name = period_words(kind, item.get("key"), today)
            if name and item.get("count"):
                out.append({"kind": kind, "key": item["key"], "count": item["count"], "text": "%s: %s." % (name, count(item["count"], "change"))})
    return out


def merge_day(value):
    """A merge's time as the period's list shows it: 'Monday 24 November' (local), or '' when it cannot be read."""
    ts = parse_time(value)
    if ts is None:
        return ""
    when = datetime.datetime.fromtimestamp(ts)
    return "%s %d %s" % (when.strftime("%A"), when.day, when.strftime("%B"))


def upper_first(text):
    """A title as a line of its own starts: its first letter made upper case ('the look for a hull' to 'The look for a hull')."""
    return text[:1].upper() + text[1:] if text else text


def period_answer(found, today=None):
    """collect.section_period's answer as the page draws it: {id, kind, key, title, count, merges: [{title, day, ci}], more, more_text}."""
    shown = [{"title": upper_first(quote(row.get("title"))) or "A change", "day": merge_day(row.get("time")), "ci": row.get("ci")}
             for row in found["merges"]]
    more = found.get("more", 0)
    return {"id": found["id"], "kind": found["kind"], "key": found["key"], "title": period_words(found["kind"], found["key"], today),
            "count": found["count"], "merges": shown, "more": more,
            "more_text": "%d more %s not listed." % (more, verb(more, "change is", "changes are")) if more else ""}


def panel(sec, entry, green, checked, facts=None, starts=None, known_slugs=()):
    """The whole panel of one section: {id, header, marks, groups: [{key, title, lines}], details}. Broken and Ideas are left out of an
    entry with no notes (an older snapshot); a line with `row` is one problem or idea of a list. The page draws the groups it is given in this
    order."""
    starts = starts or {}
    notes = entry.get("notes")
    groups = {"now": now_lines(sec, facts), "verified": verified_lines(sec, entry, green, checked),
              "unverified": unverified_lines(sec, entry, green, checked), "active": active_lines(entry, starts, known_slugs),
              "planned": planned_lines(entry, known_slugs) + approved_lines(notes, known_slugs)}
    built = built_lines(notes, known_slugs)
    if built:
        groups["built"] = built
    if "notes" in entry:
        broken = broken_lines(sec, notes, known_slugs)
        groups["broken"] = broken[:1] + trend_lines(entry.get("issue_trend")) + broken[1:]
        groups["ideas"] = ideas_lines(notes, known_slugs)
    header = {"id": sec["id"], "label": sec.get("label") or sec["id"], "name": sec.get("name") or sec.get("label") or sec["id"],
              "group": sec.get("group"), "landed_7d": entry.get("landed_7d", 0), "landed_30d": entry.get("landed_30d", 0),
              "live": len(entry.get("live") or []), "last_landed_at": entry.get("last_landed_at"),
              "ci_covered_at": covered_at(green, checked), "doc_stale": doc_stale(entry)}
    details = {"landed": [{"title": row.get("title"), "sha": row.get("sha"), "slug": row.get("slug"), "time": row.get("time"),
                           "ci": row.get("ci"), "look": row.get("look"), "shared_with": row.get("shared_with") or []}
                          for row in entry.get("landed") or []],
               "planned": [{"title": item.get("title"), "slug": item.get("slug"), "plan": item.get("plan"), "ready": item.get("ready")}
                           for item in entry.get("planned") or []],
               "live": [{"tree": item.get("tree"), "branch": item.get("branch"), "slug": item.get("slug"), "agents": item.get("agents") or []}
                        for item in entry.get("live") or []],
               "green": {key: (green or {}).get(key) for key in ("sha", "time", "source")} if green else None,
               "red": (green or {}).get("last_red"),
               "notes": [dict({key: row.get(key) for key in ("title", "text", "source", "ref", "how", "built_at") if key in row}, kind=kind)
                         for kind in ("broken", "planned", "ideas", "built") for row in (((notes or {}).get(kind) or {}).get("rows") or [])],
               "paths": list(sec.get("paths") or []), "design_docs": list(sec.get("design_docs") or []),
               "doc_check": entry.get("doc_check")}
    return {"id": sec["id"], "header": header, "marks": marks(sec, entry, checked),
            "groups": [{"key": key, "title": title, "lines": groups[key]} for key, title in GROUPS if key in groups],
            "earlier": earlier_lines(entry.get("history")), "trend": trend_weeks(entry.get("issue_trend")), "details": details}


def all_lines(found):
    return [item for group in found["groups"] for item in group["lines"]]


def fit(found, limit=BODY_LIMIT):
    """The panel as JSON bytes of at most `limit`: the details lists are cut first (newest kept), then the planned and active lines."""
    def size():
        return len(json.dumps(found, ensure_ascii=False, separators=(",", ":")).encode("utf-8"))
    for key in ("notes", "landed", "planned", "live"):
        rows = found["details"].get(key) or []
        while rows and size() > limit:
            rows.pop()
            found["details"]["cut"] = True
    for group in found["groups"]:
        while group["key"] in ("planned", "built", "active", "broken", "ideas") and len(group["lines"]) > 1 and size() > limit:
            group["lines"].pop()
    return json.dumps(found, ensure_ascii=False, separators=(",", ":")).encode("utf-8")


# ---- what the section is built from (read only) --------------------------------------------------------------------------------------
def _git(repo, *args):
    try:
        run = subprocess.run(["git", "-C", repo] + list(args), capture_output=True, text=True, timeout=30)
    except (OSError, subprocess.SubprocessError):
        return None
    return run.stdout if run.returncode == 0 else None


def doc_title(text):
    """The first '# ' heading of a markdown text, or None."""
    for row in (text or "").splitlines():
        if row.startswith("# "):
            return row[2:].strip() or None
    return None


def section_facts(repo, sha, smap, stamp=None):
    """For every section, what it is built from at commit `sha`: {sid: {code, dirs, java, files, doc_title}}, or {} when git cannot read
    it. A file belongs to the section its longest path rule names (sections.path_section); ignored paths are left out. Code files are
    .java, .py, .sh, .js and .html; `dirs` counts their folders (packages when every one is Java), or every file's folders when it has
    none. Cached for each sha and map."""
    if not sha:
        return {}
    key = (repo, sha, stamp)
    if key in _FACTS:
        return _FACTS[key]
    listing = _git(repo, "ls-tree", "-r", "--name-only", sha)
    if listing is None:
        return {}
    grouped = {sid: [] for sid in smap.order}
    for path in listing.splitlines():
        if not path or smap.is_ignored(path):
            continue
        sid = smap.path_section(path)
        if sid in grouped:
            grouped[sid].append(path)
    out = {}
    for sid, paths in grouped.items():
        code = [path for path in paths if path.endswith(CODE_EXTENSIONS)]
        counted = code or paths
        docs = smap.by_id[sid].get("design_docs") or []
        out[sid] = {"code": len(code), "files": len(paths), "dirs": len({os.path.dirname(path) for path in counted}),
                    "java": bool(code) and all(path.endswith(".java") for path in code),
                    "doc_title": doc_title(_git(repo, "show", "%s:%s" % (sha, docs[0]))) if docs else None}
    if len(_FACTS) > 8:
        _FACTS.clear()
    _FACTS[key] = out
    return out


def known_slugs(data):
    """The slugs the section data names (merges, plans, live work): the lint refuses them in a sentence."""
    found = set()
    for entry in (data or {}).get("by_id", {}).values():
        for row in (entry.get("landed") or []) + (entry.get("planned") or []) + (entry.get("live") or []):
            if row.get("slug"):
                found.add(row["slug"])
    return found


def agent_starts(agents):
    """{agent id: its start time} from the snapshot's agent cards."""
    return {card.get("id"): card.get("started") for card in agents or [] if isinstance(card, dict) and card.get("id") and card.get("started")}


def build(snap, sid, smap=None, repo=None):
    """The panel of section `sid` from a snapshot (collect.snapshot), or None when the snapshot has no such section."""
    data = (snap or {}).get("sections") or {}
    entry = (data.get("by_id") or {}).get(sid)
    smap = smap or sections.load_map()
    sec = smap.by_id.get(sid)
    if entry is None or sec is None:
        return None
    green = ((snap or {}).get("pipeline") or {}).get("green")
    facts = section_facts(repo, data.get("tip"), smap, _stamp()).get(sid) if repo else None
    return panel(sec, entry, green, checked_by_full_run(smap, sid), facts, agent_starts(snap.get("agents")), known_slugs(data))


def _stamp(path=None):
    try:
        stat = os.stat(path or sections.DEFAULT_MAP)
        return (stat.st_mtime_ns, stat.st_size)
    except OSError:
        return None


def fill_ages(text, ages, now):
    """A sentence with its '{age:KEY}' placeholders filled as the browser does (for the command line)."""
    def one(match):
        ts = parse_time(ages.get(match.group(0)[5:-1]))
        if ts is None:
            return "?"
        seconds = max(0, int(now - ts))
        return "%d s" % seconds if seconds < 90 else "%d min" % round(seconds / 60) if seconds < 5400 else "%.1f h" % (seconds / 3600)
    return AGE.sub(one, text)


def main(argv=None):
    parser = argparse.ArgumentParser(description="Print one section's panel of Mission Control as plain sentences (read only).")
    parser.add_argument("--section", required=True, help="the section id (python3 tools/mission/sections.py --counts lists them)")
    parser.add_argument("--json", action="store_true", help="print the panel as the server answers /api/section")
    args = parser.parse_args(argv)
    smap = sections.load_map()
    if args.section not in smap.by_id:
        print("No section is called %r. The sections: %s" % (args.section, ", ".join(smap.order)), file=sys.stderr)
        return 2
    import collect  # the whole collector, only for the command line
    snap = collect.snapshot()
    found = build(snap, args.section, smap, collect.ROOT)
    if found is None:
        print("The snapshot has no sections (%s)" % ((snap.get("sections") or {}).get("error") or "not collected"), file=sys.stderr)
        return 1
    if args.json:
        print(fit(found).decode("utf-8"))
        return 0
    now = datetime.datetime.now().timestamp()
    head = found["header"]
    print("%s: %d this week, %d in 30 days%s" % (head["name"], head["landed_7d"], head["landed_30d"],
                                                  "; " + ", ".join(found["marks"]) if found["marks"] else ""))
    for group in found["groups"]:
        print("\n%s" % group["title"])
        for item in group["lines"]:
            print("  " + fill_ages(item["text"], item["ages"], now))
    if found.get("earlier"):
        print("\nEarlier")
        for item in found["earlier"]:
            print("  " + item["text"])
    if found.get("trend"):
        print("\nProblems found and fixed, week by week")
        for item in found["trend"]:
            print("  " + item["text"])
    return 0


if __name__ == "__main__":
    sys.exit(main())
