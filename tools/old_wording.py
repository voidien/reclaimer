#!/usr/bin/env python3
"""Looks for wording a branch retired that is still in the docs (the owner's idea n1203s-i-ship-old-wording, 2026-12-03).

When a rule addons rely on changes, its old words can stay in another doc: escape-veto-high moved our death listeners from HIGHEST to
HIGH, and its reviewer found two copies of "highest priority" and "first in line" left in docs/design/ that the builder had missed.
So a progress note names the words its branch retired, on a line of their own:

    Old wording: "highest priority"; "first in line"

and this looks for each one, case aside and across line breaks (a javadoc's leading "*" too), in docs/design/, the docs/*.md files and
the javadocs under src/main/java/com/voidreclaimer/api/, printing FILE:LINE for each copy left. A branch that rewords
docs/design/extension-points.md or an api/ javadoc (removes a line of it) and whose note has no such line gets a hint to add one;
"Old wording: none." says there is nothing to look for. It warns and never refuses: the exit status is 0 whatever it finds.

    python3 tools/old_wording.py [BASE]          the notes this branch adds or changes since BASE (origin/main), as tools/ship.sh runs it
    python3 tools/old_wording.py --phrase TEXT   look for TEXT (the flag may repeat), with no notes and no git
"""
import glob
import os
import re
import subprocess
import sys

# At a line's start, bare, as a bullet or bold: a mention inside a sentence (a note describing this tool) is not one.
LABEL = re.compile(r'^\s*(?:[-*]\s+)?(?:\*\*|__)?Old wording:(?:\*\*|__)?\s*(.*)')
QUOTED = re.compile(r'"([^"]+)"|“([^”]+)”')
NONE = re.compile(r'^\W*none\b', re.IGNORECASE)
API = 'src/main/java/com/voidreclaimer/api/'
EXTENSION_POINTS = 'docs/design/extension-points.md'
# Between two words of a phrase: white space, a line break, and on the next line a javadoc's "*" or a "//" or a Markdown quote's ">".
GAP = r'\s+(?:(?:\*+|//+|>)\s*)?'


def searched():
    """The files to look in: docs/design/ (all of it), the Markdown files right in docs/, and the Java files under api/."""
    files = glob.glob('docs/design/**/*.md', recursive=True) + glob.glob('docs/*.md')
    files += glob.glob(API + '**/*.java', recursive=True)
    return sorted(set(files))


def pattern(phrase):
    words = phrase.split()
    return re.compile(GAP.join(re.escape(w) for w in words), re.IGNORECASE) if words else None


def copies(phrase, files):
    """(file, line, the line's text) for each line holding a copy of the phrase."""
    found = []
    rx = pattern(phrase)
    if rx is None:
        return found
    for path in files:
        try:
            with open(path, encoding='utf-8') as f:
                text = f.read()
        except (OSError, UnicodeDecodeError):
            continue
        lines = text.split('\n')
        for m in rx.finditer(text):
            n = text.count('\n', 0, m.start()) + 1
            if not found or found[-1][:2] != (path, n):
                found.append((path, n, lines[n - 1].strip()))
    return found


def read_label(text):
    """(seen, phrases, bare): whether a note has an Old wording line, the quoted phrases on such lines, and the lines that quote
    nothing and do not say none."""
    seen, phrases, bare = False, [], []
    for line in text.split('\n'):
        m = LABEL.match(line)
        if not m:
            continue
        seen = True
        rest = m.group(1)
        quoted = [a or b for a, b in QUOTED.findall(rest)]
        if quoted:
            phrases += [q for q in quoted if q.strip() and q not in phrases]
        elif not NONE.match(rest.strip('*_ ')):
            bare.append(line.strip())
    return seen, phrases, bare


def git(*args):
    return subprocess.run(['git', *args], capture_output=True, text=True).stdout


def branch_notes(base):
    names = git('diff', '--name-only', '--diff-filter=AM', base + '...HEAD', '--', 'docs/progress/*.md').split()
    return [n for n in names if not n.endswith('/README.md') and os.path.isfile(n)]


def rewords(base):
    """The files where this branch removes a line of extension-points.md or a comment line of an api/ Java file."""
    diff = git('diff', '-U0', '--no-renames', base + '...HEAD', '--', EXTENSION_POINTS, API)
    hit, path = [], None
    for line in diff.split('\n'):
        if line.startswith('--- '):
            path = line[6:] if line.startswith('--- a/') else None
            continue
        if not line.startswith('-') or path is None or path in hit:
            continue
        body = line[1:].strip()
        if not body:
            continue
        if path.endswith('.java') and not body.startswith(('*', '/*', '//')):
            continue
        hit.append(path)
    return hit


def report(phrases, files, out):
    left = 0
    for phrase in phrases:
        for path, n, text in copies(phrase, files):
            left += 1
            out.append(f'warning: old wording "{phrase}" is still in {path}:{n}: {text[:160]}')
    return left


def main(argv):
    out = []
    if argv and argv[0] in ('-h', '--help'):
        print(__doc__.strip())
        return 0
    if argv and argv[0] == '--phrase':
        phrases, rest = [], list(argv)
        while rest:
            if rest[0] != '--phrase' or len(rest) < 2:
                print('usage: python3 tools/old_wording.py [BASE] | --phrase TEXT [--phrase TEXT ...]', file=sys.stderr)
                return 2
            phrases.append(rest[1])
            rest = rest[2:]
        left = report(phrases, searched(), out)
        out.append(f'{left} cop{"y" if left == 1 else "ies"} of {len(phrases)} phrase(s) found.')
        print('\n'.join(out))
        return 0
    if len(argv) > 1 or (argv and argv[0].startswith('-')):
        print('usage: python3 tools/old_wording.py [BASE] | --phrase TEXT [--phrase TEXT ...]', file=sys.stderr)
        return 2
    base = argv[0] if argv else 'origin/main'
    seen, phrases, bare = False, [], []
    for note in branch_notes(base):
        with open(note, encoding='utf-8') as f:
            s, p, b = read_label(f.read())
        seen |= s
        phrases += [x for x in p if x not in phrases]
        bare += [f'{note}: {x}' for x in b]
    for line in bare:
        out.append(f'warning: an Old wording line quotes no words, so nothing was looked for ({line[:160]}): '
                   'write them in double quotes, Old wording: "old words"; "more", or "Old wording: none."')
    left = report(phrases, searched(), out)
    if left:
        out.append(f'Reword or remove each copy above, or say in the note why it stays ({left} left; '
                   'docs/progress/README.md, "Old wording").')
    if not seen:
        changed = rewords(base)
        if changed:
            out.append(f'hint: this branch rewords {", ".join(changed[:3])} and its progress note has no "Old wording:" line. If a rule '
                       'addons rely on changed, name the words it retired, Old wording: "old words"; "more", and tools/ship.sh looks for '
                       'copies left in the docs; "Old wording: none." says there are none.')
    if out:
        print('\n'.join(out))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
