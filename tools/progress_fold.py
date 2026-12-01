#!/usr/bin/env python3
"""Folds docs/progress/*.md into PROGRESS.md and deletes them: python3 tools/progress_fold.py (no arguments; -h prints this)

python3 tools/progress_fold.py --check NOTE... reads the notes named as the fold will, and folds nothing: tools/ship.sh runs it on
the notes a branch adds or changes, so a heading the fold would refuse stops the ship, not a fold hours or days later (the owner,
2026-11-19, n1119o-notes-at-ship).

python3 tools/progress_fold.py --move-answered [ANSWERS_DIR] folds nothing: it moves out of "Decisions pending (for the owner)"
each bullet whose row ids are all answered, word for word, to the top of docs/history/decisions-pending-answered.md under a dated
heading, and prints what it moved (the owner, 2026-11-30, n1201a-n-pending-move). The answers are the ids leading the lines of
docs/history/running-decisions-answered.md, always, and, given ANSWERS_DIR, the Running page's answers as ArtifactData saves them
(one ID.json per answered row; `ArtifactData` with `out_dir`, collection `answers`). A row id is a page's (`n1128d-da-x`,
`t1123b-y`); a bullet with none stays, and so does one that names any row not answered. Lines between the bullets that are not
bullets ("Known issues: none.", "Mods row: ...") go too; the paragraph before the first bullet, the list's own intro, stays. Every
fold does the same move from the archive alone, after folding, so the list cannot drift from the answers again.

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
"- (n1123l-bucket-no-room) ..." or "- (i113, i150) ...", becomes "- ~~(id) ...~~ **Built (<date>, `<slug>`).**", with the date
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
import pathlib
import re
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
    """Strikes in the approved list's text each open line whose leading bracket carries an id of built, a list of (id, date,
    slug): returns (the new text, the ids struck). A line already struck, or one that only names the id further on, stays."""
    lines = approved.splitlines()
    struck = []
    for ident, date, slug in built:
        lead = re.compile(r"- \((?:[^()]*,\s*)?" + re.escape(ident) + r"(?:\s*,[^()]*)?\)")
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


def answered_ids(root, dump=None):
    """The row ids the owner has answered: each id that leads a line of docs/history/running-decisions-answered.md ("- `id` ..."),
    and, given a folder of the Running page's answers as ArtifactData saves them (one ID.json per answered row), each file's name."""
    found = set()
    archive = pathlib.Path(root) / ANSWERED_ARCHIVE
    if archive.is_file():
        found.update(re.findall(r"^- `([^`]+)`", archive.read_text(), re.MULTILINE))
    if dump is not None:
        found.update(f.stem for f in pathlib.Path(dump).glob("*.json"))
    return found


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


def move_answered(lines, answered):
    """Takes out of "Decisions pending" each bullet whose row ids are all in answered (a bullet with no row id stays), and each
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
            if ids and all(ident in answered for ident in ids):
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


def check(paths):
    """Reads each note in paths as the fold will (sections()), and touches nothing: 1 naming each note it would refuse, 2 for
    no note or one that isn't there, else 0. A note whose known issues docs/known-issues.md seems not to have is said
    (unread()), and not refused."""
    if not paths:
        print("progress_fold.py --check takes the notes to read", file=sys.stderr)
        return 2
    bad = 0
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
        warning = unread(path, text)
        if warning:
            print(warning, file=sys.stderr)
    return bad


def main(argv=None, root=None, today=None):
    """Folds the notes under root (the repository by default). It takes no arguments: -h or --help prints how it works, --check
    NOTE... reads notes without folding (check()), --move-answered [ANSWERS_DIR] moves answered bullets without folding
    (move_and_say()), and anything else is refused before a file is touched, as a fold run by mistake
    rewrites PROGRESS.md and deletes the notes."""
    args = sys.argv[1:] if argv is None else argv
    if args in (["-h"], ["--help"]):
        print(__doc__.strip())
        return 0
    if args[:1] == ["--check"]:
        return check(args[1:])
    root = pathlib.Path(__file__).resolve().parent.parent if root is None else pathlib.Path(root)
    today = today or datetime.date.today().isoformat()
    if args[:1] == ["--move-answered"] and len(args) <= 2:
        dump = pathlib.Path(args[1]) if len(args) == 2 else None
        if dump is not None and not dump.is_dir():
            print(f"progress_fold: {dump}: no such folder of answers", file=sys.stderr)
            return 2
        if not move_and_say(root, root / "PROGRESS.md", answered_ids(root, dump), today):
            print(f"nothing to move: no bullet in \"{PENDING[3:]}\" has all its rows answered")
        return 0
    if args:
        print(f"progress_fold.py takes no arguments but --check NOTE... or --move-answered [ANSWERS_DIR] (got {' '.join(args)}); "
              "-h prints how it works", file=sys.stderr)
        return 2
    files = sorted(f for f in (root / "docs" / "progress").glob("*.md") if f.name != "README.md")
    if not files:
        print("nothing to fold")
        return 0
    target = root / "PROGRESS.md"
    texts = [f.read_text() for f in files]
    for f, text in zip(files, texts):
        try:
            sections(text)
        except ValueError as e:
            print(f"progress_fold: {f.name}: {e}. Nothing was folded.", file=sys.stderr)
            return 1
    for f, text in zip(files, texts):
        warning = unread(f, text)
        if warning:
            print(warning, file=sys.stderr)
    target.write_text(fold(target.read_text(), texts))
    # The list cannot drift from the answers again: each fold also moves the bullets whose rows the archive has answered.
    move_and_say(root, target, answered_ids(root), today)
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
