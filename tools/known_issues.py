#!/usr/bin/env python3
"""Builds docs/known-issues.md from docs/known-issues/, one file per known issue, so two branches that each fix or add an issue never
edit the same lines (the owner, 2026-11-28: every sweep branch edited the one list, and each ship after the first stopped on a merge).

    python3 tools/known_issues.py            write docs/known-issues.md
    python3 tools/known_issues.py --check    fail if docs/known-issues.md is not what the files make (tools/verify.sh runs this)
    python3 tools/known_issues.py --new SLUG "AREA" "TEXT"
                                             write a new issue's file and the list again (the owner's idea n1128f-ki-new)

--new writes docs/known-issues/SLUG.md (SLUG-2.md and on when that is taken): the area line, a blank line and TEXT ending with
(`SLUG`, today's date), then builds the list. SLUG is the PR's slug; AREA must be one of the open headings of _layout.md with a
"<!-- issues -->" line, not one under "Fixed since" (a wrong one is refused with the list of open ones). It prints the file's path.

An issue's file is docs/known-issues/NAME.md: a first line "area: " and the heading of its area as docs/known-issues/_layout.md has it,
a blank line, then the issue, one paragraph (its lines are joined). The issues that were lines of the list when it was split are
named for their line, L17.md and so on; a new one is named for the slug of the PR that adds it (two in one PR: SLUG-2.md). A PR that
fixes an issue deletes its file; one that narrows it edits the file. docs/known-issues/_layout.md holds the rest of the page: its
header, its headings in order and their opening lines, each heading's issues going where its "<!-- issues -->" line is. In an area the
L files come first by number, then the others by name. Never edit docs/known-issues.md itself: the next build writes over it, and
tools/ship.sh builds it again after merging main.
"""
import datetime
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FOLDER = os.path.join(ROOT, 'docs', 'known-issues')
LAYOUT = os.path.join(FOLDER, '_layout.md')
OUT = os.path.join(ROOT, 'docs', 'known-issues.md')
MARK = '<!-- issues -->'
# Where the build writes how many issues are open now (the owner's answer n1201a-p-ki-tidy: the header's "189 open" was the 11-18
# triage's count and went stale).
COUNT = '<!-- count -->'
HEADING = re.compile(r'^(#{2,3}) (.+)$')
NAME = re.compile(r'^[A-Za-z0-9][A-Za-z0-9_.-]*\.md$')


class Bad(Exception):
    """A file the list can't be built from, with what is wrong with it."""


def read_issue(path):
    """(area, text) of one issue's file."""
    with open(path, encoding='utf-8-sig') as f:
        lines = f.read().replace('\r\n', '\n').split('\n')
    if not lines or not lines[0].startswith('area: '):
        raise Bad(f'{os.path.relpath(path, ROOT)}: the first line is not "area: " and its area')
    area = lines[0][len('area: '):].strip()
    rest = lines[1:]
    if rest and rest[0].strip():
        raise Bad(f'{os.path.relpath(path, ROOT)}: no blank line after the area line')
    body = [line.strip() for line in rest]
    while body and not body[-1]:
        body.pop()
    while body and not body[0]:
        body.pop(0)
    if '' in body:
        raise Bad(f'{os.path.relpath(path, ROOT)}: a second paragraph; an issue is one paragraph, one line of the list')
    text = ' '.join(body)
    if not text:
        raise Bad(f'{os.path.relpath(path, ROOT)}: no issue after the area line')
    if text.startswith('- '):
        raise Bad(f'{os.path.relpath(path, ROOT)}: the issue starts with "- "; the list adds that')
    return area, text


def order(name):
    """L files by number first, then the rest by name."""
    found = re.match(r'^L(\d+)\.md$', name)
    return (0, int(found.group(1)), name) if found else (1, 0, name)


def issues():
    """{area: [(name, text)]} from the folder, each area in its order."""
    out = {}
    for name in sorted(os.listdir(FOLDER), key=order):
        # _layout.md and other notes start with "_"; a dotfile or an editor's backup is no one's issue. Any other name must be NAME, so
        # an issue saved as SLUG.MD or SLUG.txt is refused rather than left out of the list without a word.
        if name.startswith(('_', '.')) or name.endswith('~'):
            continue
        if not NAME.match(name):
            raise Bad(f'docs/known-issues/{name}: an issue\'s file is NAME.md, the name only letters, digits, "-", "_" and "."')
        area, text = read_issue(os.path.join(FOLDER, name))
        out.setdefault(area, []).append((name[:-3], text))
    return out


def build():
    """The text of docs/known-issues.md."""
    with open(LAYOUT, encoding='utf-8-sig') as f:
        layout = f.read().replace('\r\n', '\n').split('\n')
    found = issues()
    areas = []
    marked = set()
    out = []
    area = None
    fixed = False
    counted = {'open': 0, 'look': 0, 'fixed': 0}
    count_at = None
    for line in layout:
        if line.strip() == COUNT:
            if count_at is not None:
                raise Bad(f'docs/known-issues/_layout.md: two "{COUNT}" lines')
            count_at = len(out)
            out.append(line)
            continue
        heading = HEADING.match(line)
        if heading:
            area = (heading.group(2) or "").strip()
            if area in areas:
                raise Bad(f'docs/known-issues/_layout.md: the heading "{area}" is there twice')
            areas.append(area)
            if heading.group(1) == '##':
                fixed = area.startswith('Fixed since')
        if line.strip() == MARK:
            if area is None:
                raise Bad(f'docs/known-issues/_layout.md: a "{MARK}" line before any heading')
            if area in marked:
                raise Bad(f'docs/known-issues/_layout.md: two "{MARK}" lines under "{area}"')
            marked.add(area)
            listed = found.pop(area, [])
            counted['fixed' if fixed else 'look' if area.startswith('Still to look at') else 'open'] += len(listed)
            for name, text in listed:
                # What was fixed by the split's day is kept as it was; a fix since deletes its issue's file, so nothing new goes there.
                if fixed and not re.match(r'^L\d+$', name):
                    raise Bad(f'docs/known-issues/{name}.md: its area "{area}" is under "Fixed since", the record kept from the split; '
                              'a fix deletes its issue\'s file instead, and a new issue goes under an open area')
                out.append(f'- {text} ([{name}](known-issues/{name}.md))')
            continue
        out.append(line)
    if found:
        names = ', '.join(f'{name} ("{area}")' for area, listed in found.items() for name, _ in listed)
        raise Bad(f'no heading of docs/known-issues/_layout.md with a "{MARK}" line is the area of: {names}. The areas are: '
                  + '; '.join(areas))
    if count_at is not None:
        out[count_at] = (f"**{counted['open'] + counted['look']} open now** (written by the build): {counted['open']} issues, and "
                         f"{counted['look']} things still to look at in a running game; {counted['fixed']} fixed ones are kept as a "
                         "record at the end.")
    return '\n'.join(out)


def open_areas():
    """The headings of _layout.md a new issue can go under: those with a "<!-- issues -->" line, not under "Fixed since"."""
    with open(LAYOUT, encoding='utf-8-sig') as f:
        layout = f.read().replace('\r\n', '\n').split('\n')
    out = []
    area = None
    fixed = False
    for line in layout:
        heading = HEADING.match(line)
        if heading:
            area = heading.group(2).strip()
            if heading.group(1) == '##':
                fixed = area.startswith('Fixed since')
        elif line.strip() == MARK and area is not None and not fixed:
            out.append(area)
    return out


def new(slug, area, text):
    """Writes a new issue's file for the PR slug, under area, and the list; returns 0 with its path printed, else 1 or 2."""
    if not re.match(r'^[a-z0-9][a-z0-9-]*$', slug):
        print(f'known_issues: "{slug}" is not a PR slug (lower-case letters, digits and "-")', file=sys.stderr)
        return 2
    areas = open_areas()
    if area not in areas:
        print(f'known_issues: "{area}" is not an open area of docs/known-issues/_layout.md. The open ones: ' + '; '.join(areas), file=sys.stderr)
        return 2
    text = ' '.join(text.split())
    if not text:
        print('known_issues: no issue to write', file=sys.stderr)
        return 2
    if text.startswith('- '):
        print('known_issues: the issue starts with "- "; the list adds that', file=sys.stderr)
        return 2
    name = f'{slug}.md'
    n = 1
    while os.path.exists(os.path.join(FOLDER, name)):
        n += 1
        name = f'{slug}-{n}.md'
    today = os.environ.get('VR_TODAY') or datetime.date.today().isoformat()
    path = os.path.join(FOLDER, name)
    with open(path, 'w', encoding='utf-8') as f:
        f.write(f'area: {area}\n\n{text} (`{slug}`, {today})\n')
    try:
        listed = build()
    except Bad as bad:
        os.remove(path)
        print(f'known_issues: {bad}; {name} was not kept', file=sys.stderr)
        return 1
    with open(OUT, 'w', encoding='utf-8') as f:
        f.write(listed)
    print(os.path.relpath(path, ROOT))
    return 0


def main(argv):
    if len(argv) > 1 and argv[1] in ('-h', '--help'):
        print((__doc__ or "").strip())
        return 0
    if len(argv) > 1 and argv[1] == '--new':
        if len(argv) != 5:
            print('known_issues: --new takes SLUG "AREA" "TEXT"', file=sys.stderr)
            return 2
        return new(argv[2], argv[3], argv[4])
    if len(argv) > 2 or (len(argv) == 2 and argv[1] != '--check'):
        print('known_issues: takes no argument but --check or --new (-h says how it works)', file=sys.stderr)
        return 2
    try:
        text = build()
    except Bad as bad:
        print(f'known_issues: {bad}', file=sys.stderr)
        return 1
    if len(argv) == 2:
        if not os.path.exists(OUT):
            print('known_issues: there is no docs/known-issues.md: run python3 tools/known_issues.py', file=sys.stderr)
            return 1
        with open(OUT, encoding='utf-8') as f:
            if f.read() != text:
                print('known_issues: docs/known-issues.md is not what docs/known-issues/ makes. Edit the files in docs/known-issues/, never '
                      'the list, then run python3 tools/known_issues.py', file=sys.stderr)
                return 1
        return 0
    with open(OUT, 'w', encoding='utf-8') as f:
        f.write(text)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
