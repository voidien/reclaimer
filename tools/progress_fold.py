#!/usr/bin/env python3
"""Folds docs/progress/*.md into PROGRESS.md and deletes them: python3 tools/progress_fold.py (no arguments; -h prints this)

python3 tools/progress_fold.py --check NOTE... reads the notes named as the fold will, and folds nothing: tools/ship.sh runs it on
the notes a branch adds or changes, so a heading the fold would refuse stops the ship, not a fold hours or days later (the owner,
2026-11-19, n1119o-notes-at-ship).

Each PR writes its entry to its own docs/progress/<slug>.md, so two PRs never conflict over the same spot in PROGRESS.md.
A file is one or more "## " sections. The sections "## Ideas for the owner" and "## Decisions pending (for the owner)" add
their bullets to those sections of PROGRESS.md, less a bare "- None.", "None." or "- None new." (and a fold drops any
such line already in the list); every other section goes in before "## Phases".
Files fold in name order. A list written as a lower heading ("### Ideas for the owner") is refused, naming the file, before anything
is folded or deleted: under "###" its bullets would stay inside the entry.

A line "Closes: <id>" (or "- Closes: <id>, <id>") in a note's entry takes out of "Ideas for the owner" each idea whose first line
carries that short id in brackets, as "- (n1116z-batch-fuzz) ..." or "(i113, i150)", and puts it word for word under the Closes
line, so nothing is lost (the owner, 2026-11-16, p1116-idea-closes). An id no idea carries is said on stderr, and the line stays.

A note's "Seen to fail" or "Reviewer" paragraph written inside one of the two lists (often after them, at the note's end) goes to
the end of the note's own entry instead, as it reports on the PR rather than asking anything (the owner, 2026-11-16,
p1116-fold-review-notes). Such a paragraph starts with a label, bare, bold or as a bullet: "Seen to fail", "Faults caught",
"Faults seen to fail", "Faults (", "Reviewer" or "Review (" (not "The reviewer asked ...", which is an idea). A bullet takes its
lines up to the next bullet or blank line; a bare label line takes everything up to the next blank line. A note with no entry
keeps the paragraph where it was, said on stderr.
"""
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


def sections(text):
    """Splits a fragment into (heading, body lines) pairs; text before the first heading is an error."""
    found = []
    for line in text.strip().splitlines():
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
    at = start + 1
    while at < len(lines) and not lines[at].startswith("## "):
        if lines[at].startswith("- ") and tag.search(lines[at]):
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


def take_reports(body):
    """Splits a list section's lines into (the lines that stay, the report paragraphs taken out of it)."""
    kept, taken = [], []
    at = 0
    while at < len(body):
        line = body[at]
        if not REPORT.match(line):
            kept.append(line)
            at += 1
            continue
        bullet = line.startswith("- ")
        end = at + 1
        while end < len(body) and body[end].strip() and not (bullet and body[end].startswith("- ")):
            end += 1
        taken.extend(body[at:end])
        at = end
        # One blank line where the paragraph was, not two.
        if kept and not kept[-1].strip() and at < len(body) and not body[at].strip():
            at += 1
    return kept, taken


def move_reports(found, warn):
    """Moves each list section's report paragraphs to the end of the fragment's first entry, if it has one."""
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
                body = close_ideas(lines, body, warn)
                at = lines.index(PHASES)
                lines[at:at] = [heading, *body, ""]
    return "\n".join(lines) + "\n"


def check(paths):
    """Reads each note in paths as the fold will (sections()), and touches nothing: 1 naming each note it would refuse, 2 for
    no note or one that isn't there, else 0."""
    if not paths:
        print("progress_fold.py --check takes the notes to read", file=sys.stderr)
        return 2
    bad = 0
    for path in map(pathlib.Path, paths):
        if not path.is_file():
            print(f"progress_fold: {path}: no such note", file=sys.stderr)
            return 2
        try:
            sections(path.read_text())
        except ValueError as e:
            print(f"progress_fold: {path.name}: {e}. The fold would refuse it.", file=sys.stderr)
            bad = 1
    return bad


def main(argv=None, root=None):
    """Folds the notes under root (the repository by default). It takes no arguments: -h or --help prints how it works, --check
    NOTE... reads notes without folding (check()), and anything else is refused before a file is touched, as a fold run by mistake
    rewrites PROGRESS.md and deletes the notes."""
    args = sys.argv[1:] if argv is None else argv
    if args in (["-h"], ["--help"]):
        print(__doc__.strip())
        return 0
    if args[:1] == ["--check"]:
        return check(args[1:])
    if args:
        print(f"progress_fold.py takes no arguments (got {' '.join(args)}); -h prints how it works", file=sys.stderr)
        return 2
    root = pathlib.Path(__file__).resolve().parent.parent if root is None else pathlib.Path(root)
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
    target.write_text(fold(target.read_text(), texts))
    for f in files:
        f.unlink()
    print(f"folded {len(files)} files into PROGRESS.md")
    return 0


if __name__ == "__main__":
    sys.exit(main())
