#!/usr/bin/env python3
"""Lists the owed client looks: a merge whose note says "Not seen in a client" with no later "Client look" naming it
(the owner's "Build it" on n1212b-idea-owed-looks-tool, 2026-12-12). Reads PROGRESS.md's entries and the unfolded
docs/progress/*.md notes, so the owed list at a stretch's end comes without a hand audit.

    python3 tools/owed_looks.py [--since YYYY-MM-DD] [--root DIR]

An entry is a `## ` heading ending "(DATE, SLUG)" (or "## SLUG: title (DATE)" in the archived part); a note in
docs/progress/ is its file name, dated today. A "Not seen in a client" line owes a look for the slugs it names in
backticks (only known slugs count), or for its own entry when it names none; a "Client look" line pays it the same
way. Entries are read oldest first, and within one entry a not-seen beats a look, since such a line marks a part
left unseen. Prints one line per owed slug, oldest first, then a count; exit 0 either way.
"""
import argparse
import datetime
import os
import re
import sys

HEAD = re.compile(r'^## (?:(?P<pre>[a-z0-9][a-z0-9-]*): .*?\((?P<d1>\d{4}-\d{2}-\d{2})[^)]*\)'
                  r'|.*\((?P<d2>\d{4}-\d{2}-\d{2}), (?P<post>[a-z0-9][a-z0-9-]*)\))\s*$')
# A mark opens its line (after a bullet or bold) or a sentence: "Client look:" or "Not seen in a client:".
MARK = re.compile(r'(?:^[-*\s]*|[.;]\s+)(Client look|Not seen in a client)\s*:')
# A not-seen whose reason says nothing is there to see owes no look: a tool, docs, a test, the server alone.
NOTHING = re.compile(r"no (player|text a player|change is meant|game)|nothing (a player|is drawn|to see)|docs\b|\btools?\b|\btests?\b|"
                     r"test[- ](code|harness|only)|server[- ](only|side)|\bCI\b|script|debug (command|readout)|chat (line|readout)|"
                     r"Mission Control|recorder|not player-visible|\bpage\b|server command|nothing (new|drawn)|no screen|no (client )?text|unchanged|"
                     r"tags\b|pure math", re.I)
TICKED = re.compile(r'`([a-z0-9][a-z0-9-]*)`')


def entries(text):
    """(date, slug, lines) for each entry of a PROGRESS.md-like text, in file order."""
    out, cur = [], None
    for line in text.splitlines():
        m = HEAD.match(line)
        if m:
            cur = (m.group('d1') or m.group('d2'), m.group('pre') or m.group('post'), [])
            out.append(cur)
        elif line.startswith('## '):
            cur = None
        elif cur is not None:
            cur[2].append(line)
    return out


def owed(all_entries, since=None):
    """{slug: (date, line)} of the looks still owed. all_entries: (date, slug, lines), any order."""
    known = {slug for _, slug, _ in all_entries}
    state = {}
    # A batch look (an entry whose "Client look" names another entry's slug) is read after the other entries of its date, so it pays what
    # they owe whichever comes first in the file (look-1212c sorted before station-reach, the look it paid).
    order = sorted(range(len(all_entries)), key=lambda i: (all_entries[i][0], pays_others(all_entries[i], known), i))
    for i in order:
        date, slug, lines = all_entries[i]
        marks = {}
        for line in lines:
            found = list(MARK.finditer(line))
            before = [slug]
            for n, m in enumerate(found):
                seg = line[m.end():found[n + 1].start() if n + 1 < len(found) else len(line)]
                head = seg.split(':', 1)[0]
                named = [s for s in TICKED.findall(head) if s in known] or before
                before = named
                k = 'owe' if m.group(1).startswith('Not') else 'pay'
                if k == 'owe' and named == [slug] and NOTHING.search(seg[:120]):
                    continue
                for s in named:
                    if k == 'owe':
                        marks[s] = ('owe', line.strip())
                    elif marks.get(s, ('',))[0] != 'owe':
                        marks[s] = ('pay', line.strip())
        for s, (k, line) in marks.items():
            if k == 'owe':
                state[s] = (date, line)
            else:
                state.pop(s, None)
    return {s: v for s, v in state.items() if since is None or v[0] >= since}


def pays_others(entry, known):
    """Whether an entry's "Client look" marks name a known slug other than its own."""
    _, slug, lines = entry
    for line in lines:
        for m in MARK.finditer(line):
            if m.group(1) == 'Client look':
                head = line[m.end():].split(':', 1)[0]
                if any(s in known and s != slug for s in TICKED.findall(head)):
                    return True
    return False


def read(root, today):
    with open(os.path.join(root, 'PROGRESS.md'), encoding='utf-8') as f:
        found = entries(f.read())
    notes = os.path.join(root, 'docs', 'progress')
    for name in sorted(os.listdir(notes)) if os.path.isdir(notes) else []:
        if name.endswith('.md') and name != 'README.md':
            with open(os.path.join(notes, name), encoding='utf-8') as f:
                found.append((today, name[:-3], f.read().splitlines()))
    return found


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    ap.add_argument('--since', help='only looks owed from this date (YYYY-MM-DD)')
    ap.add_argument('--root', default=os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
    args = ap.parse_args(argv)
    today = datetime.date.today().isoformat()
    left = owed(read(args.root, today), args.since)
    for slug, (date, line) in sorted(left.items(), key=lambda kv: (kv[1][0], kv[0])):
        print(f'{date} {slug}: {line[:160]}')
    print(f'{len(left)} owed client look(s)' + (f' since {args.since}' if args.since else ''))
    return 0


if __name__ == '__main__':
    sys.exit(main())
