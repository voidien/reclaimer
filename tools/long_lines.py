#!/usr/bin/env python3
"""Warns about design doc lines too long to read in parts.

    python3 tools/long_lines.py [FILE...]

A range read (`sed -n 'A,Bp'`) still brings a long line in whole, and every ship task reads docs/design/ships-and-stations.md first, so
a line over 3,000 characters in docs/design/*.md is worth breaking into a bold label and sub-bullets (the owner's answer n1201a-d-big-docs,
2026-12-01). With no FILE it reads every docs/design/*.md; tools/verify.sh passes the design docs a branch changed, and all of them for
`tools/verify.sh all`. It prints one warning line for each file that has such lines, naming each line and its length, and nothing for a
file without one. It never fails: it always exits 0, and a file it cannot read (one a branch deleted) is passed over."""
import glob
import os
import sys

LIMIT = 3000
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def long_lines(text, limit=LIMIT):
    """(line number from 1, length in characters) of every line of TEXT longer than LIMIT characters."""
    return [(number, len(line)) for number, line in enumerate(text.split("\n"), 1) if len(line) > limit]


def warning(name, found, limit=LIMIT):
    """The warning line for the file NAME with the long lines FOUND, or None when there are none."""
    if not found:
        return None
    lines = ", ".join(f"{number} ({length:,})" for number, length in found)
    count = "1 line" if len(found) == 1 else f"{len(found)} lines"
    return (f"long  {name}: {count} over {limit:,} characters, which a range read brings in whole (line and length: {lines}); "
            f"break each into a bold label and sub-bullets")


def main(names):
    if not names:
        names = sorted(os.path.relpath(path, ROOT) for path in glob.glob(os.path.join(ROOT, "docs", "design", "*.md")))
    for name in names:
        try:
            with open(os.path.join(ROOT, name), encoding="utf-8") as handle:
                text = handle.read()
        except OSError:
            continue
        line = warning(name, long_lines(text))
        if line:
            print(line)


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except Exception as error:  # a warning must never fail a run
        print(f"long_lines: no check: {error}", file=sys.stderr)
