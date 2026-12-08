#!/usr/bin/env python3
"""A read-only report of every Create, TFMG, Crafts & Additions and Create Propulsion id our code and data use (IDEA-006, the
owner's ask of 2026-12-07: know what we already share before any adapter or recipe, so nothing is duplicated).

    python3 tools/integration_report.py              every namespace, grouped by use, each id with its count
    python3 tools/integration_report.py --ns tfmg    one namespace
    python3 tools/integration_report.py --files      each id's files too
    python3 tools/integration_report.py --top 0      every id of a use, not the 12 most named
    python3 tools/integration_report.py --machines   our machines beside theirs (docs/design/ships-and-stations.md)

It scans src/main (Java and resources) and src/generated. A use is the kind of place an id is named in: a recipe's type, a recipe,
a tag, a data map, a loot table, a model or texture, or Java code. It reads ids written whole (`create:shaft`), so Java that
builds one from two strings is not counted."""
import argparse
import os
import re
import sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
SOURCES = [os.path.join('src', 'main'), os.path.join('src', 'generated')]
NAMESPACES = ('create', 'tfmg', 'createaddition', 'createpropulsion')
DESIGN = os.path.join(ROOT, 'docs', 'design', 'ships-and-stations.md')
MACHINES_HEADING = '### Machines, ours and theirs'
EXTENSIONS = ('.java', '.json', '.mcmeta', '.toml')

ID = re.compile(r'(?<![a-z0-9_.:-])(#?)(%s):([a-z0-9_./-]+)' % '|'.join(NAMESPACES))
RECIPE_TYPE = re.compile(r'"type"\s*:\s*"$')
USES = ['recipe type', 'recipe', 'tag', 'data map', 'loot table', 'model or texture', 'other data', 'code']


def use_of(path, before):
    """The kind of place an id is named in, from its file and the text of its line before it."""
    parts = path.replace(os.sep, '/')
    if parts.endswith('.java'):
        return 'code'
    if '/recipe/' in parts:
        return 'recipe type' if RECIPE_TYPE.search(before) else 'recipe'
    if '/tags/' in parts:
        return 'tag'
    if '/data_maps/' in parts:
        return 'data map'
    if '/loot_table/' in parts:
        return 'loot table'
    if '/models/' in parts or '/textures/' in parts or '/blockstates/' in parts:
        return 'model or texture'
    return 'other data'


def scan(root=ROOT, sources=SOURCES):
    """{(namespace, use): {id: {file: count}}} over every file the sources hold."""
    found = defaultdict(lambda: defaultdict(lambda: defaultdict(int)))
    for source in sources:
        base = os.path.join(root, source)
        for folder, dirs, files in os.walk(base):
            dirs[:] = sorted(d for d in dirs if d != '.cache')
            for name in sorted(files):
                if not name.endswith(EXTENSIONS):
                    continue
                path = os.path.join(folder, name)
                try:
                    with open(path, encoding='utf-8') as handle:
                        lines = handle.readlines()
                except (OSError, UnicodeDecodeError):
                    continue
                shown = os.path.relpath(path, root)
                for line in lines:
                    for match in ID.finditer(line):
                        hash_, ns, rest = match.groups()
                        rest = rest.rstrip('./-')
                        if not rest:
                            continue
                        use = use_of(shown, line[:match.start()])
                        found[(ns, use)][hash_ + ns + ':' + rest][shown] += 1
    return found


def machines(path=DESIGN):
    """The machine comparison under MACHINES_HEADING, as written in the design doc, or None."""
    try:
        with open(path, encoding='utf-8') as handle:
            lines = handle.read().split('\n')
    except OSError:
        return None
    for i, line in enumerate(lines):
        if line.strip().startswith(MACHINES_HEADING):
            out = [line]
            for rest in lines[i + 1:]:
                if rest.startswith('#'):
                    break
                out.append(rest)
            return '\n'.join(out).rstrip()
    return None


def report(found, namespaces=NAMESPACES, files=False, top=0):
    out = []
    for ns in namespaces:
        uses = [(use, found[(ns, use)]) for use in USES if (ns, use) in found]
        total = sum(sum(sum(f.values()) for f in ids.values()) for _, ids in uses)
        distinct = len({i for _, ids in uses for i in ids})
        out.append('%s: %d distinct ids, %d mentions' % (ns, distinct, total))
        for use, ids in uses:
            out.append('  %s (%d):' % (use, len(ids)))
            ranked = sorted(ids, key=lambda k: (-sum(ids[k].values()), k))
            for ident in ranked[:top] if top > 0 else ranked:
                where = ids[ident]
                out.append('    %-48s %3d in %d file%s' % (ident, sum(where.values()), len(where), '' if len(where) == 1 else 's'))
                if files:
                    for name in sorted(where):
                        out.append('        %s' % name)
            if 0 < top < len(ranked):
                out.append('    ... and %d more (--top 0 for all)' % (len(ranked) - top))
        out.append('')
    return '\n'.join(out).rstrip() + '\n'


def main(argv=None):
    parser = argparse.ArgumentParser(description="Every Create, TFMG, Crafts & Additions and Propulsion id our code and data use.")
    parser.add_argument('--ns', choices=NAMESPACES, action='append', help='only these namespaces (again for more)')
    parser.add_argument('--files', action='store_true', help="list each id's files")
    parser.add_argument('--top', type=int, default=12, help='ids shown per use, most named first (0: all)')
    parser.add_argument('--machines', action='store_true', help='print our machines beside theirs, from the design doc')
    parser.add_argument('--root', default=ROOT)
    args = parser.parse_args(argv)
    if args.machines:
        table = machines(os.path.join(args.root, 'docs', 'design', 'ships-and-stations.md'))
        if table is None:
            print('No "%s" section in docs/design/ships-and-stations.md.' % MACHINES_HEADING)
            return 1
        print(table)
        return 0
    sys.stdout.write(report(scan(args.root), tuple(args.ns or NAMESPACES), args.files, args.top))
    return 0


if __name__ == '__main__':
    sys.exit(main())
