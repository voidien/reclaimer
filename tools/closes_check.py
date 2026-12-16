#!/usr/bin/env python3
"""Refuses a branch that builds an approved idea and whose notes have no "Closes: ID" line for it.

    python3 tools/closes_check.py            (at a checkout's top, on the branch; exit 1 and a message when refused)

A branch that builds an approved idea names it on a "Closes: ID" line, so the fold takes the idea off the list when it lands (owner,
2026-11-23, n1123n-fold-strikes-approved). tools/ship.sh only warned, after its run, and three branches of 2026-12-15 landed without
the line and needed a docs follow-up (75055ed22); so it refuses now, before the commit and before tools/heavy.sh gives the ship a
ticket (the owner's "Build it" on n1216b-idea-ship-closes-refuse, 2026-12-16).

How it decides that the branch builds an idea (the old hint's rule, kept so its false positives stay as few): an open line under
"## Build it" in docs/approved-ideas.md (or an answered Build-it row in docs/history/running-decisions-answered.md) whose id is the
branch's name, or ends with "-" and the branch's name, or stands as a whole word in the first heading of one of the branch's notes.
An id cited in passing in a note's body never counts. It is closed when any of the branch's notes has a Closes line for it (read with
progress_fold.closings, as the fold reads it), or a Closes line on origin/main names it already.

The notes are read from the work tree, committed or not (untracked ones too), so the check runs before tools/ship.sh commits.
SHIP_UNCLOSED_MEANT=1 lets a branch through that only shares a name with an idea.
"""
import os
import pathlib
import re
import subprocess
import sys


def git(*args):
    return subprocess.run(["git", *args], capture_output=True, text=True)


def open_ids():
    """The ids still to build: open lines under "## Build it", then answered Build-it rows."""
    ids = []
    approved = pathlib.Path("docs/approved-ideas.md")
    if approved.is_file():
        inside = False
        for line in approved.read_text().splitlines():
            if line.startswith("## "):
                inside = line.strip() == "## Build it"
            elif inside:
                m = re.match(r"- \(([^()]*)\)", line)  # a struck line starts "- ~~", so it never matches
                if m:
                    ids += [part.strip() for part in m.group(1).split(",") if part.strip()]
    answered = pathlib.Path("docs/history/running-decisions-answered.md")
    if answered.is_file():
        for line in answered.read_text().splitlines():
            m = re.match(r"- `([^`]+)`", line)
            if m and "**Build it**" in line:
                ids.append(m.group(1))
    return list(dict.fromkeys(ids))


def branch_notes():
    """The branch's notes as the work tree holds them: added or changed since the merge base, committed or not, and untracked."""
    base = git("merge-base", "origin/main", "HEAD").stdout.strip()
    if not base:
        return []
    names = git("diff", "--name-only", "--diff-filter=AM", base, "--", "docs/progress/*.md").stdout.split()
    names += git("ls-files", "--others", "--exclude-standard", "--", "docs/progress/*.md").stdout.split()
    return [n for n in dict.fromkeys(names) if not n.endswith("/README.md") and pathlib.Path(n).is_file()]


def missing(slug, notes, ids, closed_on_main):
    """(id, why, note) for each idea the branch seems to build with no Closes line: notes is a list of (path, text)."""
    whole = lambda ident: re.compile(r"(?<![\w-])" + re.escape(ident) + r"(?![\w-])")
    import progress_fold as pf
    closed, heads = set(), []
    for path, text in notes:
        try:
            closed.update(pf.closings(text))
        except ValueError:  # a note the fold's own check refuses: that check says why
            pass
        heads.append((path, next((ln for ln in text.splitlines() if ln.startswith("## ")), "")))
    own = next((p for p, _ in notes if pathlib.Path(p).stem == slug), notes[0][0] if notes else None)
    found = []
    for ident in ids:
        if ident in closed:
            continue
        if slug == ident or ident.endswith("-" + slug):
            why, note = f"the branch is named {slug}", own
        else:
            hit = next((p for p, h in heads if whole(ident).search(h)), None)
            if hit is None:
                continue
            why, note = f"the first heading of {hit} names it", hit
        if not closed_on_main(ident):
            found.append((ident, why, note))
    return found


def on_main(ident):
    pattern = r"Closes:.*(^|[^A-Za-z0-9_-])" + re.escape(ident) + r"([^A-Za-z0-9_-]|$)"
    return git("grep", "-qE", pattern, "origin/main", "--", "docs", "PROGRESS.md").returncode == 0


def main():
    if os.environ.get("SHIP_UNCLOSED_MEANT"):
        return 0
    sys.path.insert(0, "tools")
    sys.dont_write_bytecode = True  # it runs before tools/ship.sh's "git add -A": a tools/__pycache__ would be committed
    try:
        import progress_fold  # noqa: F401
    except Exception:  # a copy that is not a module (a stand-in in a test): nothing to check with
        return 0
    slug = git("branch", "--show-current").stdout.strip()
    notes = [(p, pathlib.Path(p).read_text()) for p in branch_notes()]
    if not slug or not notes:
        return 0
    found = missing(slug, notes, open_ids(), on_main)
    for ident, why, note in found:
        print(f"This branch seems to build approved idea {ident} ({why}), and no note closes it. Add the line", file=sys.stderr)
        print(f"  - Closes: {ident}", file=sys.stderr)
        print(f"to {note} and ship again, so the fold takes it off docs/approved-ideas.md when it lands.", file=sys.stderr)
    if found:
        print("If the branch does not build it (a name shared by chance), ship with SHIP_UNCLOSED_MEANT=1. Nothing was committed.", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
