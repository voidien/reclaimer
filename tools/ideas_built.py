#!/usr/bin/env python3
"""Prints the ideas in PROGRESS.md's "Ideas for the owner" that look built (the owner, 2026-11-16, p1116-ideas-built-tool), for
a person to check at a prune: it closes nothing itself.

    python3 tools/ideas_built.py [IDEAS_FILE]     IDEAS_FILE is PROGRESS.md by default; any Markdown with that section

An idea counts by its backticked names, and only from the days after the date it carries (the first 2026-MM-DD in its line; an
idea with no date is left out, as an old name would match it at once; the day itself is left out because the PR that wrote the
idea down names its classes too, so today's ideas are read from tomorrow):
  - a command, `debug issued <player>` or `scene ship`, counts when `literal("issued")` (its second word) was added to
    src/main/java after that day. Only the second word is matched, so `scene propulsion` matches `debug propulsion`'s word;
  - any other name, `HeldPlayerGameTests.speedAlong`, `vr_hull_torn` or `getSpeedCap()`, counts when a commit message after
    that day names it whole.
A name the idea uses only as context, built before it, never matches; one built after it for another reason can. One line per
idea that matched, then each name with the first commit that matched it. Exit status 0 always: it is a reading aid.
"""
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATE = re.compile(r"\b(20\d\d-\d\d-\d\d)\b")
TICKED = re.compile(r"`([^`\n]+)`")
COMMAND = re.compile(r"^([a-z]+) ([a-z_]+)\b")
NAME = re.compile(r"^[A-Za-z_][\w.]*\(?\)?$")
LITERAL = re.compile(r'literal\("([a-z_]+)"\)')


def ideas(text):
    """The first line of each bullet in the "Ideas for the owner" section."""
    out, inside = [], False
    for line in text.splitlines():
        if line.startswith("## "):
            if inside:
                break
            inside = line.strip() == "## Ideas for the owner"
            continue
        if inside and line.startswith("- "):
            out.append(line)
    return out


def names(line):
    """(commands, other names) from an idea's backticked text."""
    commands, others = set(), set()
    for tick in TICKED.findall(line):
        tick = tick.strip()
        m = COMMAND.match(tick)
        if m:
            commands.add((m.group(1) + " " + m.group(2), m.group(2)))
        elif NAME.match(tick) and len(tick.rstrip("()")) >= 5 and re.search(r"[A-Z_.]", tick):
            others.add(tick.rstrip("()"))
    return commands, others


def git(*args, cwd):
    return subprocess.run(["git", *args], cwd=cwd, capture_output=True, text=True, check=True).stdout


def literals_added(since, cwd):
    """{word: [(date, hash)]} for each literal("word") added to src/main/java on or after since (the caller keeps later days)."""
    out, commit = {}, None
    log = git("log", "--since=" + since + " 00:00", "--format=@@%h %cs", "-p", "-U0", "--no-merges", "--", "src/main/java", cwd=cwd)
    for line in log.splitlines():
        if line.startswith("@@") and not line.startswith("@@ "):
            commit = tuple(line[2:].split(" ", 1)[::-1])
        elif line.startswith("+") and not line.startswith("+++") and commit:
            for word in LITERAL.findall(line):
                out.setdefault(word, []).append(commit)
    return out


def messages(since, cwd):
    """[(date, hash, message)] of every commit on or after since."""
    log = git("log", "--since=" + since + " 00:00", "--format=%cs %h%x00%B%x1e", cwd=cwd)
    out = []
    for entry in log.split("\x1e"):
        if "\x00" in entry:
            head, body = entry.strip("\n").split("\x00", 1)
            date, commit = head.split(" ", 1)
            out.append((date, commit, body))
    return out


def built(lines, cwd):
    """[(idea, [(name, how)])] for each dated idea with a name that matched."""
    dated = [(line, m.group(1)) for line in lines if (m := DATE.search(line))]
    if not dated:
        return []
    first = min(date for _, date in dated)
    added = literals_added(first, cwd)
    logs = messages(first, cwd)
    out = []
    for line, date in dated:
        commands, others = names(line)
        hits = []
        for command, word in sorted(commands):
            later = sorted(c for c in added.get(word, []) if c[0] > date)
            if later:
                hits.append((command, 'literal("%s") added in %s (%s)' % (word, later[0][1], later[0][0])))
        for name in sorted(others):
            pattern = re.compile(r"(?<![\w.])" + re.escape(name) + r"(?![\w])")
            later = sorted((d, h) for d, h, body in logs if d > date and pattern.search(body))
            if later:
                hits.append((name, "named in %s (%s)%s" % (later[0][1], later[0][0],
                                                          ", and %d more" % (len(later) - 1) if len(later) > 1 else "")))
        if hits:
            out.append((line, hits))
    return out


def main(argv=None, cwd=ROOT):
    args = sys.argv[1:] if argv is None else argv
    path = pathlib.Path(args[0]) if args else pathlib.Path(cwd) / "PROGRESS.md"
    lines = ideas(path.read_text(encoding="utf-8"))
    found = built(lines, cwd)
    for line, hits in found:
        print(line[:160] + ("..." if len(line) > 160 else ""))
        for name, how in hits:
            print("    %s: %s" % (name, how))
    undated = sum(1 for line in lines if not DATE.search(line))
    print("%d of %d ideas look built; %d have no date and were left out." % (len(found), len(lines), undated))
    return 0


if __name__ == "__main__":
    sys.exit(main())
