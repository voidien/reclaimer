#!/usr/bin/env python3
"""Folds docs/progress/*.md into PROGRESS.md and deletes them: python3 tools/progress_fold.py (no arguments; -h prints this)

python3 tools/progress_fold.py --check NOTE... reads the notes named as the fold will, and folds nothing: tools/ship.sh runs it on
the notes a branch adds or changes, so a heading the fold would refuse stops the ship, not a fold hours or days later (the owner,
2026-11-19, n1119o-notes-at-ship).

An idea may end with "(section: ID)", the Mission Control section it belongs to (an id or alias of tools/mission/sections.json, read from
origin/main, the file on disk the fallback; n1204q-da-fold-idea-section-1). --check refuses an unknown one only in a note the branch
adds (committed or not, since it left origin/main); in any other note, and at the fold, it only warns, so the
session-end fold never stops on an old note. --prune-ideas moves an idea word for word, so the tag goes with it to the approved list.
--check also refuses, in a note the branch adds, an idea with no short id (n1201c-idea-needs-id): "- (n1210x-slug) ..." or the id
bare or in backticks first, as idea_id() reads it; one with none can leave "Ideas for the owner" only by hand. In any other note it
only warns. So is a "Decisions pending" bullet that names no row id (n1210n-idea-pending-bullet-ids): "- (n1210x-da-slug) ...", the
row it went on, or the fold can't move it out once that row is answered.

python3 tools/progress_fold.py --move-answered [ANSWERS_DIR] folds nothing: it moves out of "Decisions pending (for the owner)"
each bullet whose row ids are all answered, or that starts by saying it was answered ("- Answered ...", "- (ROW) Answered ..."), word for word, to the top of docs/history/decisions-pending-answered.md under a dated
heading, and prints what it moved (the owner, 2026-11-30, n1201a-n-pending-move). The answers are the ids leading the lines of
docs/history/running-decisions-answered.md, always, and, given ANSWERS_DIR, the Running page's answers as `export_answers` saves them
(the answers-export mod; one ID.json per answered row, collection `answers`). A row id is a page's (`n1128d-da-x`,
`t1123b-y`); a bullet with none stays, and so does one that names any row not answered. Lines between the bullets that are not
bullets ("Known issues: none.", "Mods row: ...") go too; the paragraph before the first bullet, the list's own intro, stays. Every
fold does the same move after folding, so the list cannot drift from the answers again: from the archive alone, or with the page's
answers too given --answers ANSWERS_DIR (python3 tools/progress_fold.py --answers ANSWERS_DIR folds, reading the folder as
--move-answered does). The page keeps its answers from 2026-12-02 on, not the archive, so a waiting note's bullet answered there
counts as open without it (n1203s-da-fold-reads-page-answers). tools/ship.sh passes $VR_PAGE_ANSWERS, when it names a folder, as
--answers to its --near-cap and to the fold of SHIP_FOLD=1.

python3 tools/progress_fold.py --prune-ideas [ANSWERS_DIR] [--built FILE] folds nothing: it moves out of "Ideas for the owner" each
idea whose short id (its leading bracket, or the id it starts with) the owner has answered, word for word with a line under it
giving the answer (the owner, 2026-11-30, n1201a-n-ideas-prune; the list's rule: an entry leaves once answered or built). The
answers are read as --move-answered reads them. Build it goes to the end of docs/approved-ideas.md's "## Build it" under a heading
of the day, unless the id is on that list already or a commit message names it (then it is built); Later goes to "## Later", under
the topic heading its bold title fits (Debug tools, Tests and CI and so on), else under a heading of the day; No, built, already
listed and other answers (Keep, Leave it) go to the top of docs/history/ideas-answered-and-built.md. A note with no pick, an open
row and an idea with no id stay. FILE names ideas a person has checked are built, one a line, "START<TAB>WHY": the start of the
idea's first line after "- " (it must start exactly one idea, or nothing moves) and why; `python3 tools/ideas_built.py` lists
the candidates. It prints what went where.

The fold works out first, in memory, the sizes it would leave PROGRESS.md's two lists at (after the move of answered bullets below),
and refuses, writing and deleting nothing, when either would be over its cap in ContextSizeTest (IDEAS_MOST, PENDING_MOST), naming
the list, its size and cap, and what to run to make room (--move-answered or --prune-ideas; --answers counts the page's answers in
that plan too, so the waiting notes' answered bullets do not count against the cap; --archive-ideas and --archive-pending,
below, move the oldest out by age): until then the fold wrote it and the failure
showed only at a later verify (the owner, 2026-12-03, n1203s-i-fold-refuses). The caps are read from
src/test/java/com/voidreclaimer/ContextSizeTest.java, the one place they are written, and a cap not found there is refused. python3
tools/progress_fold.py --sizes [--answers ANSWERS_DIR] writes nothing and prints, a line each, the two lists' sizes now and after
the fold of the notes in docs/progress (with the page's answers, as the fold given the same folder), and CLAUDE.md's and
HANDOFF.md's, each with its cap ("PART: N now, M after the fold of K note(s); cap C (CONSTANT), L left" or "L OVER"); it exits 1
when the fold would refuse, 2 when the caps or a note can't be read, else 0. Sizes are counted as Java counts them, in UTF-16 units.
python3 tools/progress_fold.py --room prints the same in a line or two, for tools/stretch-status.sh: the characters left under each
cap ContextSizeTest checks (CLAUDE.md, HANDOFF.md, the tightest area CLAUDE.md under src/ against AREA_MOST, and the two lists after
the fold), each marked LOW under 3% left or OVER past its cap, and a second line only when one is (the owner, 2026-12-03,
n1203s-i-cap-headroom: four capped texts were within 2.2% of their caps and nothing showed it until a verify failed). It exits 1
when a part is over its cap, 2 when it can't count, else 0.

python3 tools/progress_fold.py --archive-ideas [YYYY-MM-DD] folds nothing: it moves the ideas at the top of "Ideas for the owner"
dated before that day (three weeks before today without one), word for word with the lines between them, to
docs/history/ideas-FIRST-to-LAST.md, and leaves a line naming that file under the list's intro (the owner, 2026-12-10,
n1210s-q-ideas-cap: the list was at 133,924 of its 140,000 characters, and most of its ideas name no row an answer could prune).
An idea's day is that of the page row id it starts with, else the earliest day written in it; the list is in the order its ideas
were folded, so one with no day goes with the ideas above it, and the move stops at the first idea dated on or after the day.

python3 tools/progress_fold.py --archive-pending [YYYY-MM-DD] does the same for "Decisions pending (for the owner)" (the owner,
2026-12-18, n1218h-q-pending-archive: about 170 of its bullets named no row, or a row never answered, so --move-answered could
never move them): the bullets at its top dated before that day (three weeks before today without one) go word for word, with the
lines between them, to docs/history/decisions-pending-FIRST-to-LAST.md, and a line naming that file goes under the list's intro.
A bullet's day is that of the first dated page row id it names anywhere in it (n1210x-...: 12-10), else the earliest day written
in it; one with neither goes with the bullets above it, or at the top, with none above, takes the day of the first dated
bullet below it (the list's first ten bullets were written before bullets named their rows; ideas instead stop there). Its
row may still be open on the Running page, which is where open questions live. The fold's refusal over the cap, --sizes and
--near-cap name it beside --move-answered.

python3 tools/progress_fold.py --near-cap [NOTE...] [--answers ANSWERS_DIR] writes nothing and prints a warning line for each of the
two lists the fold of the notes in docs/progress would leave within NEAR_CAP (1,000) characters of its cap or over it, naming its
size after the fold, the cap, the characters the NOTEs (a branch's own notes) add to it, and what clears it (--move-answered or
--archive-pending, --prune-ideas or --archive-ideas): tools/ship.sh runs it on the branch's notes and shows the line, never stopping (the owner, 2026-12-03,
n1203s-i-ship-pending-warn: the notes waiting had already put "Decisions pending" about 13,600 characters over its cap, and the cap
showed only at the fold). It prints nothing and exits 0 when both lists have more room, exits 1 after a warning, and 2 with a line
when it can't count.

Every fold also moves the entries older than two weeks (by the date in each entry's heading; a "## Known issues" with none goes
with the entry before it) word for word to docs/history/progress-FIRST-to-LAST.md, and adds a line naming the file under
"## Archived entries", the section before the first entry (the owner, 2026-11-30, n1201a-n-progress-growth). python3
tools/progress_fold.py --archive-before YYYY-MM-DD does that move alone, folding nothing, for the entries dated before that day.

Each PR writes its entry to its own docs/progress/<slug>.md, so two PRs never conflict over the same spot in PROGRESS.md.
A file is one or more "## " sections. The sections "## Ideas for the owner" and "## Decisions pending (for the owner)" add
their bullets to those sections of PROGRESS.md, less a bare "- None.", "None." or "- None new." (and a fold drops any
such line already in the list); every other section goes in before "## Phases".
Files fold in name order. A list written as a lower heading ("### Ideas for the owner") is refused, naming the file, before anything
is folded or deleted: under "###" its bullets would stay inside the entry.

A line "Closes: <id>" (or "- Closes: <id>, <id>") in a note's entry takes out of "Ideas for the owner" each idea whose first line
carries that short id in brackets, as "- (n1116z-batch-fuzz) ..." or "(i113, i150)", or starts with it bare or in backticks
("- `n1120z-x` ..." or "- n1117k-x: ..."), and puts it word for word under the Closes
line, so nothing is lost (the owner, 2026-11-16, p1116-idea-closes). An id no idea carries is said on stderr, and the line stays.
Every note's ideas are added before any Closes line is read, so a note may close an idea that another note of the same fold
brings, whichever folds first by name, or its own (the owner, 2026-11-23, n1123c-fold-ideas-before-closes).

The same Closes ids strike the approved list: an open line of docs/approved-ideas.md whose leading bracket carries the id, as
"- (n1123l-bucket-no-room) ..." or "- (i113, i150) ...", or that starts with the bare id, as "- n1205f-idea-x: ..." or "- `n1130c-x` ...", becomes "- ~~(id) ...~~ **Built (<date>, `<slug>`).**", with the date
from the note's heading ("## ... (2026-11-23, slug)", else today's) and the note's file name less ".md". A line already struck
stays, an id with no line there is nothing to say (most ids close an idea, not an approved line), and the fold prints what it
struck (the owner, 2026-11-23, n1123n-fold-strikes-approved: twelve built lines had still read as work to do).

A note's "Seen to fail" or "Reviewer" paragraph written inside one of the two lists (often after them, at the note's end) goes to
the end of the note's own entry instead, as it reports on the PR rather than asking anything (the owner, 2026-11-16,
p1116-fold-review-notes). Such a paragraph starts with a label, bare, bold or as a bullet: "Seen to fail", "Faults caught",
"Faults seen to fail", "Faults (", "Reviewer" or "Review (" (not "The reviewer asked ...", which is an idea). A bullet takes its
lines up to the next bullet or blank line; a bare label line takes everything up to the next blank line. A note with no entry
keeps the paragraph where it was, said on stderr. So does a paragraph in a list that is not a bullet (one at the list's start or after
a blank line, neither a bullet nor indented, or a "Known issues:" or "Mods row:" line anywhere, as "Known issues: none." written
after the lists): it is not a decision or an idea, and goes to the entry, up to the next bullet or blank line (a bare
"Known issues:" takes its bullets too; n1201a-n-fold-stray-lines).

A note's known issues each also get a line in docs/known-issues.md ending with the note's slug, its file name less ".md" (rule 6):
a file docs/known-issues/<slug>.md that tools/known_issues.py builds the list from.
The fold and --check count a note's known issues (the bullets under a "## Known issues" heading, or a bold "**Known issue:**"
label's text or bullets, or the same label written plain as a paragraph, "Known issues: ...", less "None.") and say on stderr a note with more of them than docs/known-issues.md has lines naming its
slug. They only say it, and fold or pass the note all the same (n1118c-ki-fold-feeds).
"""
import datetime
import json
import os
import json
import pathlib
import re
import subprocess
import sys

PHASES = "## Phases"
LISTS = ("## Ideas for the owner", "## Decisions pending (for the owner)")
# A note with nothing to ask says "- None." (or "None."): that says nothing in the list (owner, 2026-11-13). Nor does
# "- None new.", which 23 notes put in the lists before it was left out too (owner, 2026-11-16, `b1116-prune-lists`).
NONE = ("- None.", "- None", "None.", "None", "- None new.", "- None new", "None new.", "None new")
CLOSES = re.compile(r"^(\s*)(?:- )?Closes:\s*(.+?)\s*\.?$")
IDEAS = LISTS[0]
# A paragraph that reports on the PR, not an idea or a decision: the fold moves it from a list into the note's entry
# (p1116-fold-review-notes). "Faults (" and "Review (" need their bracket, so "Faults in X could..." stays an idea.
REPORT = re.compile(r"^(- )?(\*\*)?(Seen to fail|Faults caught|Faults seen to fail|Faults \(|Faults\*\* \(|Reviewer\b|Review \(|"
                    r"Review\*\* \()")
# The two lists written as a lower heading ("### Ideas for the owner"): the fold would take it for a line of the entry and leave
# its bullets there, not in PROGRESS.md's two lists at the top (found 2026-11-17 in eight notes; `progress-fold-guard`).
LOWER_LIST = re.compile(r"^#{3,}\s+(Ideas for the owner|Decisions pending)\b", re.IGNORECASE)
# A note's known issues (unread()): the bullets under a "## Known issues" heading (any level from 2 to 4), or a bold label
# "**Known issue:** ..." or "**Known issues.**", as a bullet or a paragraph, with the bullets under it (n1118c-ki-fold-feeds).
KI_HEADING = re.compile(r"^#{2,4}\s+Known issues?\s*[.:]?\s*$", re.IGNORECASE)
KI_LABEL = re.compile(r"^(\s*)(- )?\*\*Known issues?(?:\s*\([^)]*\))?\s*[.:]?\s*\*\*\s*[.:]?\s*(.*)$", re.IGNORECASE)
# The same label written plain, as a paragraph of its own: "Known issues: it drifts." or "Known issues:" with bullets under it
# (n1201a-n-fold-stray-lines: 19 such lines were never counted). Not as a bullet ("- Known issue: ..."), which is a mention,
# and not "Known issue closed: ..." or "Known issue since ...", which report one gone. Its groups line up with KI_LABEL's.
KI_PLAIN = re.compile(r"^()()Known issues?(?:\s*\([^)]*\))?\s*[:.]\s*(.*)$")
NOT_AN_ISSUE = re.compile(r"^(- )?(\*\*)?none\b", re.IGNORECASE)
# A line that is not a bullet has no place in the two lists (n1201a-n-fold-stray-lines): "Known issues: none." and "Mods row: ID"
# written after a note's lists were folded into "Decisions pending" as if they were decisions. The fold moves such a paragraph to
# the note's entry, as it does a report. These two labels are taken even straight under a bullet, where another line would be
# that bullet's own.
STRAY_LABEL = re.compile(r"^(Known issues?(?:\s*\([^)]*\))?\s*[:.]|Mods row:)")
BULLETS = ("- ", "* ")
# A fill-in-later placeholder a note was written with before its results were in: a note that still holds one is refused, by the
# fold and so by tools/ship.sh's --check, so none lands on main or is copied into PROGRESS.md (the owner's n1129j-ship-refuses-placeholders).
# The result and pending forms (faults, review, client) are the ones the stretch of 2026-11-29 to 30 wrote and grepped for by hand
# (n1130m-fold-result-placeholders).
PLACEHOLDER = re.compile(r"\b(RESULTS_LINE|FAULTS_LINE|CLIENT_LINE|FAULTS_RESULT|REVIEW_RESULT|CLIENT_PENDING)\b|\bto run before the ship\b",
                         re.IGNORECASE)


def sections(text):
    """Splits a fragment into (heading, body lines) pairs; text before the first heading is an error."""
    found = []
    for line in text.strip().splitlines():
        held = PLACEHOLDER.search(line)
        if held:
            raise ValueError(f"\"{line.strip()[:70]}\" still holds a fill-in-later placeholder (\"{held.group(0)}\"): write in what was found "
                             "(the results, the fault checks, the client look) before the note lands")
        if LOWER_LIST.match(line):
            raise ValueError(f"\"{line.strip()}\" is a list under a lower heading: the two lists are \"## \" sections, and under \"###\" "
                             "their bullets would stay inside the entry, not go to the lists at the top of PROGRESS.md")
        if line.startswith("## "):
            found.append((line.strip(), []))
        elif found:
            found[-1][1].append(line)
        elif line.strip():
            raise ValueError(f"text before the first '## ' heading: {line[:60]}")
    return found


def add_to_list(lines, heading, bullets):
    """Puts bullets at the end of the named section, before the blank line that closes it, and drops the section's bare
    "None." lines, which earlier folds let in."""
    start = lines.index(heading)
    end = start + 1
    while end < len(lines) and not lines[end].startswith("## "):
        end += 1
    kept = [line for line in lines[start + 1:end] if line.strip() not in NONE]
    lines[start + 1:end] = kept
    end = start + 1 + len(kept)
    while lines[end - 1].strip() == "":
        end -= 1
    lines[end:end] = bullets


def take_idea(lines, ident):
    """Takes the idea carrying (ident) out of the Ideas list, with the lines that carry it on; returns them, or [] if none."""
    start = lines.index(IDEAS)
    tag = re.compile(r"\((?:[^()]*,\s*)?" + re.escape(ident) + r"(?:\s*,[^()]*)?\)")
    # Some older ideas start with their id bare or in backticks ("- `n1120z-walker-overlay` (the reviewer's): ..."): those close too.
    lead = re.compile(r"- `?" + re.escape(ident) + r"`?(?=[\s:]|$)")
    at = start + 1
    while at < len(lines) and not lines[at].startswith("## "):
        if lines[at].startswith("- ") and (tag.search(lines[at]) or lead.match(lines[at])):
            end = at + 1
            while end < len(lines) and lines[end].strip() and not lines[end].startswith(("- ", "## ")):
                end += 1
            taken = lines[at:end]
            del lines[at:end]
            return taken
        at += 1
    return []


def close_ideas(lines, body, warn):
    """Each Closes line in an entry's body gets the ideas it names put under it, taken out of the Ideas list."""
    out = []
    for line in body:
        out.append(line)
        m = CLOSES.match(line)
        if not m:
            continue
        for ident in (part.strip().strip("`") for part in m.group(2).split(",")):
            taken = take_idea(lines, ident) if ident else []
            if not taken:
                warn(f"progress_fold: no idea carries ({ident}) in \"{IDEAS[3:]}\"; its Closes line stays as it is")
                continue
            out.append(f"{m.group(1)}  - Closed idea, word for word: {taken[0][2:]}")
            out.extend(f"{m.group(1)}  {extra}" for extra in taken[1:])
    return out


def stray(body, at):
    """Whether body[at] starts a paragraph that is not a bullet: a line at the section's start or after a blank line that is
    neither a bullet nor indented (an indented line goes on the bullet above), or a "Known issues" or "Mods row" label anywhere.
    A bare "None." is not one: the fold drops it."""
    line = body[at]
    if not line.strip() or line.strip() in NONE or line.startswith(BULLETS) or line[:1] in (" ", "\t"):
        return False
    return bool(STRAY_LABEL.match(line)) or at == 0 or not body[at - 1].strip()


def take_reports(body):
    """Splits a list section's lines into (the lines that stay, the paragraphs taken out of it): the report paragraphs, and the
    paragraphs that are not bullets (stray())."""
    kept, taken = [], []
    at = 0
    while at < len(body):
        line = body[at]
        report = REPORT.match(line)
        if not report and not stray(body, at):
            kept.append(line)
            at += 1
            continue
        end = at + 1
        if report:
            bullet = line.startswith("- ")
            while end < len(body) and body[end].strip() and not (bullet and body[end].startswith("- ")):
                end += 1
        else:
            # A paragraph stops at the next bullet, which is the list's again, unless it is a bare "Known issues:" whose bullets
            # are the issues.
            plain = KI_PLAIN.match(line)
            issues_under = bool(plain) and not plain.group(3).strip()
            while end < len(body) and body[end].strip() and (issues_under or not body[end].startswith(BULLETS)):
                end += 1
            # A paragraph is set apart from what was taken before it by a blank line, as it was in the note.
            if taken:
                taken.append("")
        taken.extend(body[at:end])
        at = end
        # One blank line where the paragraph was, not two.
        if kept and not kept[-1].strip() and at < len(body) and not body[at].strip():
            at += 1
    return kept, taken


def move_reports(found, warn):
    """Moves each list section's report paragraphs, and its paragraphs that are not bullets, to the end of the fragment's first
    entry, if it has one."""
    entry = next((body for heading, body in found if heading not in LISTS), None)
    for heading, body in found:
        if heading not in LISTS:
            continue
        kept, taken = take_reports(body)
        if not taken:
            continue
        if entry is None:
            warn(f"progress_fold: a \"{taken[0].strip()[:40]}\" paragraph in \"{heading[3:]}\" has no entry to go to; it stays in the list")
            continue
        body[:] = kept
        while entry and not entry[-1].strip():
            entry.pop()
        entry.append("")
        entry.extend(taken)


def fold(progress, fragments, warn=lambda message: print(message, file=sys.stderr)):
    """Returns PROGRESS.md's text with every fragment's text folded in."""
    lines = progress.splitlines()
    entries = []
    # Every note's two lists go in first, and only then is a Closes line read: an idea and the note that closes it may
    # come in the same fold, in either order by name (the owner, 2026-11-23, n1123c-fold-ideas-before-closes).
    for fragment in fragments:
        found = sections(fragment)
        move_reports(found, warn)
        for heading, body in found:
            while body and not body[-1].strip():
                body.pop()
            while body and not body[0].strip():
                body.pop(0)
            if heading in LISTS:
                body = [line for line in body if line.strip() not in NONE]
                if body:
                    add_to_list(lines, heading, body)
            else:
                entries.append((heading, body))
    for heading, body in entries:
        body = close_ideas(lines, body, warn)
        at = lines.index(PHASES)
        lines[at:at] = [heading, *body, ""]
    return "\n".join(lines) + "\n"


def closings(text):
    """The ids a note's entries close: each id on a Closes line outside the two lists, in order."""
    found = []
    for heading, body in sections(text):
        if heading in LISTS:
            continue
        for line in body:
            m = CLOSES.match(line)
            if m:
                found.extend(ident for ident in (part.strip().strip("`") for part in m.group(2).split(",")) if ident)
    return found


def note_date(text):
    """The date in a note's first entry heading, as "## A thing (2026-11-23, slug)" gives it, or None."""
    for heading, _ in sections(text):
        if heading not in LISTS:
            m = re.search(r"\((\d{4}-\d{2}-\d{2})\b[^()]*\)\s*$", heading)
            return m.group(1) if m else None
    return None


def strike(approved, built):
    """Strikes in the approved list's text each open line whose leading bracket carries an id of built (or that starts with the bare id), a list of (id, date,
    slug): returns (the new text, the ids struck). A line already struck, or one that only names the id further on, stays."""
    lines = approved.splitlines()
    struck = []
    for ident, date, slug in built:
        # "- (id) ...", "- (a, id) ...", or the bare "- id: ..." and "- `id` ..." of ideas moved word for word (wrap-1213a-late).
        lead = re.compile(r"- (?:\((?:[^()]*,\s*)?" + re.escape(ident) + r"(?:\s*,[^()]*)?\)|`?" + re.escape(ident) + r"`?(?=[\s:]))")
        for at, line in enumerate(lines):
            if lead.match(line):
                lines[at] = f"- ~~{line[2:].rstrip()}~~ **Built ({date}, `{slug}`).**"
                struck.append(ident)
    return "\n".join(lines) + ("\n" if approved.endswith("\n") else ""), struck


def known_issues(text):
    """The known issues a note lists, the first line of each: each bullet under a Known issues heading (or its one paragraph
    if it has no bullets), and each bold Known issue label, whose bullets count one each, else its own text counts one.
    "None." and "- None ..." are not issues."""
    lines = text.splitlines()
    found = []
    at = 0
    while at < len(lines):
        line = lines[at]
        if KI_HEADING.match(line):
            end = at + 1
            while end < len(lines) and not lines[end].startswith("#"):
                end += 1
            body = [entry for entry in lines[at + 1:end] if entry.strip()]
            bullets = [entry for entry in body if entry.startswith("- ")]
            found.extend(entry.strip() for entry in (bullets or body[:1]) if not NOT_AN_ISSUE.match(entry.strip()))
            at = end
            continue
        label = KI_LABEL.match(line) or KI_PLAIN.match(line)
        if label:
            indent, bullet, rest = label.group(1), label.group(2), label.group(3) or ""
            end = at + 1
            under = []
            while end < len(lines) and lines[end].strip() and not lines[end].startswith("#"):
                deeper = len(lines[end]) - len(lines[end].lstrip()) > len(indent)
                if bullet and not deeper and lines[end].lstrip().startswith("- "):
                    break
                if lines[end].lstrip().startswith("- "):
                    under.append(lines[end].strip())
                end += 1
            if under:
                found.extend(entry for entry in under if not NOT_AN_ISSUE.match(entry))
            elif rest.strip() and not NOT_AN_ISSUE.match(rest.strip()):
                found.append(line.strip())
            at = end
            continue
        at += 1
    return found


def unread(note, text):
    """A warning when the note lists more known issues than docs/known-issues.md (beside its folder) has lines naming its slug
    (rule 6, docs/progress/README.md), else None. It only warns, never refuses: the count can't tell an issue moved there in
    other words from one forgotten, and a fold or a ship stopped on a wording would cost more than the line (n1118c-ki-fold-feeds)."""
    note = pathlib.Path(note)
    listed = note.parent.parent / "known-issues.md"
    issues = known_issues(text)
    if not issues or not listed.is_file():
        return None
    slug = note.stem
    named = sum(1 for line in listed.read_text().splitlines() if slug in line)
    if named >= len(issues):
        return None
    return (f"progress_fold: {note.name} lists {len(issues)} known issue(s), and docs/known-issues.md has {named} line(s) naming "
            f"\"{slug}\": each known issue also gets a file docs/known-issues/{slug}.md ({slug}-2.md for a second), its area line, a blank "
            f"line and the issue ending with ({slug}, its date), then python3 tools/known_issues.py. First: "
            f"{issues[0][:80]}")


PENDING = LISTS[1]
# A row id of the decision pages: the machine's letter, the day, the batch letter and a slug ("n1128d-da-guard-pointer",
# "t1123b-goggles-claim"). Not a family written with a star ("n1129j-catchup-*"), which names no one row.
ROW_ID = re.compile(r"(?<![\w-])([a-z]\d{2,4}[a-z]?-[a-z0-9]+(?:-[a-z0-9]+)*)(?![\w]|-\*)")
ANSWERED_ARCHIVE = pathlib.Path("docs") / "history" / "running-decisions-answered.md"
PENDING_HISTORY = pathlib.Path("docs") / "history" / "decisions-pending-answered.md"
PENDING_HISTORY_HEAD = """# Decisions pending: answered, moved

Bullets of "Decisions pending (for the owner)" in `PROGRESS.md` whose rows the owner has answered, moved here word for word by
`tools/progress_fold.py` (the owner, 2026-11-30, n1201a-n-pending-move; the list's rule of 2026-11-13: an answered row's bullets
leave it for `docs/history/`), newest move first. So are the lines earlier folds let into the list that were not decisions
("Known issues: none.", "Mods row: ..."; n1201a-n-fold-stray-lines). The answers themselves are on the Running Decisions page
and in `running-decisions-answered.md`, and win over the text here: several bullets read the default before the answer. Grep for
a row's id.
"""


def answers(root, dump=None):
    """{row id: the owner's answer} for every answered row: from a folder of the Running page's answers as export_answers saves them
    (one ID.json per answered row, {"picks": [...], "note": "..."}), given as dump, written "**pick; pick** Note: ...", and from
    docs/history/running-decisions-answered.md, always, each line's text after its leading id ("Question: **Pick** What came of
    it."), which wins as it also says what came of the answer."""
    found = {}
    if dump is not None:
        for f in sorted(pathlib.Path(dump).glob("*.json")):
            try:
                data = json.loads(f.read_text())
            except ValueError:
                data = {}
            picks = "; ".join(data.get("picks") or [])
            note = (data.get("note") or "").strip()
            found[f.stem] = f"**{picks}**" + (f" Note: {note}" if note else "")
    archive = pathlib.Path(root) / ANSWERED_ARCHIVE
    if archive.is_file():
        found.update(re.findall(r"^- `([^`]+)` ?(.*)$", archive.read_text(), re.MULTILINE))
    return found


def answered_ids(root, dump=None):
    """The row ids the owner has answered (answers())."""
    return set(answers(root, dump))


def answer_kind(text):
    """What an answer (answers()) says to do with an idea: "built" when what came of it says Built, else by its pick, "build"
    (Build it), "later", "no", "note" (a note and no pick) or "other" (Keep, Leave it and the like: settled, nothing to build)."""
    m = re.search(r"\*\*(.*?)\*\*", text)
    pick, outcome = (m.group(1), text[m.end():]) if m else (text, "")
    if re.search(r"\bBuilt\b", outcome):
        return "built"
    pick = pick.strip().lower()
    if pick.startswith("build"):
        return "build"
    if pick.startswith("later"):
        return "later"
    if re.match(r"no\b", pick):
        return "no"
    return "other" if pick else "note"


def bullet_end(lines, at, end):
    """Where the bullet at lines[at] ends, before end: its lines up to the next bullet, heading, blank line or "Known issues" or
    "Mods row" label, and a paragraph after a blank line that is indented, which is still the bullet's."""
    stop = at + 1
    while stop < end:
        line = lines[stop]
        if line.startswith(BULLETS) or line.startswith("## ") or STRAY_LABEL.match(line):
            break
        if not line.strip():
            after = stop
            while after < end and not lines[after].strip():
                after += 1
            if after < end and lines[after][:1] in (" ", "\t"):
                stop = after
                continue
            break
        stop += 1
    return stop


# A bullet that says it was answered ("- Answered (the owner, 2026-12-03, in chat): ...", "- (n1203r-x) Answered: ..."), as notes
# wrote an answer given in chat, with or without a row id: it is no longer waiting, whatever the archive holds (2026-12-09).
SELF_ANSWERED = re.compile(r"[-*] (?:\([a-z]\d{2,4}[a-z]?-[a-z0-9-]+\) )?Answered\b")


def move_answered(lines, answered):
    """Takes out of "Decisions pending" each bullet whose row ids are all in answered (a bullet with no row id stays, unless it
    starts by saying it was answered: SELF_ANSWERED), and each
    paragraph after its first bullet that is not a bullet (stray()). Returns (the bullets taken, the other lines taken), each a
    list of line lists, word for word; lines is changed in place."""
    start = lines.index(PENDING)
    end = start + 1
    while end < len(lines) and not lines[end].startswith("## "):
        end += 1
    body = lines[start + 1:end]
    first = next((at for at, line in enumerate(body) if line.startswith(BULLETS)), len(body))
    kept, bullets, others = body[:first], [], []
    at = first
    while at < len(body):
        line = body[at]
        if line.startswith(BULLETS):
            stop = bullet_end(body, at, len(body))
            ids = ROW_ID.findall(" ".join(body[at:stop]))
            if (ids and all(ident in answered for ident in ids)) or SELF_ANSWERED.match(line):
                bullets.append(body[at:stop])
            else:
                kept.extend(body[at:stop])
            at = stop
        elif stray(body, at):
            stop = at + 1
            while stop < len(body) and body[stop].strip() and not body[stop].startswith(BULLETS):
                stop += 1
            others.append(body[at:stop])
            at = stop
        else:
            kept.append(line)
            at += 1
    if not bullets and not others:
        return [], []
    # No run of blank lines where the moved ones were.
    tidy = []
    for line in kept:
        if line.strip() or (tidy and tidy[-1].strip()):
            tidy.append(line)
    while tidy and not tidy[-1].strip():
        tidy.pop()
    lines[start + 1:end] = tidy + [""]
    return bullets, others


def keep_moved(root, bullets, others, today):
    """Puts what move_answered() took at the top of docs/history/decisions-pending-answered.md, under a heading with the day."""
    path = pathlib.Path(root) / PENDING_HISTORY
    old = path.read_text() if path.is_file() else PENDING_HISTORY_HEAD
    block = [f"## Moved {today}: {len(bullets)} bullet(s) of answered rows, {len(others)} line(s) that were not decisions", ""]
    if bullets:
        block += ["### Answered rows", ""] + [line for bullet in bullets for line in bullet] + [""]
    if others:
        block += ["### Lines that were not decisions", ""]
        for paragraph in others:
            block += paragraph + [""]
    at = old.find("\n## ")
    head, rest = (old, "") if at < 0 else (old[:at + 1], old[at + 1:])
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(head.rstrip("\n") + "\n\n" + "\n".join(block) + ("\n" + rest if rest else ""))


def move_and_say(root, target, answered, today):
    """Runs move_answered() on PROGRESS.md at target, keeps what it took, and says it. Returns how many bullets moved."""
    lines = target.read_text().splitlines()
    bullets, others = move_answered(lines, answered)
    if not bullets and not others:
        return 0
    target.write_text("\n".join(lines) + "\n")
    keep_moved(root, bullets, others, today)
    ids = sorted({ident for bullet in bullets for ident in ROW_ID.findall(" ".join(bullet))})
    print(f"moved {len(bullets)} answered bullet(s) and {len(others)} line(s) that were not decisions from \"{PENDING[3:]}\" to "
          f"{PENDING_HISTORY}" + (f"; their rows: {', '.join(ids)}" if ids else ""))
    return len(bullets)


IDEAS_HISTORY = pathlib.Path("docs") / "history" / "ideas-answered-and-built.md"
IDEAS_HISTORY_HEAD = """# Ideas for the owner: answered or built, moved

Ideas from "Ideas for the owner" in `PROGRESS.md` that the owner answered No (or Keep, Leave it and the like), that were built, or
that are on `docs/approved-ideas.md` already, moved here word for word by `python3 tools/progress_fold.py --prune-ideas` (the owner,
2026-11-30, n1201a-n-ideas-prune; the list's own rule: an entry leaves once answered or built), newest move first, each with the
answer under it. Ideas answered Build it or Later went to `docs/approved-ideas.md` instead. Older prunes:
`ideas-answered-2026-11-15.md` and `ideas-pruned-2026-11-16.md`. Grep for an idea's id or words.
"""
# A Later idea goes under the Later section's topic heading its title fits, the first that matches, if the heading is there.
LATER_TOPICS = (
    ("### Debug tools", r"`debug |\bdebug\b"),
    ("### Tests and CI", r"\bGameTests?\b|\btests?\b|\bCI\b"),
    ("### Art and Ponder", r"\bPonder\b|\btextures?\b|\bmodels?\b"),
    ("### UI and HUD", r"\bHUD\b|\btooltips?\b|\bscreens?\b|\bhint\b|\bgoggles?\b"),
    ("### Ships and stations", r"\bships?\b|\bvessels?\b|\bstations?\b|\bHelm\b|\bAnchor\b|\bdock|\bdeck\b"),
    ("### Drones and machines", r"\bdrones?\b|\bmachines?\b|\bHeater\b|\bExtractor\b|\bProspector\b|\bHarvester\b|\bDepot\b|"
                                r"\bSolar Tracker\b|\bSpinner\b"),
    ("### Workflow and tools", r"\bscripts?\b|\bcheck that\b|`tools/"),
)


def idea_id(line):
    """An idea's short id: the page row id first in its leading bracket ("- (n1116z-x) ..." or "- (n1116z-x, i113) ..."), or the
    id it starts with bare or in backticks ("- `n1120z-x`: ..." or "- n1117k-x: ..."), else None."""
    m = re.match(r"- \(([^()]*)\)", line) or re.match(r"- `?([^`\s:]+)`?(?=[\s:]|$)", line)
    if not m:
        return None
    ids = ROW_ID.findall(m.group(1))
    return ids[0] if ids else None


def idea_title(line):
    m = re.search(r"\*\*(.+?)\*\*", line)
    return m.group(1) if m else line[2:120]


def named_in_commit(root, ident):
    """The newest commit on HEAD under root whose message names ident, as "hash subject", or None (also with no git there)."""
    try:
        out = subprocess.run(["git", "log", "-1", "--format=%h %s", "--fixed-strings", "--grep=" + ident], cwd=root,
                             capture_output=True, text=True, check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return None
    return out or None


def prune_ideas(lines, answered, approved, built=(), named=lambda ident: None):
    """Takes out of "Ideas for the owner" each idea whose id the owner answered (answered: {id: answer}), except a note with no
    pick, and each idea one of built's (the start of its first line, why) names. Returns {kind: [(the idea's lines, why)]},
    where kind is "no", "built", "other", "listed" (Build it, its id already on the approved list), "build" or "later"; lines is
    changed in place. approved is docs/approved-ideas.md's text. An idea answered Build it whose id a commit message names
    (named(id), named_in_commit()) counts as built, by that commit: the answers saved from the page do not say what came of them,
    and a merge's subject names the row it builds."""
    start = lines.index(IDEAS)
    end = start + 1
    while end < len(lines) and not lines[end].startswith("## "):
        end += 1
    body = lines[start + 1:end]
    kept, taken = [], {}
    at = 0
    while at < len(body):
        if not body[at].startswith(BULLETS):
            kept.append(body[at])
            at += 1
            continue
        stop = bullet_end(body, at, len(body))
        idea = body[at:stop]
        ident = idea_id(idea[0])
        hand = next((why for prefix, why in built if idea[0][2:].startswith(prefix)), None)
        kind, why = None, None
        if hand is not None:
            kind, why = "built", hand
        elif ident in answered and answer_kind(answered[ident]) != "note":
            kind, why = answer_kind(answered[ident]), f"the owner's answer on the Running page (`{ident}`): {answered[ident]}"
            if kind == "build" and re.search(r"(?<![\w-])" + re.escape(ident) + r"(?![\w-])", approved):
                kind = "listed"
            elif kind == "build" and named(ident):
                kind, why = "built", why + f"; built: named in {named(ident)}"
        if kind is None:
            kept.extend(idea)
        else:
            taken.setdefault(kind, []).append((idea, why))
        at = stop
    if taken:
        tidy = []
        for line in kept:
            if line.strip() or (tidy and tidy[-1].strip()):
                tidy.append(line)
        while tidy and not tidy[-1].strip():
            tidy.pop()
        lines[start + 1:end] = tidy + [""]
    return taken


def with_why(idea, why, today):
    """An idea word for word, and a line under it saying when it moved and why."""
    return idea + [f"  - *Moved {today} from \"Ideas for the owner\":* {why}"]


def add_to_approved(approved, taken, today):
    """docs/approved-ideas.md's text with the Build it ideas at the end of "## Build it" and the Later ones under their topic in
    "## Later" (LATER_TOPICS), or under a heading of the day at its end, each with the answer under it."""
    lines = approved.splitlines()

    def section(name):
        at = lines.index(name)
        end = at + 1
        while end < len(lines) and not lines[end].startswith("## "):
            end += 1
        return at, end

    def put(at, items):
        """Puts items (lists of lines) after the last line before at that is not blank: straight under a list's last bullet, else
        after a blank line."""
        while lines[at - 1].strip() == "":
            at -= 1
        flat = [line for idea in items for line in idea]
        lines[at:at] = flat if lines[at - 1].startswith(BULLETS + ("  ",)) and flat[0].startswith(BULLETS) else [""] + flat

    dated = f"### Moved from \"Ideas for the owner\" on {today}"
    later = {}
    for idea, why in taken.get("later", []):
        start, end = section("## Later")
        heads = [line for line in lines[start:end] if line.startswith("### ")]
        topic = next((head for head, pattern in LATER_TOPICS if head in heads and re.search(pattern, idea_title(idea[0]))), dated)
        later.setdefault(topic, []).append(with_why(idea, why, today))
    for topic, items in later.items():
        start, end = section("## Later")
        if topic not in lines[start:end]:
            put(end, [[topic, ""]])
            start, end = section("## Later")
        at = lines.index(topic, start)
        stop = at + 1
        while stop < end and not lines[stop].startswith(("### ", "## ")):
            stop += 1
        put(stop, items)
    builds = [with_why(idea, why, today) for idea, why in taken.get("build", [])]
    if builds:
        start, end = section("## Build it")
        put(end, [[dated, ""]] + builds)
    for name in ("## Later", "## Build it"):
        start, end = section(name)
        if end < len(lines) and lines[end - 1].strip():
            lines[end:end] = [""]
    return "\n".join(lines) + ("\n" if approved.endswith("\n") else "")


def keep_ideas(root, taken, today):
    """Puts the No, built, other and listed ideas at the top of docs/history/ideas-answered-and-built.md, under a heading of the day."""
    titles = (("no", "Answered No"), ("built", "Built"), ("listed", "Build it, and on the approved list already"),
              ("other", "Answered otherwise (Keep, Leave it and the like)"))
    count = sum(len(taken.get(kind, [])) for kind, _ in titles)
    if not count:
        return
    path = pathlib.Path(root) / IDEAS_HISTORY
    old = path.read_text() if path.is_file() else IDEAS_HISTORY_HEAD
    block = [f"## Moved {today}: {count} idea(s)", ""]
    for kind, title in titles:
        if taken.get(kind):
            block += [f"### {title}", ""] + [line for idea, why in taken[kind] for line in with_why(idea, why, today)] + [""]
    at = old.find("\n## ")
    head, rest = (old, "") if at < 0 else (old[:at + 1], old[at + 1:])
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(head.rstrip("\n") + "\n\n" + "\n".join(block) + ("\n" + rest if rest else ""))


def read_built(path):
    """The ideas a person has checked are built, from a file of lines "START<TAB>WHY": the start of the idea's first line after
    "- ", and why it counts as built. Blank lines and lines starting with "#" are skipped."""
    out = []
    for line in pathlib.Path(path).read_text().splitlines():
        if line.strip() and not line.startswith("#"):
            prefix, _, why = line.partition("\t")
            out.append((prefix, why.strip() or "built"))
    return out


def prune_and_say(root, answered, built, today):
    """Runs prune_ideas() on PROGRESS.md under root, writes where each idea goes, and says it. Returns 1 when a line of built
    names no idea, or more than one, before anything is written, else 0."""
    target = pathlib.Path(root) / "PROGRESS.md"
    approved_path = pathlib.Path(root) / "docs" / "approved-ideas.md"
    approved = approved_path.read_text() if approved_path.is_file() else ""
    lines = target.read_text().splitlines()
    start = lines.index(IDEAS)
    end = start + 1
    while end < len(lines) and not lines[end].startswith("## "):
        end += 1
    for prefix, _ in built:
        found = sum(1 for line in lines[start + 1:end] if line.startswith(BULLETS) and line[2:].startswith(prefix))
        if found != 1:
            print(f"progress_fold: the built line \"{prefix[:60]}\" starts {found} ideas, not one; nothing was moved", file=sys.stderr)
            return 1
    taken = prune_ideas(lines, answered, approved, built, lambda ident: named_in_commit(root, ident))
    if not taken:
        print(f"nothing to move: no idea in \"{IDEAS[3:]}\" is answered or named as built")
        return 0
    if taken.get("build") or taken.get("later"):
        if not approved:
            print("progress_fold: docs/approved-ideas.md is not there, for the Build it and Later ideas; nothing was moved", file=sys.stderr)
            return 1
        approved_path.write_text(add_to_approved(approved, taken, today))
    keep_ideas(root, taken, today)
    target.write_text("\n".join(lines) + "\n")
    names = {"no": "No", "built": "built", "listed": "Build it, already approved", "other": "answered otherwise",
             "build": "Build it, to the approved list", "later": "Later, to the approved list"}
    for kind, items in taken.items():
        ids = [idea_id(idea[0]) or idea[0][2:40] for idea, _ in items]
        print(f"moved {len(items)} idea(s), {names[kind]}: {', '.join(ids)}")
    return 0


ARCHIVED = "## Archived entries"
ARCHIVE_DAYS = 14
DATE = re.compile(r"\b(\d{4}-\d{2}-\d{2})\b")


def entry_dates(lines):
    """[(start, end, date)] for each "## " section between the two lists and "## Phases" (less ARCHIVED): the date its heading
    starts with ("## 2026-11-17: a thing"), else the last date in its closing bracket ("## A thing (2026-11-23, slug)"), else its
    last date; for a heading with none ("## Known issues"), the date of the section before it, as it belongs to that entry; None
    before any dated one."""
    at = lines.index(PENDING) + 1
    while at < len(lines) and not lines[at].startswith("## "):
        at += 1
    phases = lines.index(PHASES)
    found, date = [], None
    while at < phases:
        end = at + 1
        while end < phases and not lines[end].startswith("## "):
            end += 1
        if lines[at].strip() != ARCHIVED:
            lead = re.match(r"## (\d{4}-\d{2}-\d{2})\b", lines[at])
            tail = re.search(r"\(([^()]*)\)\s*$", lines[at])
            dates = DATE.findall(tail.group(1)) if tail and DATE.search(tail.group(1)) else DATE.findall(lines[at])
            date = lead.group(1) if lead else dates[-1] if dates else date
            found.append((at, end, date))
        at = end
    return found


def archive_old(lines, before):
    """Takes out of lines each entry (entry_dates()) dated before the day before (YYYY-MM-DD), in its order, word for word, and
    returns its lines (none: [])."""
    taken = []
    for start, end, date in reversed(entry_dates(lines)):
        if date is not None and date < before:
            taken[:0] = lines[start:end]
            del lines[start:end]
    return taken


def archive_and_say(root, target, before, today):
    """Moves the entries of PROGRESS.md at target dated before the day before to docs/history/progress-FIRST-to-LAST.md (the
    first and last dates moved; one date alone when they are the same), at its end if it is there, and leaves a line naming it in
    the section ARCHIVED, which it starts before the first entry if need be (the owner, 2026-11-30, n1201a-n-progress-growth).
    Returns how many sections moved."""
    lines = target.read_text().splitlines()
    dates = sorted(date for _, _, date in entry_dates(lines) if date is not None and date < before)
    taken = archive_old(lines, before)
    if not taken:
        return 0
    span = dates[0] if dates[0] == dates[-1] else f"{dates[0]}-to-{dates[-1][8:] if dates[0][:7] == dates[-1][:7] else dates[-1]}"
    name = f"progress-{span}.md"
    path = pathlib.Path(root) / "docs" / "history" / name
    count = sum(1 for line in taken if line.startswith("## "))
    if path.is_file():
        path.write_text(path.read_text().rstrip("\n") + "\n\n" + "\n".join(taken).rstrip("\n") + "\n")
    else:
        head = (f"# Progress archive: {dates[0]} to {dates[-1]}\n\n"
                f"Moved out of `PROGRESS.md` word for word on {today} by `tools/progress_fold.py`, which moves the entries older than "
                f"two weeks at each fold (the owner, 2026-11-30, n1201a-n-progress-growth). Entries are in the order they were folded; "
                "a section with no date in its heading (\"## Known issues\") goes with the entry before it. Their \"Known issues\" "
                "were true when written; the open ones are in `docs/known-issues.md`, so grep here as well as in `PROGRESS.md`.\n\n")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(head + "\n".join(taken).rstrip("\n") + "\n")
    pointer = (f"- Entries dated {dates[0]} to {dates[-1]} ({count} sections) moved word for word to `docs/history/{name}` on {today}.")
    if ARCHIVED not in lines:
        first = entry_dates(lines)[0][0] if entry_dates(lines) else lines.index(PHASES)
        lines[first:first] = [ARCHIVED, "Entries older than two weeks leave this file at each fold, word for word, for "
                              "`docs/history/progress-*.md` (`tools/progress_fold.py`); grep there for an older entry.", ""]
    at = lines.index(ARCHIVED) + 1
    while at < len(lines) and lines[at].strip() and not lines[at].startswith("## "):
        at += 1
    lines[at:at] = [pointer]
    target.write_text("\n".join(lines) + "\n")
    print(f"moved {count} section(s) dated {dates[0]} to {dates[-1]} from PROGRESS.md to docs/history/{name}")
    return count


IDEAS_ARCHIVE_DAYS = 21
# --archive-pending (the owner, 2026-12-18, n1218h-q-pending-archive): "Decisions pending" bullets older than three weeks leave as
# old ideas do, since a bullet that names no row, or a row never answered, can't leave by --move-answered.
PENDING_ARCHIVE_DAYS = 21
DATED_ROW = re.compile(r"[nt](\d\d)(\d\d)[a-z]")


def row_day(ident, today):
    """The day of a page row id (n1118g-x is 11-18) in today's year (YYYY-MM-DD), or the year before when that would be after
    today; None for an id with no day in it (p1116-x, i113)."""
    m = DATED_ROW.match(ident) if ident else None
    if not m:
        return None
    day = f"{today[:4]}-{m.group(1)}-{m.group(2)}"
    return day if day <= today else f"{int(today[:4]) - 1}-{m.group(1)}-{m.group(2)}"


def idea_date(idea, today):
    """An idea's own day (its lines; today YYYY-MM-DD): that of the page row id it starts with (idea_id, row_day), else the
    earliest YYYY-MM-DD written in it, else None."""
    day = row_day(idea_id(idea[0]), today)
    if day:
        return day
    dates = DATE.findall(" ".join(idea))
    return min(dates) if dates else None


def pending_date(bullet, today):
    """A "Decisions pending" bullet's own day (its lines; today YYYY-MM-DD): that of the first dated page row id it names anywhere
    (row_day; a bullet names its row where it likes: "- (n1210x-da-y) ...", "Decided alone, yours to undo: n1204j-da-y"), else
    the earliest YYYY-MM-DD written in it, else None."""
    for ident in ROW_ID.findall(" ".join(bullet)):
        day = row_day(ident, today)
        if day:
            return day
    dates = DATE.findall(" ".join(bullet))
    return min(dates) if dates else None


def archive_top(lines, heading, before, dated, from_below=False):
    """Takes out of the list under heading the bullets at its top dated before the day before (YYYY-MM-DD), word for word with the
    lines between them, and returns (their lines, how many bullets, the first and last of their days), or ([], 0, None, None).
    dated(bullet lines) gives a bullet's own day or None. The list is in the order its bullets were folded, so the run stops at the
    first bullet dated on or after that day, and a bullet with no day of its own takes the latest day of the bullets above it; at
    the top, with none above, it stops the move, or, given from_below, takes the day of the first dated bullet below it, as no
    bullet folded before that one is newer than it. The lines before the first bullet, the list's own intro, stay; lines after the last bullet taken stay, as the next bullet's."""
    start = lines.index(heading)
    end = start + 1
    while end < len(lines) and not lines[end].startswith("## "):
        end += 1
    at = start + 1
    while at < end and not lines[at].startswith(BULLETS):
        at += 1
    first_bullet, upto, count, latest, first = at, at, 0, None, None
    while at < end:
        if not lines[at].startswith(BULLETS):
            at += 1
            continue
        stop = bullet_end(lines, at, end)
        day = dated(lines[at:stop])
        day = max(latest, day) if latest and day else day or latest
        if day is None and from_below:
            day = next_day(lines, stop, end, dated)
        if day is None or day >= before:
            break
        latest = day
        first = first or latest
        count += 1
        upto = at = stop
    if not count:
        return [], 0, None, None
    taken = lines[first_bullet:upto]
    del lines[first_bullet:upto]
    return taken, count, first, latest


def next_day(lines, at, end, dated):
    """The day dated() gives the first bullet from lines[at] on, before end, that has one, else None."""
    while at < end:
        if not lines[at].startswith(BULLETS):
            at += 1
            continue
        stop = bullet_end(lines, at, end)
        day = dated(lines[at:stop])
        if day:
            return day
        at = stop
    return None


def archive_ideas(lines, before, today):
    """archive_top() for "Ideas for the owner", an idea dated by idea_date (the owner, 2026-12-10, n1210s-q-ideas-cap: ideas older
    than about three weeks leave for docs/history/)."""
    return archive_top(lines, IDEAS, before, lambda idea: idea_date(idea, today))


def archive_pending(lines, before, today):
    """archive_top() for "Decisions pending (for the owner)", a bullet dated by pending_date (the owner, 2026-12-18,
    n1218h-q-pending-archive: about 170 bullets named no row or one never answered, so --move-answered could never move them).
    Its top ten bullets, written before bullets named their rows, have no day, so a bullet with none at the top takes the day of
    the first dated one below it (from_below)."""
    return archive_top(lines, PENDING, before, lambda bullet: pending_date(bullet, today), from_below=True)


# What each --archive-* move writes: the history file's prefix, its title, its intro after "Moved out of ..." and the line left
# under the list's intro, which starts with the word given.
ARCHIVES = {
    IDEAS: ("ideas", "Ideas for the owner", "--archive-ideas", "Ideas",
            "which moves the ideas older than about three weeks (the owner, 2026-12-10, n1210s-q-ideas-cap), in the order they were "
            "folded, with the lines between them. An idea has the day of its row id or the earliest day written in it; one with none "
            "goes with the ideas above it. Grep here for an older idea; one answered or built since is in "
            "`ideas-answered-and-built.md` or `docs/approved-ideas.md` too."),
    PENDING: ("decisions-pending", "Decisions pending (for the owner)", "--archive-pending", "Decisions",
              "which moves the bullets older than about three weeks (the owner, 2026-12-18, n1218h-q-pending-archive), in the order "
              "they were folded, with the lines between them. A bullet has the day of the first dated row id it names or the "
              "earliest day written in it; one with none goes with the bullets above it. Their rows may still be open on the "
              "Running Decisions page, which is where open questions live; grep here for an older default, and "
              "`decisions-pending-answered.md` for the answered ones."),
}


def archive_list_and_say(root, target, heading, before, today):
    """Moves the bullets archive_top takes from PROGRESS.md's list under heading (IDEAS or PENDING) at target to
    docs/history/PREFIX-FIRST-to-LAST.md (ARCHIVES; their first and last days; at its end if it is there), and leaves a line naming
    it under the list's intro. Returns how many bullets moved."""
    prefix, title, flag, word, about = ARCHIVES[heading]
    lines = target.read_text().splitlines()
    taken, count, first, last = (archive_ideas if heading == IDEAS else archive_pending)(lines, before, today)
    if not count:
        return 0
    span = first if first == last else f"{first}-to-{last[8:] if first[:7] == last[:7] else last}"
    name = f"{prefix}-{span}.md"
    path = pathlib.Path(root) / "docs" / "history" / name
    if path.is_file():
        path.write_text(path.read_text().rstrip("\n") + "\n\n" + "\n".join(taken).rstrip("\n") + "\n")
    else:
        head = (f"# {title}: {first} to {last}\n\n"
                f"Moved out of \"{title}\" in `PROGRESS.md` word for word on {today} by "
                f"`python3 tools/progress_fold.py {flag}`, {about}\n\n")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(head + "\n".join(taken).rstrip("\n") + "\n")
    start = lines.index(heading) + 1
    while start < len(lines) and lines[start].strip() and not lines[start].startswith(BULLETS) and not lines[start].startswith("## "):
        start += 1
    lines[start:start] = [f"{word} dated {first} to {last} ({count}) moved word for word to `docs/history/{name}` on {today}."]
    target.write_text("\n".join(lines) + "\n")
    print(f"moved {count} {'idea' if heading == IDEAS else 'bullet'}(s) dated {first} to {last} from \"{heading[3:]}\" to "
          f"docs/history/{name}")
    return count


def archive_ideas_and_say(root, target, before, today):
    """archive_list_and_say() for "Ideas for the owner": to docs/history/ideas-FIRST-to-LAST.md. Returns how many ideas moved."""
    return archive_list_and_say(root, target, IDEAS, before, today)


def archive_pending_and_say(root, target, before, today):
    """archive_list_and_say() for "Decisions pending (for the owner)": to docs/history/decisions-pending-FIRST-to-LAST.md. Returns
    how many bullets moved."""
    return archive_list_and_say(root, target, PENDING, before, today)


# The caps ContextSizeTest holds parts of the repository to, read from that test, the one place they are written (the owner,
# 2026-12-03, n1203s-i-fold-refuses): the fold refuses to push one of PROGRESS.md's two lists past its cap, which had shown only
# in a later verify. Each part: its name, the constant, and the list heading it measures (None: the whole file of that name).
CAPS_FILE = pathlib.Path("src") / "test" / "java" / "com" / "voidreclaimer" / "ContextSizeTest.java"
CAPPED = (
    (IDEAS, "IDEAS_MOST", "--prune-ideas ANSWERS_DIR (the Running page's answers, saved with export_answers), close built ideas "
                          "with a Closes: line in a note, or move the ideas older than three weeks with --archive-ideas"),
    (PENDING, "PENDING_MOST", "--move-answered ANSWERS_DIR (the Running page's answers, saved with export_answers), which moves the "
                              "answered rows' bullets to docs/history/ (the fold, --sizes and --near-cap "
                              "take --answers ANSWERS_DIR for the bullets of the notes waiting), or move the bullets older than "
                              "three weeks with --archive-pending"),
    ("CLAUDE.md", "ROOT_MOST", None),
    ("HANDOFF.md", "HANDOFF_MOST", None),
)


def constants(root):
    """{constant: value} for every `static final int` in root's ContextSizeTest.java, the caps among them. Raises ValueError when
    the file isn't there."""
    path = pathlib.Path(root) / CAPS_FILE
    if not path.is_file():
        raise ValueError(f"{CAPS_FILE} is not there, and the caps are read from it")
    return {name: int(value.replace("_", ""))
            for name, value in re.findall(r"static\s+final\s+int\s+(\w+)\s*=\s*([\d_]+)\s*;", path.read_text())}


def caps(root):
    """{constant: characters} for each constant CAPPED names, read from root's ContextSizeTest.java. Raises ValueError naming the
    file or the constant that isn't there, so a cap renamed in the test can't turn the fold's check off unseen."""
    found = constants(root)
    missing = [name for _, name, _ in CAPPED if name not in found]
    if missing:
        raise ValueError(f"{CAPS_FILE} has no {', '.join(missing)}: the fold reads its caps from there (CAPPED in progress_fold.py)")
    return {name: found[name] for _, name, _ in CAPPED}


def java_length(text):
    """text's length as Java's String.length() counts it, in UTF-16 units, as ContextSizeTest measures: a character past U+FFFF
    counts two."""
    return len(text.encode("utf-16-le")) // 2


def list_length(text, heading):
    """The length of text's section under heading, cut as ContextSizeTest.section() cuts it (from the heading's first line to
    the next "\\n## " after it, that newline included, or the end), or None when there is no such section."""
    start = text.find(heading + "\n")
    if start < 0:
        return None
    end = text.find("\n## ", start + len(heading))
    return java_length(text[start:] if end < 0 else text[start:end + 1])


def planned(root, texts, warn=lambda message: None, dump=None):
    """(PROGRESS.md's text folded, and that text as the fold leaves it once the bullets of answered rows have moved: those the
    archive answers, and those a folder of the Running page's answers, dump, answers): what the fold of texts would write, worked
    out in memory. The entries older than two weeks also move, but from below the two lists, so their sizes are the same."""
    folded = fold((pathlib.Path(root) / "PROGRESS.md").read_text(), texts, warn)
    lines = folded.splitlines()
    move_answered(lines, answered_ids(root, dump))
    return folded, "\n".join(lines) + "\n"


def sizes(root, before, after):
    """[(part, size now, size after the fold, cap, constant, what to run)] for each part CAPPED names: the two lists of PROGRESS.md
    measured in before and after, a file measured as it is (the fold doesn't touch it; a file not there is left out). A list not
    there is None."""
    limits = caps(root)
    found = []
    for part, constant, remedy in CAPPED:
        if part.startswith("## "):
            found.append((part[3:], list_length(before, part), list_length(after, part), limits[constant], constant, remedy))
        elif (pathlib.Path(root) / part).is_file():
            size = java_length((pathlib.Path(root) / part).read_text())
            found.append((part, size, size, limits[constant], constant, remedy))
    return found


def over(found):
    """The refusal for each list (a part with a remedy) the fold would leave over its cap, or with no such section: [] when none."""
    said = []
    for part, _, after, cap, constant, remedy in found:
        if remedy is None:
            continue
        if after is None:
            said.append(f"the fold would leave PROGRESS.md with no \"{part}\" section, which ContextSizeTest reads")
        elif after > cap:
            said.append(f"the fold would leave PROGRESS.md's \"{part}\" at {after} characters, {after - cap} over its cap of {cap} "
                        f"({constant} in {CAPS_FILE.name}). Make room first: python3 tools/progress_fold.py {remedy}; then fold again")
    return said


def say_sizes(root, dump=None):
    """--sizes: prints each capped part's size now and after the fold of the notes in docs/progress (with the Running page's
    answers in dump, as the fold given --answers dump), and its cap, writing nothing; 1 when the fold would refuse (over()), 2
    when the caps or a note can't be read, else 0."""
    files, texts = notes(root)
    for f, text in zip(files, texts):
        try:
            sections(text)
        except ValueError as e:
            print(f"progress_fold: {f.name}: {e}. The fold would refuse it.", file=sys.stderr)
            return 2
    try:
        before = (pathlib.Path(root) / "PROGRESS.md").read_text()
        found = sizes(root, before, planned(root, texts, dump=dump)[1])
    except ValueError as e:
        print(f"progress_fold: {e}", file=sys.stderr)
        return 2
    for part, now, after, cap, constant, remedy in found:
        if remedy is None:
            print(f"{part}: {now}; cap {cap} ({constant}), {cap - now} left; the fold does not touch it")
            continue
        size = f"{'none' if now is None else now} now, {'none' if after is None else after} after the fold of {len(files)} note(s)"
        left = "no section" if after is None else f"{after - cap} OVER" if after > cap else f"{cap - after} left"
        print(f"{part}: {size}; cap {cap} ({constant}), {left}")
    refusals = over(found)
    for line in refusals:
        print(f"progress_fold: {line}", file=sys.stderr)
    return 1 if refusals else 0


# --near-cap (the owner, 2026-12-03, n1203s-i-ship-pending-warn): tools/ship.sh warns a branch whose notes leave a list near its cap,
# or over it, with the branch's own share, so the cap shows at each landing and not first at the fold, which refuses.
NEAR_CAP = 1000


def near_cap(root, mine, dump=None):
    """([(list, size after the fold, cap, constant, what to run, the characters the notes in mine add)] for each of the two lists
    the fold of the notes in docs/progress leaves within NEAR_CAP of its cap or over it, the number of notes): mine names a
    branch's own notes, paths under root, and its share is the list's size after the fold of every note less its size after the
    fold of the others. A note in mine that isn't waiting in docs/progress adds nothing. dump is a folder of the Running page's
    answers, as the fold's --answers. Raises ValueError when the caps or a note can't be read."""
    root = pathlib.Path(root)
    files, texts = notes(root)
    for f, text in zip(files, texts):
        try:
            sections(text)
        except ValueError as e:
            raise ValueError(f"{f.name}: {e}") from None
    own = {(root / note).resolve() for note in mine}
    others = [text for f, text in zip(files, texts) if f.resolve() not in own]
    before = (root / "PROGRESS.md").read_text()
    found = sizes(root, before, planned(root, texts, dump=dump)[1])
    alone = sizes(root, before, planned(root, others, dump=dump)[1]) if len(others) < len(texts) else found
    near = []
    for (part, _, after, cap, constant, remedy), (_, _, without, _, _, _) in zip(found, alone):
        if remedy is not None and after is not None and after >= cap - NEAR_CAP:
            near.append((part, after, cap, constant, remedy, after - (without or 0)))
    return near, len(files)


def say_near_cap(root, mine, dump=None):
    """--near-cap: a warning line for each list near_cap() finds, else nothing; 1 after a warning, 2 when it can't count."""
    try:
        near, folded = near_cap(root, mine, dump)
    except (ValueError, OSError) as e:
        print(f"warning: the lists' sizes after the fold can't be counted: {e} (python3 tools/progress_fold.py --sizes)")
        return 2
    for part, after, cap, constant, remedy, share in near:
        room = f"{after - cap} over" if after > cap else f"{cap - after} under"
        print(f"warning: the fold of the {folded} note(s) waiting would leave PROGRESS.md's \"{part}\" at {after} characters, {room} "
              f"its cap of {cap} ({constant}), and this branch's notes add {share} of them. Clear it: python3 tools/progress_fold.py "
              f"{remedy}")
    return 1 if near else 0


# --room (the owner, 2026-12-03, n1203s-i-cap-headroom): the room left under every cap ContextSizeTest checks, in a line for
# tools/stretch-status.sh, so a text nearing its cap shows before a verify fails on it. A part with less than ROOM_LOW of its cap
# left is marked LOW.
AREA_CAP = "AREA_MOST"
ROOM_LOW = 0.03
AREA_PREFIX = "main/java/com/voidreclaimer/"


def area_files(root):
    """Each CLAUDE.md under root's src/, the files ContextSizeTest.everyAreasOwnClaudeMdStaysShort holds to AREA_MOST, in order."""
    return sorted(pathlib.Path(folder) / "CLAUDE.md" for folder, _, names in os.walk(pathlib.Path(root) / "src") if "CLAUDE.md" in names)


def room(root):
    """([(label, characters left, cap, others)], the number of notes folded): CLAUDE.md and HANDOFF.md as they are, the area
    CLAUDE.md with the least room (labelled "areas (its folder)", others the count of the other areas under ROOM_LOW of the cap
    left; left out when there is none), and PROGRESS.md's two lists as the fold of the notes in docs/progress would leave them.
    Left is below 0 for a part over its cap. Raises ValueError when the caps, a note or a list can't be read."""
    files, texts = notes(root)
    for f, text in zip(files, texts):
        try:
            sections(text)
        except ValueError as e:
            raise ValueError(f"{f.name}: {e}") from None
    before = (pathlib.Path(root) / "PROGRESS.md").read_text()
    found = sizes(root, before, planned(root, texts)[1])
    parts = [(part, cap - after, cap, 0) for part, _, after, cap, _, remedy in found if remedy is None]
    limit = constants(root).get(AREA_CAP)
    if limit is None:
        raise ValueError(f"{CAPS_FILE} has no {AREA_CAP}: --room reads the areas' cap from there")
    src = pathlib.Path(root) / "src"
    areas = [(limit - java_length(path.read_text()), path) for path in area_files(root)]
    if areas:
        left, path = min(areas, key=lambda area: area[0])
        others = sum(1 for other, _ in areas if other < limit * ROOM_LOW) - (left < limit * ROOM_LOW)
        parts.append((f"areas ({str(path.parent.relative_to(src)).removeprefix(AREA_PREFIX)})", left, limit, others))
    for part, _, after, cap, constant, remedy in found:
        if remedy is None:
            continue
        if after is None:
            raise ValueError(f"PROGRESS.md has no \"{part}\" section")
        parts.append(("ideas" if constant == "IDEAS_MOST" else "pending" if constant == "PENDING_MOST" else part, cap - after, cap, 0))
    return parts, len(files)


def say_room(root):
    """--room: prints room()'s parts in a line, each part's characters left marked LOW (under ROOM_LOW of its cap) or OVER (past
    it, by that many), the count of other areas marked too, and a second line saying what to do only when one is marked; 1 when a
    part is over, 2 when it can't count."""
    try:
        parts, folded = room(root)
    except ValueError as e:
        print(f"can't be counted: {e} (python3 tools/progress_fold.py --sizes)")
        return 2
    words, marked = [], False
    for label, left, cap, others in parts:
        flag = " OVER" if left < 0 else " LOW" if left < cap * ROOM_LOW else ""
        marked = marked or bool(flag)
        words.append(f"{label} {abs(left)}{flag}" + (f", {others} more area{'s' if others > 1 else ''} LOW or OVER" if others else ""))
    print(f"chars left: {', '.join(words)}; the lists after folding {folded} note(s)")
    if marked:
        print(f"LOW: under {ROOM_LOW:.0%} of its cap left; OVER fails ContextSizeTest at a verify. Make room (CLAUDE.md, \"Where"
              " text goes\"; for a list, python3 tools/progress_fold.py --sizes)")
    return 1 if any(left < 0 for _, left, _, _ in parts) else 0


def notes(root):
    """(the notes the fold takes, in name order, and their texts)."""
    files = sorted(f for f in (pathlib.Path(root) / "docs" / "progress").glob("*.md") if f.name != "README.md")
    return files, [f.read_text() for f in files]


SECTION_MAP = "tools/mission/sections.json"
# An idea's section tag, at the end of its bullet: "(section: cc)", with an optional full stop after it.
SECTION_TAG = re.compile(r"\(section:\s*([^()]*?)\s*\)\s*\.?\s*$", re.IGNORECASE)


def known_sections(root, ref="origin/main"):
    """The names an idea's section tag may carry: each id, alias and retired id of tools/mission/sections.json, lower case. Read from
    `ref` with `git show`, so a checkout that is behind still knows new ids; the file under root is the fallback. None when neither
    can be read (the tags are then not checked)."""
    for read in (lambda: subprocess.run(["git", "-C", str(root), "show", f"{ref}:{SECTION_MAP}"], capture_output=True, text=True,
                                        timeout=20, check=True).stdout,
                 lambda: (pathlib.Path(root) / SECTION_MAP).read_text()):
        try:
            data = json.loads(read())
            names = {sec["id"] for sec in data["sections"]} | set(data.get("aliases", {})) | set(data.get("retired", {}))
            return {str(n).strip().lower() for n in names}
        except (OSError, ValueError, KeyError, TypeError, subprocess.SubprocessError):
            continue
    return None


def idea_sections(text):
    """[(the idea's first line, its section tag)] for each bullet of the note's "Ideas for the owner" that ends with one."""
    found = []
    for heading, body in sections(text):
        if heading != IDEAS:
            continue
        at = 0
        while at < len(body):
            if not body[at].startswith(BULLETS):
                at += 1
                continue
            stop = bullet_end(body, at, len(body))
            tag = SECTION_TAG.search(next(line for line in reversed(body[at:stop]) if line.strip()))
            if tag:
                found.append((body[at], tag.group(1)))
            at = stop
    return found


def ideas_without_id(text):
    """The first line of each idea in the note's "Ideas for the owner" with no short id (idea_id()): one the prune can never take
    out, so it leaves the list only by hand (n1201c-idea-needs-id)."""
    found = []
    for heading, body in sections(text):
        if heading != IDEAS:
            continue
        at = 0
        while at < len(body):
            if not body[at].startswith(BULLETS):
                at += 1
                continue
            if idea_id(body[at]) is None:
                found.append(body[at])
            at = bullet_end(body, at, len(body))
    return found


def pending_without_id(text):
    """The first line of each bullet in the note's "Decisions pending (for the owner)" that names no row id (ROW_ID, anywhere in
    the bullet): the fold can never tell its row is answered, so it stays in PROGRESS.md until moved by hand. 126 such bullets
    held the 2026-12-10 fold over its cap (the owner's n1210n-idea-pending-bullet-ids). "- None." is no bullet."""
    found = []
    for heading, body in sections(text):
        if heading != PENDING:
            continue
        at = 0
        while at < len(body):
            if not body[at].startswith(BULLETS) or body[at].strip() in NONE:
                at += 1
                continue
            stop = bullet_end(body, at, len(body))
            if not ROW_ID.search(" ".join(body[at:stop])):
                found.append(body[at])
            at = stop
    return found


def pending_warning(note, line, refused):
    """What is said of a pending bullet that names no row: it is refused in a note the branch adds, else only said."""
    return (f"progress_fold: {note}: the decision \"{line[:70]}\" names no Running page row: start it \"- (n1210x-da-slug) ...\" "
            f"with the row it went on, or the fold can never move it out once answered"
            + (". The check refuses it: this branch adds the note." if refused else ", said only."))


def id_warning(note, line, refused):
    """What is said of an idea with no short id: it is refused in a note the branch adds, else only said."""
    return (f"progress_fold: {note}: the idea \"{line[:70]}\" has no short id: start it \"- (n1210x-slug) ...\" (the machine's mark, "
            f"the month and day, a batch letter and a slug), or it leaves \"Ideas for the owner\" only by hand"
            + (". The check refuses it: this branch adds the note." if refused else ", said only."))


def unknown_sections(text, known):
    """[(the idea's first line, its tag)] whose tag is not a known section (none when known is None: the map could not be read)."""
    if known is None:
        return []
    return [(line, tag) for line, tag in idea_sections(text) if tag.strip().lower() not in known]


def branch_added(root):
    """The notes this branch adds under docs/progress/, committed or not (tools/heavy.sh asks before a ship commits), as resolved paths,
    or None when git cannot say (no origin/main, no git)."""
    def git(*args):
        return subprocess.run(["git", "-C", str(root), *args], capture_output=True, text=True, timeout=30, check=True).stdout.strip()
    try:
        out = git("diff", "--name-only", "--diff-filter=A", git("merge-base", "origin/main", "HEAD"), "--", "docs/progress/")
        out += "\n" + git("ls-files", "--others", "--exclude-standard", "--full-name", "--", "docs/progress/")
        top = git("rev-parse", "--show-toplevel")
    except (OSError, subprocess.SubprocessError):
        return None
    return {(pathlib.Path(top) / name).resolve() for name in out.split()}


def section_warning(note, line, tag, refused):
    """What is said of an idea whose section tag is no section: it is refused in a note the branch adds, else only said."""
    return (f"progress_fold: {note}: the idea \"{line[:70]}\" ends with (section: {tag}), which is not a Mission Control section "
            f"(an id or alias of {SECTION_MAP})" + (". The check refuses it: this branch adds the note." if refused else ", said only."))


def check(paths, root=None):
    """Reads each note in paths as the fold will (sections()), and touches nothing: 1 naming each note it would refuse, 2 for
    no note or one that isn't there, else 0. A note whose known issues docs/known-issues.md seems not to have is said
    (unread()), and not refused. An idea ending with a "(section: ID)" that is no section is refused in a note this branch adds
    (branch_added(): the notes new since it left origin/main, committed or not) and only said in any other; so is an idea with no
    short id (ideas_without_id(), n1201c-idea-needs-id), and a pending bullet naming no row (pending_without_id(),
    n1210n-idea-pending-bullet-ids)."""
    if not paths:
        print("progress_fold.py --check takes the notes to read", file=sys.stderr)
        return 2
    bad = 0
    root = pathlib.Path(__file__).resolve().parent.parent if root is None else pathlib.Path(root)
    known, added = known_sections(root), None
    for path in map(pathlib.Path, paths):
        if not path.is_file():
            print(f"progress_fold: {path}: no such note", file=sys.stderr)
            return 2
        text = path.read_text()
        try:
            sections(text)
        except ValueError as e:
            print(f"progress_fold: {path.name}: {e}. The fold would refuse it.", file=sys.stderr)
            bad = 1
        else:
            unknown = unknown_sections(text, known)
            if unknown and added is None:
                added = branch_added(root) or set()
            for line, tag in unknown:
                refused = path.resolve() in added
                print(section_warning(path.name, line, tag, refused), file=sys.stderr)
                bad = bad or int(refused)
            unnamed = ideas_without_id(text)
            if unnamed and added is None:
                added = branch_added(root) or set()
            for line in unnamed:
                refused = path.resolve() in added
                print(id_warning(path.name, line, refused), file=sys.stderr)
                bad = bad or int(refused)
            rowless = pending_without_id(text)
            if rowless and added is None:
                added = branch_added(root) or set()
            for line in rowless:
                refused = path.resolve() in added
                print(pending_warning(path.name, line, refused), file=sys.stderr)
                bad = bad or int(refused)
        warning = unread(path, text)
        if warning:
            print(warning, file=sys.stderr)
    return bad


def answers_option(args):
    """(args less "--answers ANSWERS_DIR", that folder or None): the fold, --sizes and --near-cap read the Running page's answers
    there as --move-answered reads its ANSWERS_DIR, in the size plan the fold's refusal checks and in the move after folding,
    since the page keeps its newer answers and the archive has only the older ones (the owner trimmed it, 2026-12-03). Raises
    ValueError for --answers with any other command, given twice, with no folder after it or a folder that isn't there."""
    if "--answers" not in args:
        return args, None
    at = args.index("--answers")
    if at + 1 >= len(args) or args[at + 1].startswith("--"):
        raise ValueError("--answers takes a folder of the Running page's answers (saved with export_answers, one ID.json a row)")
    dump, rest = pathlib.Path(args[at + 1]), args[:at] + args[at + 2:]
    if "--answers" in rest:
        raise ValueError("--answers is given once")
    if not (rest == [] or rest == ["--sizes"] or rest[:1] == ["--near-cap"]):
        raise ValueError(f"--answers goes with the fold, --sizes or --near-cap (got {' '.join(args)})")
    if not dump.is_dir():
        raise ValueError(f"{dump}: no such folder of answers")
    return rest, dump


def main(argv=None, root=None, today=None):
    """Folds the notes under root (the repository by default). It takes no arguments: -h or --help prints how it works, --check
    NOTE... reads notes without folding (check()), --sizes prints the capped parts' sizes without folding (say_sizes()), --room prints the room left under every cap in a line (say_room()),
    --near-cap [NOTE...] warns of a list the fold would leave near its cap, with NOTEs' share (say_near_cap()),
    --move-answered [ANSWERS_DIR] moves answered bullets without folding (move_and_say()), --archive-ideas [DAY] and
    --archive-pending [DAY] move the oldest ideas or "Decisions pending" bullets out (archive_list_and_say()), --answers ANSWERS_DIR with the fold, --sizes or --near-cap reads the Running page's answers there too
    (answers_option()), and anything else is refused before a file is touched, as a fold run by mistake
    rewrites PROGRESS.md and deletes the notes."""
    args = sys.argv[1:] if argv is None else argv
    if args in (["-h"], ["--help"]):
        print(__doc__.strip())
        return 0
    root = pathlib.Path(__file__).resolve().parent.parent if root is None else pathlib.Path(root)
    if args[:1] == ["--check"]:
        return check(args[1:], root)
    today = today or datetime.date.today().isoformat()
    try:
        args, page = answers_option(args)
    except ValueError as e:
        print(f"progress_fold: {e}", file=sys.stderr)
        return 2
    if args[:1] == ["--move-answered"] and len(args) <= 2:
        dump = pathlib.Path(args[1]) if len(args) == 2 else None
        if dump is not None and not dump.is_dir():
            print(f"progress_fold: {dump}: no such folder of answers", file=sys.stderr)
            return 2
        if not move_and_say(root, root / "PROGRESS.md", answered_ids(root, dump), today):
            print(f"nothing to move: no bullet in \"{PENDING[3:]}\" has all its rows answered")
        return 0
    if args[:1] == ["--archive-before"]:
        if len(args) != 2 or not re.fullmatch(r"\d{4}-\d{2}-\d{2}", args[1]):
            print("progress_fold: --archive-before takes one day, YYYY-MM-DD", file=sys.stderr)
            return 2
        if not archive_and_say(root, root / "PROGRESS.md", args[1], today):
            print(f"nothing to move: no entry is dated before {args[1]}")
        return 0
    if args[:1] == ["--archive-ideas"]:
        if len(args) > 2 or len(args) == 2 and not re.fullmatch(r"\d{4}-\d{2}-\d{2}", args[1]):
            print("progress_fold: --archive-ideas takes one day, YYYY-MM-DD, or none for three weeks ago", file=sys.stderr)
            return 2
        before = args[1] if len(args) == 2 else (datetime.date.fromisoformat(today)
                                                 - datetime.timedelta(days=IDEAS_ARCHIVE_DAYS)).isoformat()
        if not archive_ideas_and_say(root, root / "PROGRESS.md", before, today):
            print(f"nothing to move: no idea at the top of \"{IDEAS[3:]}\" is dated before {before}")
        return 0
    if args[:1] == ["--archive-pending"]:
        if len(args) > 2 or len(args) == 2 and not re.fullmatch(r"\d{4}-\d{2}-\d{2}", args[1]):
            print("progress_fold: --archive-pending takes one day, YYYY-MM-DD, or none for three weeks ago", file=sys.stderr)
            return 2
        before = args[1] if len(args) == 2 else (datetime.date.fromisoformat(today)
                                                 - datetime.timedelta(days=PENDING_ARCHIVE_DAYS)).isoformat()
        if not archive_pending_and_say(root, root / "PROGRESS.md", before, today):
            print(f"nothing to move: no bullet at the top of \"{PENDING[3:]}\" is dated before {before}")
        return 0
    if args[:1] == ["--prune-ideas"]:
        rest, built = args[1:], []
        if "--built" in rest:
            at = rest.index("--built")
            if at + 1 >= len(rest) or not pathlib.Path(rest[at + 1]).is_file():
                print("progress_fold: --built takes a file of lines START<TAB>WHY", file=sys.stderr)
                return 2
            built = read_built(rest[at + 1])
            del rest[at:at + 2]
        if len(rest) > 1 or (rest and not pathlib.Path(rest[0]).is_dir()):
            print(f"progress_fold: --prune-ideas takes one folder of answers, and --built FILE (got {' '.join(rest)})", file=sys.stderr)
            return 2
        return prune_and_say(root, answers(root, pathlib.Path(rest[0]) if rest else None), built, today)
    if args == ["--sizes"]:
        return say_sizes(root, page)
    if args == ["--room"]:
        return say_room(root)
    if args[:1] == ["--near-cap"]:
        return say_near_cap(root, args[1:], page)
    if args:
        print(f"progress_fold.py takes no arguments but --answers ANSWERS_DIR, --check NOTE..., --sizes [--answers ANSWERS_DIR], --room, "
              f"--near-cap [NOTE...] [--answers ANSWERS_DIR], --move-answered [ANSWERS_DIR], --prune-ideas "
              f"[ANSWERS_DIR] [--built FILE], --archive-before YYYY-MM-DD, --archive-ideas [YYYY-MM-DD] or --archive-pending [YYYY-MM-DD] (got {' '.join(args)}); "
              "-h prints how it works", file=sys.stderr)
        return 2
    files, texts = notes(root)
    if not files:
        print("nothing to fold")
        return 0
    target = root / "PROGRESS.md"
    for f, text in zip(files, texts):
        try:
            sections(text)
        except ValueError as e:
            print(f"progress_fold: {f.name}: {e}. Nothing was folded.", file=sys.stderr)
            return 1
    known = known_sections(root)
    for f, text in zip(files, texts):
        warning = unread(f, text)
        if warning:
            print(warning, file=sys.stderr)
        for line, tag in unknown_sections(text, known):
            print(section_warning(f.name, line, tag, False), file=sys.stderr)
    # The sizes the fold would leave, before anything is written: a list over its cap fails ContextSizeTest at the next verify, so
    # the fold refuses it here instead (n1203s-i-fold-refuses).
    before = target.read_text()
    try:
        folded, after = planned(root, texts, lambda message: print(message, file=sys.stderr), page)
        refusals = over(sizes(root, before, after))
    except ValueError as e:
        print(f"progress_fold: {e}. Nothing was folded.", file=sys.stderr)
        return 2
    if refusals:
        for line in refusals:
            print(f"progress_fold: {line}. Nothing was folded.", file=sys.stderr)
        return 1
    target.write_text(folded)
    # The list cannot drift from the answers again: each fold also moves the bullets whose rows the archive has answered, and
    # those the Running page's answers in --answers have (the page keeps its recent answers, n1203s-da-fold-reads-page-answers).
    move_and_say(root, target, answered_ids(root, page), today)
    # PROGRESS.md grew about 200 KB a day: each fold also moves the entries older than two weeks to docs/history/.
    before = (datetime.date.fromisoformat(today) - datetime.timedelta(days=ARCHIVE_DAYS)).isoformat()
    archive_and_say(root, target, before, today)
    approved = root / "docs" / "approved-ideas.md"
    if approved.is_file():
        built = [(ident, note_date(text) or today, f.stem) for f, text in zip(files, texts) for ident in closings(text)]
        text, struck = strike(approved.read_text(), built)
        if struck:
            approved.write_text(text)
            print(f"struck {len(struck)} built line(s) in docs/approved-ideas.md: {', '.join(struck)}")
    for f in files:
        f.unlink()
    print(f"folded {len(files)} files into PROGRESS.md")
    return 0


if __name__ == "__main__":
    sys.exit(main())
