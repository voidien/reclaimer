#!/usr/bin/env python3
"""A git merge driver for a list kept one item a line (n1209m-idea-backlog-merge-union), registered in .gitattributes as `merge=lines`.

    python3 tools/merge_lines.py BASE OURS THEIRS

git runs it as `python3 tools/merge_lines.py %O %A %B` (tools/ship.sh sets `merge.lines.driver`; without that config git merges the
file as it always does). It writes the merge to OURS and exits 0, never leaving a conflict: a base line deleted by either side stays
deleted, and a line either side added is kept after the base line it follows on that side. When both sides add at the same spot, both
are kept, ours first, and a line both added there is kept once. Plain `merge=union` is wrong for such a list: two lanes that each
delete a neighbouring line touch one hunk, and union keeps both sides of it, bringing both deleted lines back.
A line both sides changed comes out in both new forms, so use it only where an item is a line a branch adds or deletes whole."""
import difflib
import sys


def read(path):
    with open(path, encoding="utf-8", newline="") as handle:
        return handle.read().splitlines(keepends=True)


def changes(base, side):
    """The base lines a side deletes, and what it inserts before each base index (len(base) for the end)."""
    deleted, inserted = set(), {}
    for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, base, side, autojunk=False).get_opcodes():
        if tag in ("delete", "replace"):
            deleted.update(range(i1, i2))
        if tag in ("insert", "replace"):
            inserted.setdefault(i1, []).extend(side[j1:j2])
    return deleted, inserted


def both(ours, theirs):
    """Two blocks added at one spot: lines in both, in the same order, once; the rest of ours, then the rest of theirs, at each gap."""
    out = []
    for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, ours, theirs, autojunk=False).get_opcodes():
        out.extend(ours[i1:i2])
        if tag != "equal":
            out.extend(theirs[j1:j2])
    return out


def merge(base, ours, theirs):
    ours_deleted, ours_added = changes(base, ours)
    theirs_deleted, theirs_added = changes(base, theirs)
    out = []
    for i in range(len(base) + 1):
        out.extend(both(ours_added.get(i, []), theirs_added.get(i, [])))
        if i < len(base) and i not in ours_deleted and i not in theirs_deleted:
            out.append(base[i])
    # A side's last line may have had no newline: keep the lines apart when another follows it.
    return [line if line.endswith("\n") or k == len(out) - 1 else line + "\n" for k, line in enumerate(out)]


def main(argv):
    if len(argv) != 4:
        print("usage: tools/merge_lines.py BASE OURS THEIRS (writes the merge to OURS)", file=sys.stderr)
        return 2
    merged = merge(read(argv[1]), read(argv[2]), read(argv[3]))
    with open(argv[2], "w", encoding="utf-8", newline="") as handle:
        handle.writelines(merged)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
