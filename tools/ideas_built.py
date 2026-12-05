#!/usr/bin/env python3
"""Prints the ideas in PROGRESS.md's "Ideas for the owner" that look built (the owner, 2026-11-16, p1116-ideas-built-tool), for
a person to check at a prune: it closes nothing itself.

    python3 tools/ideas_built.py [IDEAS_FILE] [--answers DIR]
        IDEAS_FILE is PROGRESS.md by default; any Markdown with that section. DIR is the Running page's answers as export_answers
        saves them (one ID.json per answered row).

An idea counts by its backticked names, and only from the days after the date it carries (the first 2026-MM-DD in its line, else
the day its short id holds, n1121b-x being 2026-11-21, in this year or, for a day still to come, the last (the owner's idea
n1116z-ideas-built-dates); an idea with neither is left out, as an old name would match it at once; the day itself is left out because the PR that wrote the
idea down names its classes too, so today's ideas are read from tomorrow):
  - a command, `debug issued <player>` or `scene ship`, counts when `literal("issued")` (its second word) was added to
    src/main/java after that day. Only the second word is matched, so `scene propulsion` matches `debug propulsion`'s word;
  - any other name, `HeldPlayerGameTests.speedAlong`, `vr_hull_torn` or `getSpeedCap()`, counts when a commit message after
    that day names it whole.
A name the idea uses only as context, built before it, never matches; one built after it for another reason can. One line per
idea that matched, then each name with the first commit that matched it.

An idea also counts by its short id (the page row id in its leading bracket, "- (n1116z-x) ...", or leading it bare or in
backticks), dated or not, when the owner has answered that row: in docs/history/running-decisions-answered.md, always, or in DIR
when given (the owner, 2026-11-30, n1201a-n-ideas-prune). One line per such idea, "answered KIND", where KIND is what
`tools/progress_fold.py --prune-ideas` does with it: No, Later, Build it (and "built" when a commit message names the id, or the
archive says Built), otherwise (Keep and the like) or a note with no pick, which stays. That prune moves them; this only lists them.
Exit status 0 always: it is a reading aid.
"""
import datetime
import pathlib
import re
import subprocess
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import progress_fold  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parent.parent
DATE = re.compile(r"\b(20\d\d-\d\d-\d\d)\b")
SHORT_DAY = re.compile(r"^[a-z](\d\d)(\d\d)[a-z]?-")
TICKED = re.compile(r"`([^`\n]+)`")
COMMAND = re.compile(r"^([a-z]+) ([a-z_]+)\b")
NAME = re.compile(r"^[A-Za-z_][\w.]*\(?\)?$")
LITERAL = re.compile(r'literal\("([a-z_]+)"\)')


def day(line, today=None):
    """The day an idea carries, as YYYY-MM-DD: the first date in its line, else the day of its short id (n1121b-x: 11-21, this year,
    or last year when that day is still to come), else None."""
    m = DATE.search(line)
    if m:
        return m.group(1)
    ident = progress_fold.idea_id(line)
    s = SHORT_DAY.match(ident) if ident else None
    if not s:
        return None
    today = today or datetime.date.today()
    try:
        when = datetime.date(today.year, int(s.group(1)), int(s.group(2)))
        if when > today:
            when = datetime.date(today.year - 1, int(s.group(1)), int(s.group(2)))
    except ValueError:
        return None
    return when.isoformat()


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
    dated = [(line, when) for line in lines if (when := day(line))]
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


def answered(lines, found, cwd):
    """[(idea, id, kind, answer)] for each idea whose short id the owner has answered (found: progress_fold.answers())."""
    out = []
    for line in lines:
        ident = progress_fold.idea_id(line)
        if ident in found:
            kind = progress_fold.answer_kind(found[ident])
            if kind == "build" and progress_fold.named_in_commit(cwd, ident):
                kind = "built"
            out.append((line, ident, kind, found[ident]))
    return out


def main(argv=None, cwd=ROOT):
    args = list(sys.argv[1:] if argv is None else argv)
    dump = None
    if "--answers" in args:
        at = args.index("--answers")
        dump = pathlib.Path(args[at + 1]) if at + 1 < len(args) else None
        if dump is None or not dump.is_dir():
            print("ideas_built.py: --answers takes a folder of answers", file=sys.stderr)
            return 2
        del args[at:at + 2]
    path = pathlib.Path(args[0]) if args else pathlib.Path(cwd) / "PROGRESS.md"
    lines = ideas(path.read_text(encoding="utf-8"))
    found = built(lines, cwd)
    for line, hits in found:
        print(line[:160] + ("..." if len(line) > 160 else ""))
        for name, how in hits:
            print("    %s: %s" % (name, how))
    replies = answered(lines, progress_fold.answers(cwd, dump), cwd)
    kinds = {}
    for line, ident, kind, answer in replies:
        kinds[kind] = kinds.get(kind, 0) + 1
        print("(%s) answered %s: %s" % (ident, kind, answer[:120]))
    ids = {ident for _, ident, _, _ in replies}
    left = sum(1 for line in lines if not day(line) and progress_fold.idea_id(line) not in ids)
    print("%d of %d ideas look built; %d carry an answered row id (%s); %d have no date and no answered id and were left out."
          % (len(found), len(lines), len(replies), ", ".join("%d %s" % (n, k) for k, n in sorted(kinds.items())) or "none", left))
    return 0


if __name__ == "__main__":
    sys.exit(main())
