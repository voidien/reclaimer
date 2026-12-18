#!/usr/bin/env python3
"""Builds docs/found-scripts.md, the index of the found CC scripts (the old programs the earlier AIs left, CC track item 11), from the
scripts themselves, so a new script is never written into the docs by hand (n1201c-found-scripts-index).

    python3 tools/found_scripts.py            write docs/found-scripts.md
    python3 tools/found_scripts.py --check    fail if docs/found-scripts.md is not what the scripts make, or if the table of programs in
                                              docs/CC_PERIPHERALS.md ("Old programs") disagrees with them (tools/verify.sh runs this)

Every fact in the index is read, none is kept by hand:
- the kind, the log's order and the program's name: from the file's place, data/<ns>/found_scripts/<kind ns>/<kind path>/<order>/<name>.lua
  (the place relic/FoundScripts reads);
- the log's title: from the script's lore comment, its line `Saved with the log called "TITLE"` (FoundScriptsLoreTest pins that line
  against the log itself);
- whether it is broken on purpose, and its bug: from the name of its side-by-side test in LuaProgramsTest,
  `<program>IsBrokenOnPurposeBy<TheBug>And...` (the unfixed and the mended file run on CC's VM). A broken script has that test,
  so its name is where the bug is written down once.

The check of docs/CC_PERIPHERALS.md holds its hand-written table (each program's arguments and what it does, which only that table has) to
the scripts: one row a program, its kind and log as the index says, and "Broken on purpose" in the rows of the broken ones only.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SCRIPTS = 'src/main/resources/data'
TESTS = 'src/test/java/com/voidreclaimer/compat/cc/LuaProgramsTest.java'
INDEX = 'docs/found-scripts.md'
PERIPHERALS = 'docs/CC_PERIPHERALS.md'
OURS = 'void_reclaimer'
NAME = re.compile(r'[a-z0-9_-]+\.lua')
TITLE = re.compile(r'^--.*Saved with the log called "([^"]+)"')
BROKEN = re.compile(r'void (\w+?)IsBrokenOnPurpose(\w*?)And(?=[A-Z])')
CC_HEADER = '| Kind and log | Program | What it does |'
CC_KIND = re.compile(r'^(.+), (\d+) "([^"]+)"$')
CC_PROGRAM = re.compile(r'^`([a-z0-9_-]+)[^`]*`$')


class Bad(Exception):
    pass


def kebab(camel):
    """fuelGauge -> fuel-gauge: a test's start back to the program's name."""
    return re.sub(r'([A-Z])', lambda m: '-' + m.group(1).lower(), camel)


def words(camel):
    """ByATypedNumberKeptAsText -> a typed number kept as text."""
    return ' '.join(w.lower() for w in re.findall(r'[A-Z][a-z0-9]*|[a-z0-9]+', camel))


def scripts(root=ROOT):
    """Every found script in the mod's own data, by kind, then log, then name: dicts of kind, order, name, title and file."""
    found = []
    for file in sorted((root / SCRIPTS).glob('*/found_scripts/**/*.lua')):
        rel = file.relative_to(root / SCRIPTS).parts  # ns, found_scripts, kind ns, kind path..., order, name
        where = file.relative_to(root).as_posix()
        if len(rel) < 6 or not NAME.fullmatch(rel[-1]) or not rel[-2].isdigit() or rel[-2] != str(int(rel[-2])) or int(rel[-2]) < 1:
            raise Bad(f'{where} is not placed as a found script: found_scripts/<kind namespace>/<kind path>/<log order from 1>/<name>.lua')
        kind = rel[2] + ':' + '/'.join(rel[3:-2])
        title = None
        for line in file.read_text(encoding='utf-8').splitlines()[:6]:
            m = TITLE.match(line)
            if m:
                title = m.group(1)
                break
        if title is None:
            raise Bad(f'{where}: no lore line naming its log (`-- Saved with the log called "TITLE"` in its first lines)')
        found.append({'kind': kind, 'order': int(rel[-2]), 'name': rel[-1][:-4], 'title': title, 'file': where})
    found.sort(key=lambda s: (s['kind'], s['order'], s['name']))
    return found


def bugs(root=ROOT):
    """Program name -> its bug, from the names of LuaProgramsTest's side-by-side tests."""
    out = {}
    for start, rest in BROKEN.findall((root / TESTS).read_text(encoding='utf-8')):
        if not rest.startswith('By') or len(rest) == 2:
            raise Bad(f'{TESTS}: {start}IsBrokenOnPurpose{rest}... does not name its bug: '
                      f'{start}IsBrokenOnPurposeBy<TheBug>And...')
        out[kebab(start)] = words(rest[2:])
    return out


def shown_kind(kind):
    return kind.split(':', 1)[1] if kind.startswith(OURS + ':') else kind


def build(root=ROOT):
    found = scripts(root)
    broken = bugs(root)
    names = {s['name'] for s in found}
    gone = sorted(set(broken) - names)
    if gone:
        raise Bad(f'{TESTS} tests a broken script that is not in the data: {", ".join(gone)}')
    rows = [
        f'| {shown_kind(s["kind"])} | {s["order"]} "{s["title"]}" | `{s["name"]}` | '
        + (f'yes | {broken[s["name"]]} |' if s['name'] in broken else 'no | |')
        for s in found]
    lines = [
        '# Found scripts',
        '',
        'Built by `python3 tools/found_scripts.py` from the scripts; do not edit by hand (`--check`, run by `tools/verify.sh`, fails when it',
        'is stale). The old programs the earlier AIs left (CC track item 11, `docs/design/ships-and-stations.md`), each on the disks of its kind',
        'once its log is decoded. The kind, log and program come from the file\'s place, the log\'s title from the script\'s lore comment, and',
        'the bug from the name of its side-by-side test in `LuaProgramsTest` (`<program>IsBrokenOnPurposeBy<TheBug>And...`). What',
        'each one does and takes: `docs/CC_PERIPHERALS.md`, "Old programs".',
        '',
        f'{len(found)} scripts, {sum(1 for s in found if s["name"] in broken)} of them broken on purpose, for the player to mend.',
        '',
        '| Kind | Log | Program | Broken on purpose | The bug |',
        '|---|---|---|---|---|',
        *rows,
        '',
    ]
    return '\n'.join(lines), found, broken


def check_peripherals(found, broken, root=ROOT):
    """What is wrong with the hand-written table in CC_PERIPHERALS.md, as lines; empty when it agrees with the scripts."""
    text = (root / PERIPHERALS).read_text(encoding='utf-8').splitlines()
    if CC_HEADER not in text:
        return [f'{PERIPHERALS}: no table headed "{CC_HEADER}"']
    rows = []
    for line in text[text.index(CC_HEADER) + 2:]:
        if not line.startswith('|'):
            break
        rows.append(line)
    problems = []
    seen = {}
    for row in rows:
        cells = [c.strip() for c in row.strip('|').split(' | ')]
        kind, program = (CC_KIND.match(cells[0]) if cells else None), (CC_PROGRAM.match(cells[1]) if len(cells) > 1 else None)
        if not kind or not program:
            problems.append(f'{PERIPHERALS}: a row that does not read as `kind, N "Log"` | `program ...`: {row[:80]}')
            continue
        seen.setdefault(program.group(1), []).append((kind.group(1), int(kind.group(2)), kind.group(3), 'Broken on purpose' in row))
    for s in found:
        mine = seen.pop(s['name'], [])
        if len(mine) != 1:
            problems.append(f'{PERIPHERALS}: `{s["name"]}` has {len(mine)} rows, not 1')
            continue
        kind, order, title, marked = mine[0]
        if (kind, order, title) != (shown_kind(s['kind']), s['order'], s['title']):
            problems.append(f'{PERIPHERALS}: `{s["name"]}` is on {kind}, {order} "{title}"; the script is on '
                            f'{shown_kind(s["kind"])}, {s["order"]} "{s["title"]}"')
        if marked != (s['name'] in broken):
            problems.append(f'{PERIPHERALS}: `{s["name"]}` ' + ('says "Broken on purpose", but LuaProgramsTest has no side-by-side test of it'
                                                       if marked else 'is broken on purpose (LuaProgramsTest), but its row does not say "Broken on purpose"'))
    for name in sorted(seen):
        problems.append(f'{PERIPHERALS}: a row for `{name}`, which is no found script')
    return problems


def main(argv, root=ROOT):
    if len(argv) > 1 and argv[1] in ('-h', '--help'):
        print((__doc__ or '').strip())
        return 0
    try:
        text, found, broken = build(root)
    except Bad as bad:
        print(f'found_scripts: {bad}', file=sys.stderr)
        return 1
    if len(argv) > 1 and argv[1] == '--check':
        index = root / INDEX
        problems = check_peripherals(found, broken, root)
        if not index.exists() or index.read_text(encoding='utf-8') != text:
            problems.insert(0, f'{INDEX} is not what the scripts make: run python3 tools/found_scripts.py')
        for p in problems:
            print(f'found_scripts: {p}', file=sys.stderr)
        return 1 if problems else 0
    if len(argv) > 1:
        print(f'found_scripts: unknown argument {argv[1]} (--check, or none)', file=sys.stderr)
        return 2
    (root / INDEX).write_text(text, encoding='utf-8')
    print(f'wrote {INDEX}: {len(found)} scripts, {sum(1 for s in found if s["name"] in broken)} broken on purpose')
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv))
