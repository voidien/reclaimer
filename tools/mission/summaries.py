#!/usr/bin/env python3
"""Mission Control's per-section summary paragraphs: the evidence pack a model writes from, the store, and the validator that checks a
written paragraph against the records before it is kept (mission-summary-pack, 2026-12-04). Zero tokens here: this file never asks a
model anything. A model (Haiku or Sonnet, the owner's answer of 12-04) reads `pack`, writes at most 4 short sentences for a section, each
citing the records it rests on, and hands them to `store`. The validator then refuses, never edits: a paragraph that says a number the
records do not say, a status the cited records do not show, a time that will go stale ("this week") or a judgement ("healthy") is thrown
away and the old one stays.

    python3 tools/mission/summaries.py pack [--due | --section ID] [--out FILE] [--part N]
    python3 tools/mission/summaries.py due [--count] [--timeout SECONDS]
    python3 tools/mission/summaries.py store --batch FILE --agent ID
    python3 tools/mission/summaries.py check
    python3 tools/mission/summaries.py refusals [--by-rule]

All read the whole snapshot (collect.snapshot()), or one saved with `collect.py --json > FILE` through `--snapshot FILE`. The store is
<git common dir>/void-reclaimer-summaries/ (`--store DIR` for another), beside the inbox, never committed: one <section>.json each, the
3 older versions beside it as <section>.json.1 to .3, and refusals.jsonl (capped at 500 lines). Python standard library only.
"""
import argparse
import datetime
import hashlib
import json
import os
import re
import shutil
import sys
import threading
import time

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
import collect  # noqa: E402  (the snapshot, the transcript finder and the git common dir)
import sections  # noqa: E402  (title_plain: the owner's titles)
import words  # noqa: E402  (plain_problems: the plain-English lint; checked_by_full_run; known_slugs)

STORE_NAME = collect.SUMMARIES_NAME
REFUSALS = "refusals.jsonl"
MAX_REFUSALS = 500          # lines kept, as the inbox's MAX_EVENTS: the oldest go
KEEP_VERSIONS = 3
MAX_EVIDENCE = 30
PACK_BYTES = 5 * 1024       # one section's pack
TEMPLATE_ROOM = 1300        # bytes left for the template sentences when the evidence is trimmed
PART_TOKENS = 60000         # one `pack --due` answer: over this it is split into parts
BYTES_PER_TOKEN = 3
MAX_BATCH_BYTES = 400_000
COLD_SNAPSHOT = 8.0         # seconds a cold collect.snapshot() took on the live repo, idle (r3 review, 2026-12-04)
TIMEOUT = 20.0              # `due`: seconds to wait for the snapshot before printing nothing: over twice a cold one, for a busy machine
REFUSAL_DAYS = 30
SENTENCES = (1, 4)
LENGTH = (40, 200)
CITES = (1, 4)
QUOTA = {"merge": 12, "issue": 8, "planned": 5, "approved": 4, "idea": 3}
HASHED = ("merge", "issue", "planned", "approved", "ci")   # evidence_rev reads these kinds only

MONTHS = ("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
NUMBER_WORDS = {w: i for i, w in enumerate("zero one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen "
                                           "sixteen seventeen eighteen nineteen twenty".split())}
# What the next noun after a number names, and which count keys and cited items are of that kind.
NOUNS = (("issue", re.compile(r"^(?:problems?|issues?|bugs?)$")), ("change", re.compile(r"^(?:changes?|merges?)$")),
         ("test", re.compile(r"^tests?$")), ("plan", re.compile(r"^(?:plans?|planned)$")), ("idea", re.compile(r"^ideas?$")))
COUNT_KIND = {"landed_7d": "change", "landed_30d": "change", "waiting_ci": "change", "verified_tests": "test", "open_issues": "issue",
              "found_week": "issue", "fixed_week": "issue", "planned": "plan", "ideas": "idea"}
ITEM_KIND = {"merge": "change", "issue": "issue", "planned": "plan", "approved": "plan", "idea": "idea"}
NEGATORS = {"no", "not", "nothing", "never", "none", "without", "cannot"}
STATUS_CI = {"tested", "passed", "passes", "verified", "green"}
STATUS_ISSUE = {"broken", "problem", "problems", "bug", "bugs", "fails", "failed", "failing", "issue", "issues"}
STATUS_PLAN = {"planned", "approved", "next", "waiting"}
STATUS_FIXED = {"fixed", "solved", "resolved"}
RELATIVE = re.compile(r"\b(?:today|yesterday|tomorrow|tonight|recently|lately|now|currently|ago|this (?:week|month|morning)|"
                      r"last (?:week|month)|earlier today|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b", re.I)
JUDGEMENT = re.compile(r"\b(?:all|every|everything|none|most|mostly|several|many|few|always|healthy|stable|solid|on track|done|ready|"
                       r"complete|good|bad)\b", re.I)
ISO_DATE = re.compile(r"\b(\d{4})-(\d{2})-(\d{2})\b")
DAY_FIRST = re.compile(r"\b(\d{1,2}) (%s)(?: (\d{4}))?\b" % "|".join(MONTHS))
MONTH_FIRST = re.compile(r"\b(%s) (\d{1,2})(?:, (\d{4}))?\b" % "|".join(MONTHS))
TOKEN = re.compile(r"\d[\d,]*|[A-Za-z][A-Za-z']*")
SENTINEL = "¶"

RULES = [
    "Write 1 to 4 sentences of 40 to 200 characters. Each cites 1 to 4 ids from the pack (evidence ids, n:KEY for a count, doc:SECTION).",
    "Every number must be the value of a cited n:KEY, or the count of cited items of the kind the next noun names "
    "(problems, changes, tests, plans, ideas). Other numbers are refused; so is a number you have to work out.",
    "A status word needs evidence cited in the same sentence: tested, passed, verified, green need a cited item that passed a full "
    "test run (ci true) or n:verified_tests; broken, problem, bug, fails need a cited problem; planned, approved, next, waiting need a "
    "cited plan or approved idea; 'not yet' and 'after the last' need a cited change that has not been through a full run; fixed needs "
    "n:fixed_week. A status word after no, not, nothing or never is refused: say only what is there, never what is absent.",
    "No relative time (today, now, this week, recently, a weekday, ago). A date is absolute ('4 December 2026') and must be the date of "
    "a cited item or of n:KEY (the as-of date).",
    "No quantifier or judgement (all, every, none, most, several, many, few, healthy, stable, solid, on track, done, ready, complete, "
    "good, bad), no '%', no slug, hash, path or flag. A cited title may be quoted as it stands in the pack.",
    "You may use the template_sentences as they are.",
]


# ---- small helpers -------------------------------------------------------------------------------------------------------------------
def human_day(day):
    """'2026-12-04' as '4 December 2026' (no locale: the month names are above)."""
    year, month, date = (int(part) for part in day[:10].split("-"))
    return "%d %s %d" % (date, MONTHS[month - 1], year)


def day_of(stamp):
    """The date part of an ISO time, or None."""
    return stamp[:10] if isinstance(stamp, str) and re.match(r"^\d{4}-\d{2}-\d{2}", stamp) else None


def short(title, known=()):
    return sections.title_plain(str(title or "").replace('"', "'"), known)[0]


def digest(value):
    return hashlib.sha1(json.dumps(value, sort_keys=True, default=str, separators=(",", ":")).encode("utf-8")).hexdigest()


def size_of(value):
    return len(json.dumps(value, ensure_ascii=False, separators=(",", ":")).encode("utf-8"))


def row_id(prefix, row):
    """A stable id for a note row: its own id, else a short hash of its title (a line number would move the id)."""
    return "%s:%s" % (prefix, collect.note_key(row))


# ---- the pack ------------------------------------------------------------------------------------------------------------------------
def item(ident, kind, title, date=None, **flags):
    return {"id": ident, "kind": kind, "title": title, "date": date, "flags": {key: value for key, value in flags.items() if value is not None}}


def evidence_items(entry, sec, smap, green, checked, known):
    """The records a section's paragraph may cite, in the order they are kept when the pack is too big. Live lanes are not here: the
    page shows them live, and a paragraph that named one would be wrong within minutes."""
    out = []
    tests = entry.get("gametests") or {}
    if green and green.get("sha") and (checked or tests.get("tests")):
        out.append(item("ci:%s" % str(green["sha"])[:8], "ci", "The last full test run that passed", day_of(green.get("time")), ci=True))
        red = green.get("last_red") or {}
        if red.get("sha") and checked:
            out.append(item("ci:%s" % str(red["sha"])[:8], "ci", "A newer full test run that failed", day_of(red.get("time")), ci=False))
    for row in (entry.get("landed") or [])[:QUOTA["merge"]]:
        ci = row.get("ci")
        out.append(item("m:%s" % str(row.get("sha"))[:8], "merge", short(row.get("title"), known), day_of(row.get("time")),
                        ci=(True if ci == "green" else False if ci == "waiting" else None) if checked else None,
                        looked=True if row.get("look") == "seen" else None, guessed=True if row.get("how") in ("keyword", "other") else None))
    notes = entry.get("notes") or {}

    def rows(kind):
        group = notes.get(kind) or {}
        return sorted(group.get("rows") or [], key=lambda row: row.get("how") != "exact")   # the sure ones first

    for row in rows("broken")[:QUOTA["issue"]]:
        out.append(item(row_id("ki", row), "issue", short(row.get("title"), known), guessed=True if row.get("how") == "guessed" else None))
    for plan in (entry.get("planned") or [])[:QUOTA["planned"]]:
        out.append(item("plan:%s/%s" % (plan.get("plan_key"), plan.get("slug")), "planned", short(plan.get("title"), known),
                        ready=True if plan.get("ready") else None))
    for row in rows("planned")[:QUOTA["approved"]]:
        out.append(item(row_id("row", row), "approved", short(row.get("title"), known), guessed=True if row.get("how") == "guessed" else None))
    if sec.get("design_docs"):
        out.append(item("doc:%s" % sec["id"], "doc", "The design notes for %s" % (sec.get("label") or sec["id"]),
                        stale=True if (entry.get("doc_check") or {}).get("stale") else None))
    for row in rows("ideas")[:QUOTA["idea"]]:
        out.append(item(row_id("row", row), "idea", short(row.get("title"), known), guessed=True if row.get("how") == "guessed" else None))
    seen, kept = set(), []
    for found in out:   # one id once: an idea that is also approved keeps its first place
        if found["id"] not in seen:
            seen.add(found["id"])
            kept.append(found)
    return kept


def counts_of(entry, checked, green):
    """The numbers a sentence may state, each None (and left out) when its source could not be read."""
    notes = entry.get("notes") or {}

    def exact(kind):
        group = notes.get(kind)
        return group.get("exact") if group and group.get("tracked") else None

    tests = entry.get("gametests") or {}
    trend = entry.get("issue_trend") or {}
    approved = exact("planned")
    found = {"landed_7d": entry.get("landed_7d", 0), "landed_30d": entry.get("landed_30d", 0),
             "waiting_ci": entry.get("waiting_ci", 0) if checked and green else None,
             "verified_tests": tests.get("tests") if tests.get("ok") else None, "open_issues": exact("broken"),
             "planned": len(entry.get("planned") or []) + (approved or 0) if approved is not None or entry.get("planned") is not None else None,
             "ideas": exact("ideas"), "found_week": trend.get("found_7d") if trend else None, "fixed_week": trend.get("fixed_7d") if trend else None}
    return {key: value for key, value in found.items() if value is not None}


def evidence_rev(items):
    """A hash of the ids and status flags of the landed, problem, planned, approved and test-run items only: not the counts, not the live
    lanes, not the ideas, so a paragraph goes out of date only when its own evidence changes."""
    return digest(sorted([found["id"], sorted(found["flags"].items())] for found in items if found["kind"] in HASHED))[:16]


def build_pack(snap, sid, smap, known=()):
    """The evidence pack of section `sid` from a snapshot, or None when the snapshot has no such section. See the module doc."""
    data = (snap or {}).get("sections") or {}
    entry = (data.get("by_id") or {}).get(sid)
    sec = smap.by_id.get(sid)
    if not data.get("ok") or entry is None or sec is None:
        return None
    green = ((snap or {}).get("pipeline") or {}).get("green")
    checked = words.checked_by_full_run(smap, sid)
    as_of = day_of((snap or {}).get("generated")) or time.strftime("%Y-%m-%d", time.gmtime())
    counts = counts_of(entry, checked, green)
    ranked = evidence_items(entry, dict(sec, id=sid), smap, green, checked, known)[:MAX_EVIDENCE]
    pack = {"section": sid, "label": sec.get("label") or sid, "data_sha": str(data.get("tip") or "")[:12], "newest_merge": None,
            "as_of": as_of, "counts": counts, "evidence": ranked, "evidence_rev": None, "template_sentences": []}
    while len(ranked) > 1 and size_of(pack) + TEMPLATE_ROOM > PACK_BYTES:
        ranked.pop()   # the lowest-priority record goes first (the list is in keeping order)
    pack["newest_merge"] = ranked_title(ranked)
    pack["evidence_rev"] = evidence_rev(ranked)
    pack["evidence"] = newest_first(ranked)
    pack["template_sentences"] = templates(pack, known)
    while pack["template_sentences"] and size_of(pack) > PACK_BYTES:
        pack["template_sentences"].pop()
    pack["pack_hash"] = digest({key: value for key, value in pack.items() if key != "pack_hash"})
    return pack


def ranked_title(items):
    merges = [found for found in items if found["kind"] == "merge"]
    return merges[0]["title"] if merges else None


def newest_first(items):
    """The items by date, newest first (an undated one after the dated, the keeping order inside each)."""
    dated = sorted((found for found in items if found["date"]), key=lambda found: found["date"], reverse=True)
    return dated + [found for found in items if not found["date"]]


def build_packs(snap, smap, ids=None, known=None):
    known = words.known_slugs((snap or {}).get("sections")) if known is None else known
    found = {}
    for sid in ids if ids is not None else smap.order:
        pack = build_pack(snap, sid, smap, known)
        if pack is not None:
            found[sid] = pack
    return found


def templates(pack, known=()):
    """The fixed sentences a paragraph may reuse as they stand. Each one is checked by the same validator the paragraph goes through, and
    one that would not pass is left out, so a template can never teach the model a sentence the store refuses."""
    label, as_of, counts = pack["label"], human_day(pack["as_of"]), pack["counts"]
    items = {found["id"]: found for found in pack["evidence"]}
    green = next((found for found in pack["evidence"] if found["kind"] == "ci" and found["flags"].get("ci") is True), None)
    waiting = next((found for found in pack["evidence"] if found["kind"] == "merge" and found["flags"].get("ci") is False), None)
    out = []

    def add(text, cites):
        out.append({"text": text, "cites": cites})

    def plural(number, one, many):
        return one if number == 1 else many

    merges = [found for found in pack["evidence"] if found["kind"] == "merge"]
    if merges:
        add('The newest change in %s is "%s", landed on %s.' % (label, merges[0]["title"], human_day(merges[0]["date"])) if merges[0]["date"] else
            'The newest change in %s is "%s".' % (label, merges[0]["title"]), [merges[0]["id"]])
    if "landed_7d" in counts:
        number = counts["landed_7d"]
        add("%d %s landed in %s in the 7 days up to %s." % (number, plural(number, "change", "changes"), label, as_of), ["n:landed_7d"])
    if counts.get("waiting_ci") and green and waiting:
        number = counts["waiting_ci"]
        add("%d %s landed in %s after the last full test run that passed." % (number, plural(number, "change", "changes"), label),
            ["n:waiting_ci", waiting["id"], green["id"]])
    if counts.get("verified_tests") and green:
        number = counts["verified_tests"]
        add("%d game %s of %s passed in the last full test run on %s." % (number, plural(number, "test", "tests"), label, human_day(green["date"]))
            if green["date"] else "%d game %s of %s passed in the last full test run." % (number, plural(number, "test", "tests"), label),
            ["n:verified_tests", green["id"]])
    if counts.get("open_issues"):
        number = counts["open_issues"]
        add("As of %s, %s has %d known %s that %s open." % (as_of, label, number, plural(number, "problem", "problems"), plural(number, "is", "are")),
            ["n:open_issues"])
    if counts.get("found_week"):
        number = counts["found_week"]
        add("%d %s in %s %s found in the 7 days up to %s." % (number, plural(number, "problem", "problems"), label, plural(number, "was", "were"), as_of),
            ["n:found_week"])
    if counts.get("fixed_week"):
        number = counts["fixed_week"]
        add("%d %s in %s %s fixed in the 7 days up to %s." % (number, plural(number, "problem", "problems"), label, plural(number, "was", "were"), as_of),
            ["n:fixed_week"])
    if counts.get("planned"):
        number = counts["planned"]
        add("As of %s, %d planned %s for %s %s waiting to be built." % (as_of, number, plural(number, "change", "changes"), label, plural(number, "is", "are")),
            ["n:planned"])
    if counts.get("ideas"):
        number = counts["ideas"]
        add("As of %s, %d %s for %s %s listed for later." % (as_of, number, plural(number, "idea", "ideas"), label, plural(number, "is", "are")), ["n:ideas"])
    return [found for found in out if not validate_sentence(pack, found["text"], found["cites"], 1, known)]


# ---- the validator -------------------------------------------------------------------------------------------------------------------
def index_of(pack):
    """{cite id: {value, date, kind, title, flags}} for everything the pack lets a sentence cite."""
    found = {}
    for record in pack["evidence"]:
        found[record["id"]] = {"kind": record["kind"], "title": record["title"], "date": record["date"], "flags": record["flags"], "value": None}
    for key, value in pack["counts"].items():
        found["n:%s" % key] = {"kind": "count", "title": key, "date": pack["as_of"], "flags": {}, "value": value, "count_kind": COUNT_KIND[key]}
    return found


def refuse(rule, reason, index, text):
    return {"rule": rule, "reason": reason, "sentence_number": index, "sentence": text}


def number_of(token):
    return int(token.replace(",", "")) if token[0].isdigit() else NUMBER_WORDS.get(token.lower())


def validate_sentence(pack, text, cites, number, known=()):
    """None for a sentence the records back, else {rule, reason, sentence_number, sentence}. See the module doc for each rule."""
    found = index_of(pack)
    if not isinstance(text, str) or not LENGTH[0] <= len(text.strip()) <= LENGTH[1] or "\n" in text:
        return refuse("shape", "sentence %d is %d characters; it must be %d to %d on one line" % (
            number, len(text) if isinstance(text, str) else 0, LENGTH[0], LENGTH[1]), number, text)
    if not isinstance(cites, list) or not CITES[0] <= len(cites) <= CITES[1] or not all(isinstance(cite, str) for cite in cites):
        return refuse("shape", "sentence %d must cite %d to %d ids" % (number, CITES[0], CITES[1]), number, text)
    for cite in cites:
        if cite not in found:
            return refuse("cite", "sentence %d cites %s, which is not in the pack" % (number, cite), number, text)
    cited = [found[cite] for cite in dict.fromkeys(cites)]
    titles = sorted({record["title"] for record in cited if record["kind"] not in ("count",) and record["title"]}, key=len, reverse=True)
    clean = text
    for title in titles:
        clean = clean.replace(title, " %s " % SENTINEL)
        if title.endswith("…"):
            clean = clean.replace(title[:-1], " %s " % SENTINEL)
    if "%" in text:
        return refuse("percent", "sentence %d uses a percent sign; a number is stated as a count" % number, number, text)
    dates = []
    for regex, order in ((ISO_DATE, "ymd"), (DAY_FIRST, "dmy"), (MONTH_FIRST, "mdy")):
        def take(match, order=order):
            parts = match.groups()
            if order == "ymd":
                dates.append((int(parts[0]), int(parts[1]), int(parts[2])))
            elif order == "dmy":
                dates.append((int(parts[2]) if parts[2] else None, MONTHS.index(parts[1]) + 1, int(parts[0])))
            else:
                dates.append((int(parts[2]) if parts[2] else None, MONTHS.index(parts[0]) + 1, int(parts[1])))
            return " ¤ "
        clean = regex.sub(take, clean)
    tokens = TOKEN.findall(clean)
    lower = [token.lower() for token in tokens]
    problem = check_numbers(tokens, lower, cited, number, text)
    if problem:
        return problem
    problem = check_status(lower, clean, cited, number, text)
    if problem:
        return problem
    wrong = RELATIVE.search(clean)
    if wrong:
        return refuse("time", 'sentence %d says "%s", which will not stay true as it ages; give an absolute date' % (number, wrong.group(0)), number, text)
    cited_days = {record["date"] for record in cited if record["date"]}
    for year, month, day in dates:
        if not any(date[5:7] == "%02d" % month and date[8:10] == "%02d" % day and (year is None or date[:4] == str(year)) for date in cited_days):
            return refuse("date", "sentence %d names the date %d-%02d-%02d, which no cited record has" % (number, year or 0, month, day), number, text)
    wrong = JUDGEMENT.search(clean)
    if wrong:
        return refuse("words", 'sentence %d says "%s", a judgement or a quantity the records do not give' % (number, wrong.group(0)), number, text)
    issues = words.plain_problems(text, titles, known)
    if issues:
        return refuse("plain", "sentence %d is not plain English: %s" % (number, ", ".join(issues)), number, text)
    return None


def check_numbers(tokens, lower, cited, number, text):
    counts = [record for record in cited if record["kind"] == "count"]
    for at, token in enumerate(tokens):
        value = number_of(token) if (token[0].isdigit() or lower[at] in NUMBER_WORDS) else None
        if value is None:
            continue
        following = lower[at + 1:at + 4]
        if value in (7, 30) and following[:1] in (["days"], ["day"]):
            continue   # the two windows the counts are of
        kind = next((name for word in following for name, regex in NOUNS if regex.match(word)), None)
        options = {record["value"] for record in counts if kind is None or record["count_kind"] == kind}
        recorded = [record["value"] for record in counts if kind is not None and record["count_kind"] == kind]
        if kind:
            options |= {sum(1 for record in cited if ITEM_KIND.get(record["kind"]) == kind)} - {0}
        if value not in options:
            said = recorded[0] if recorded else (sum(1 for record in cited if ITEM_KIND.get(record["kind"]) == kind) if kind else None)
            return refuse("number", "sentence %d says %d, the records say %s" % (number, value, said if said is not None else "nothing for it"),
                          number, text)
    return None


def check_status(lower, clean, cited, number, text):
    kinds = {record["kind"] for record in cited}
    flags = [record["flags"] for record in cited]
    by_count = {record["title"]: record["value"] for record in cited if record["kind"] == "count"}
    passed = any(flag.get("ci") is True for flag in flags) or bool(by_count.get("verified_tests"))
    issue = "issue" in kinds or any(by_count.get(key) for key in ("open_issues", "found_week", "fixed_week")) \
        or any(record["kind"] == "ci" and record["flags"].get("ci") is False for record in cited)
    plan = bool(kinds & {"planned", "approved"}) or bool(by_count.get("planned")) or bool(by_count.get("waiting_ci"))
    waiting_merge = any(record["kind"] == "merge" and record["flags"].get("ci") is False for record in cited)
    fixed = bool(by_count.get("fixed_week"))
    for at, word in enumerate(lower):
        group = ("ci" if word in STATUS_CI else "issue" if word in STATUS_ISSUE else "plan" if word in STATUS_PLAN else
                 "fixed" if word in STATUS_FIXED else None)
        if group is None:
            continue
        if any(before in NEGATORS or before.endswith("n't") for before in lower[max(0, at - 3):at]):
            return refuse("negated", 'sentence %d says "%s" after a negation; only what the records show may be said, never what is absent' % (number, word),
                          number, text)
        ok = {"ci": passed, "issue": issue, "plan": plan, "fixed": fixed}[group]
        if not ok:
            need = {"ci": "a cited item that passed a full test run", "issue": "a cited known problem", "plan": "a cited planned or approved item",
                    "fixed": "n:fixed_week above 0"}[group]
            return refuse("status", 'sentence %d says "%s", which needs %s' % (number, word, need), number, text)
    joined = " ".join(lower)
    for phrase in ("not yet", "after the last"):
        if phrase in joined and not waiting_merge:
            return refuse("status", 'sentence %d says "%s", which needs a cited change not yet through a full test run' % (number, phrase), number, text)
    return None


def validate_section(pack, sentences, known=()):
    """None when every sentence of a section's paragraph passes, else the first refusal."""
    if not isinstance(sentences, list) or not SENTENCES[0] <= len(sentences) <= SENTENCES[1]:
        return refuse("shape", "a paragraph is %d to %d sentences, not %s" % (SENTENCES[0], SENTENCES[1], len(sentences) if isinstance(sentences, list) else "that"),
                      0, "")
    for at, sentence in enumerate(sentences, 1):
        if not isinstance(sentence, dict):
            return refuse("shape", "sentence %d must be {text, cites}" % at, at, "")
        problem = validate_sentence(pack, sentence.get("text"), sentence.get("cites"), at, known)
        if problem:
            return problem
    return None


# ---- the store -----------------------------------------------------------------------------------------------------------------------
def store_dir(repo=None, override=None):
    if override:
        return override
    inbox = collect.inbox_path(repo or collect.ROOT)
    return os.path.join(os.path.dirname(inbox), STORE_NAME) if inbox else None


def atomic_write(path, text):
    """Write through a temp file and an atomic rename, the 3 older versions rotated beside it first: a crash at any step leaves the old
    file whole."""
    temp = "%s.tmp%d" % (path, os.getpid())
    try:
        with open(temp, "w", encoding="utf-8") as handle:
            handle.write(text)
        if os.path.exists(path):
            for index in range(KEEP_VERSIONS, 1, -1):
                older = "%s.%d" % (path, index - 1)
                if os.path.exists(older):
                    os.replace(older, "%s.%d" % (path, index))
            shutil.copy2(path, path + ".1")
        os.replace(temp, path)
    finally:
        if os.path.exists(temp):
            os.remove(temp)


def write_plain(path, text):
    """An atomic write with no version kept (the refusal log)."""
    temp = "%s.tmp%d" % (path, os.getpid())
    try:
        with open(temp, "w", encoding="utf-8") as handle:
            handle.write(text)
        os.replace(temp, path)
    finally:
        if os.path.exists(temp):
            os.remove(temp)


def read_stored(folder, sid):
    try:
        with open(os.path.join(folder, "%s.json" % sid), encoding="utf-8") as handle:
            data = json.load(handle)
        return data if isinstance(data, dict) else None
    except (OSError, ValueError):
        return None


def log_refusal(folder, sid, problem, now=None):
    """One line in refusals.jsonl, the file kept to its last MAX_REFUSALS lines."""
    os.makedirs(folder, exist_ok=True)
    path = os.path.join(folder, REFUSALS)
    line = json.dumps({"time": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(time.time() if now is None else now)), "section": sid,
                       "rule": problem["rule"], "sentence": problem.get("sentence") or "", "reason": problem["reason"]}, ensure_ascii=False)
    try:
        with open(path, encoding="utf-8") as handle:
            lines = handle.read().splitlines()
    except OSError:
        lines = []
    lines.append(line)
    write_plain(path, "\n".join(lines[-MAX_REFUSALS:]) + "\n")


def writer_model(agent, repo=None, projects=None):
    """The model an agent's own transcript says it ran on, or None. Never taken from the batch file."""
    folders = collect.project_dirs(repo or collect.ROOT) if projects is None else collect.as_dirs(projects)
    path = collect.find_agent_transcript(folders, agent)
    if not path:
        return None
    return collect.read_transcript(path).get("model")


def cited_values(pack, sentences):
    index = index_of(pack)
    out = {}
    for sentence in sentences:
        for cite in sentence["cites"]:
            record = index[cite]
            out[cite] = {"title": record["title"], "date": record["date"], "flags": record["flags"]} if record["kind"] != "count" else \
                {"value": record["value"], "date": record["date"]}   # the flags: the page tells a cited change's status moved
    return out


def store_batch(batch, agent, packs, folder, known=(), repo=None, projects=None, now=None):
    """Check each section of a batch and keep the ones that pass: (written ids, refusals [(id, problem)]). A refusal writes only a line in
    refusals.jsonl; the section's older paragraph stays."""
    stamp = time.time() if now is None else now
    model = writer_model(agent, repo, projects)
    sections_in = batch.get("sections") if isinstance(batch, dict) else None
    if not model:
        problem = refuse("writer", "no record of who wrote it: agent %s has no transcript naming a model" % agent, 0, "")
        log_refusal(folder, None, problem, stamp)
        return [], [(None, problem)]
    if not isinstance(sections_in, list):
        problem = refuse("shape", "the batch must be {sections: [{section, sentences: [{text, cites}]}]}", 0, "")
        log_refusal(folder, None, problem, stamp)
        return [], [(None, problem)]
    written, refused = [], []
    for each in sections_in:
        sid = each.get("section") if isinstance(each, dict) else None
        pack = packs.get(sid) if isinstance(sid, str) else None
        if pack is None:
            problem = refuse("section", "no section %r in the records" % (sid,), 0, "")
        else:
            problem = validate_section(pack, each.get("sentences"), known)
        if problem:
            log_refusal(folder, sid if isinstance(sid, str) else None, problem, stamp)
            refused.append((sid, problem))
            continue
        sentences = [{"text": sentence["text"].strip(), "cites": list(dict.fromkeys(sentence["cites"]))} for sentence in each["sentences"]]
        record = {"section": sid, "sentences": sentences, "cited_values": cited_values(pack, sentences), "model": model,
                  "written_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(stamp)), "data_sha": pack["data_sha"],
                  "newest_merge_title": pack["newest_merge"], "evidence_rev": pack["evidence_rev"], "pack_hash": pack["pack_hash"]}
        os.makedirs(folder, exist_ok=True)
        atomic_write(os.path.join(folder, "%s.json" % sid), json.dumps(record, indent=1, ensure_ascii=False) + "\n")
        written.append(sid)
    return written, refused


def due_sections(packs, folder):
    """[(id, why)] for the sections whose evidence differs from what their stored paragraph was written from, or that have none."""
    out = []
    for sid, pack in packs.items():
        stored = read_stored(folder, sid)
        if stored is None:
            out.append((sid, "no paragraph yet"))
        elif stored.get("evidence_rev") != pack["evidence_rev"]:
            out.append((sid, "its records changed after the paragraph was written"))
    return out


def check_stored(packs, folder, known=()):
    """[(id, status, reason)] for every stored paragraph: 'ok', 'out of date' (still true but written from older records) or 'refused'
    (it fails the validator now, e.g. a record it cites is gone)."""
    out = []
    for sid, pack in packs.items():
        stored = read_stored(folder, sid)
        if stored is None:
            continue
        problem = validate_section(pack, stored.get("sentences"), known)
        if problem:
            out.append((sid, "refused", problem["reason"]))
        elif stored.get("evidence_rev") != pack["evidence_rev"]:
            out.append((sid, "out of date", "its records changed after it was written"))
        else:
            out.append((sid, "ok", ""))
    return out


def refusal_counts(folder, days=REFUSAL_DAYS, now=None):
    """{rule: count} of the refusals of the last `days` days."""
    cutoff = (time.time() if now is None else now) - days * 86400
    found = {}
    try:
        with open(os.path.join(folder, REFUSALS), encoding="utf-8") as handle:
            lines = handle.read().splitlines()
    except OSError:
        return found
    for text in lines:
        try:
            row = json.loads(text)
        except ValueError:
            continue
        stamp = words.parse_time(row.get("time")) if isinstance(row, dict) else None
        if stamp is not None and stamp >= cutoff:
            found[row.get("rule")] = found.get(row.get("rule"), 0) + 1
    return found


# ---- the command line ----------------------------------------------------------------------------------------------------------------
def load_snapshot(path=None, timeout=None):
    """The whole snapshot: from a saved file, else collected now. With a timeout, None when it is not ready in time (the collector runs on
    in a daemon thread that ends with the process)."""
    if path:
        with open(path, encoding="utf-8") as handle:
            return json.load(handle)
    if timeout is None:
        return collect.snapshot()
    box = []
    worker = threading.Thread(target=lambda: box.append(collect.snapshot()), daemon=True)
    worker.start()
    worker.join(timeout)
    return box[0] if box else None


def split_parts(packs, limit=PART_TOKENS):
    """The packs as parts of at most `limit` tokens each (3 bytes a token, a rough upper count)."""
    parts, current, used = [], [], 0
    for pack in packs:
        cost = size_of(pack) // BYTES_PER_TOKEN + 1
        if current and used + cost > limit:
            parts.append(current)
            current, used = [], 0
        current.append(pack)
        used += cost
    return parts + ([current] if current else [])


def need_packs(args):
    smap = sections.load_map()
    snap = load_snapshot(args.snapshot)
    if not (snap or {}).get("sections", {}).get("ok"):
        print("The sections could not be read (%s)" % ((snap or {}).get("sections", {}).get("error") or "not collected"), file=sys.stderr)
        return None, None, None, None
    known = words.known_slugs(snap["sections"])
    return snap, smap, build_packs(snap, smap, None, known), known


def cmd_pack(args):
    snap, smap, packs, known = need_packs(args)
    if packs is None:
        return 1
    folder = store_dir(collect.ROOT, args.store)
    if args.section:
        if args.section not in packs:
            print("No section is called %r. The sections: %s" % (args.section, ", ".join(packs)), file=sys.stderr)
            return 2
        chosen = [packs[args.section]]
    elif args.due:
        wanted = {sid for sid, _why in due_sections(packs, folder)}
        chosen = [pack for sid, pack in packs.items() if sid in wanted]
    else:
        chosen = list(packs.values())
    parts = split_parts(chosen) or [[]]
    part = args.part or 1
    if not 1 <= part <= len(parts):
        print("There are %d parts; --part N takes 1 to %d" % (len(parts), len(parts)), file=sys.stderr)
        return 2
    out = {"as_of": next(iter(packs.values()))["as_of"] if packs else None, "part": part, "parts": len(parts), "rules": RULES,
           "batch_format": {"sections": [{"section": "ID", "sentences": [{"text": "one sentence", "cites": ["an id from the pack"]}]}]},
           "packs": parts[part - 1]}
    text = json.dumps(out, indent=1, ensure_ascii=False)
    if args.out:
        with open(args.out, "w", encoding="utf-8") as handle:
            handle.write(text + "\n")
        print("wrote %s (part %d of %d, %d sections)" % (args.out, part, len(parts), len(parts[part - 1])))
    else:
        print(text)
    if len(parts) > 1 and not args.part:
        print("this is part 1 of %d: use --part N for the others" % len(parts), file=sys.stderr)
    return 0


def cmd_due(args):
    smap = sections.load_map()
    snap = load_snapshot(args.snapshot, None if args.snapshot else args.timeout)
    if snap is None or not (snap.get("sections") or {}).get("ok"):
        return 0   # too slow or unreadable: print nothing, say nothing (a status line must not fail)
    packs = build_packs(snap, smap, None, words.known_slugs(snap["sections"]))
    due = due_sections(packs, store_dir(collect.ROOT, args.store))
    if args.count:
        print(len(due))
    else:
        for sid, why in due:
            print("%s: %s" % (packs[sid]["label"], why))
    return 0


def cmd_store(args):
    try:
        if os.path.getsize(args.batch) > MAX_BATCH_BYTES:
            print("The batch file is over %d bytes" % MAX_BATCH_BYTES, file=sys.stderr)
            return 2
        with open(args.batch, encoding="utf-8") as handle:
            batch = json.load(handle)
    except (OSError, ValueError) as error:
        print("The batch could not be read: %s" % error, file=sys.stderr)
        return 2
    snap, smap, packs, known = need_packs(args)
    if packs is None:
        return 1
    folder = store_dir(collect.ROOT, args.store)
    written, refused = store_batch(batch, args.agent, packs, folder, known)
    for sid in written:
        print("kept %s" % packs[sid]["label"])
    for sid, problem in refused:
        print("refused %s: %s" % (sid or "the batch", problem["reason"]), file=sys.stderr)
    return 1 if refused else 0


def cmd_check(args):
    snap, smap, packs, known = need_packs(args)
    if packs is None:
        return 1
    found = check_stored(packs, store_dir(collect.ROOT, args.store), known)
    for sid, status, why in found:
        print("%s: %s%s" % (packs[sid]["label"], status, " (%s)" % why if why else ""))
    if not found:
        print("No paragraph is stored yet.")
    return 1 if any(status == "refused" for _sid, status, _why in found) else 0


def cmd_refusals(args):
    folder = store_dir(collect.ROOT, args.store)
    counts = refusal_counts(folder)
    if args.by_rule:
        for rule, number in sorted(counts.items(), key=lambda pair: (-pair[1], str(pair[0]))):
            print("%s: %d" % (rule, number))
        if not counts:
            print("No refusal in the last %d days." % REFUSAL_DAYS)
        return 0
    try:
        with open(os.path.join(folder, REFUSALS), encoding="utf-8") as handle:
            print(handle.read(), end="")
    except OSError:
        print("No refusal is logged.")
    return 0


def main(argv=None):
    parser = argparse.ArgumentParser(description="Evidence packs, the store and the validator of Mission Control's section paragraphs.")
    parser.add_argument("--snapshot", metavar="FILE", help="read a snapshot saved with collect.py --json instead of collecting one")
    parser.add_argument("--store", metavar="DIR", help="the store folder (default: beside the inbox, in the git common dir)")
    sub = parser.add_subparsers(dest="command", required=True)
    pack = sub.add_parser("pack", help="print the evidence packs")
    pack.add_argument("--due", action="store_true", help="only the sections whose records changed since their paragraph")
    pack.add_argument("--section", metavar="ID")
    pack.add_argument("--out", metavar="FILE")
    pack.add_argument("--part", type=int, metavar="N", help="one part of an answer too big for one read")
    due = sub.add_parser("due", help="list the sections that need a new paragraph")
    due.add_argument("--count", action="store_true")
    due.add_argument("--timeout", type=float, default=TIMEOUT, help="seconds to wait for the snapshot (default %g); a timeout prints nothing" % TIMEOUT)
    store = sub.add_parser("store", help="check and keep a batch of paragraphs")
    store.add_argument("--batch", required=True, metavar="FILE")
    store.add_argument("--agent", required=True, metavar="ID", help="the writing agent's id: its model is read from its transcript")
    sub.add_parser("check", help="check every stored paragraph again")
    refusals = sub.add_parser("refusals", help="print the refusal log")
    refusals.add_argument("--by-rule", action="store_true", help="count the last 30 days' refusals for each rule")
    args = parser.parse_args(argv)
    return {"pack": cmd_pack, "due": cmd_due, "store": cmd_store, "check": cmd_check, "refusals": cmd_refusals}[args.command](args)


if __name__ == "__main__":
    sys.exit(main())
