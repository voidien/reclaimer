#!/usr/bin/env python3
"""The look guard: tools/ship.sh runs the look regression check (tools/client-test/look-regress.sh check) on a merge that touches client
rendering or assets, and moves the baseline on once it lands (the owner's "Build it" on n1216b-idea-look-guard, 2026-12-16).

    python3 tools/look_guard.py due [BASE]                 the files that make the check due, one a line; exit 0 when due, 1 when not
    python3 tools/look_guard.py narrow [BASE]              the looks to shoot when every due file is a screen on the list below, one a
                                                           line (look-regress.sh check PATTERN); exit 1, so the whole check, otherwise
    python3 tools/look_guard.py accepted REPORT NOTE...    with SHIP_LOOKS=accept: exit 0 when the notes' "Looks changed:" lines name every
                                                           look the report has changed or missing, else name the rest and exit 1
    python3 tools/look_guard.py adopt DIR CURRENT REPORT COMMIT [--accept]
                                                           after the landing: the baseline in DIR takes this run's new looks (and, with
                                                           --accept, its changed ones, and drops its missing ones); manifest.json names COMMIT

Due: a file under src/main/java/**/client/** or src/main/resources/assets/** the branch adds, changes, removes or renames, against the
merge base with BASE (default origin/main), in the work tree, untracked files too (so tools/heavy.sh can ask before a ship commits).
src/generated is left out: a new block's model and lang lines show on none of the looks, and most server features carry some.

Not due (the owner's "Build it" on q-dexb5, 2026-12-25): a debug command's own files. That is a class under client/debug/ that nothing
drawing reaches (no class outside client/debug/ names it, or names a debug class that does; ClientResetEvents, where the /vrclient commands
are registered, does not count), and ClientResetEvents itself when every line changed in it is a comment or registers a debug class.

Narrow (the owner's "Build it" on n1219b-idea-look-narrow, 2026-12-19): a branch whose due files are all screens on SCREENS shoots only
their looks (a bare screen name takes its states too). A screen is on the list only when no other client class names it, so a change to
it shows on its own looks alone; any other due file (a shared class, an asset, lang) means the whole check.

A look the check finds the same keeps its baseline picture, so changes under the tolerance cannot pile up unseen across merges.
"""
import fnmatch
import json
import os
import re
import shutil
import subprocess
import sys
import time

GLOBS = ('src/main/java/*/client/*', 'src/main/resources/assets/*')
STATUS = re.compile(r'^(changed|missing|new|same)\s+(\S+)')
NAMED = re.compile(r'Looks changed:(.*)$')


def git(*args):
    return subprocess.run(['git', *args], capture_output=True, text=True).stdout


# Screen class -> its looks. Only screens no other class under client/ names (checked 2026-12-19); the Replicator is left out, since
# other screens use its ItemHit and Start, and so is any screen another one draws or opens.
SCREENS = {
    'src/main/java/com/voidreclaimer/client/screen/ArtificialMassScreen.java': ('artificial_mass',),
    'src/main/java/com/voidreclaimer/client/screen/BackupCoreScreen.java': ('backup_core',),
    'src/main/java/com/voidreclaimer/client/screen/MatterExtractorScreen.java': ('matter_extractor',),
    'src/main/java/com/voidreclaimer/client/screen/RepairBayScreen.java': ('repair_bay',),
    'src/main/java/com/voidreclaimer/client/screen/ShellPickerScreen.java': ('shell_picker',),
}


def narrow_looks(files):
    """The looks to shoot for these due files, or [] when one is not on SCREENS (then the whole check runs)."""
    if not files or any(f not in SCREENS for f in files):
        return []
    return sorted({look for f in files for look in SCREENS[f]})


DEBUG = 'src/main/java/com/voidreclaimer/client/debug/'
REGISTERS = 'src/main/java/com/voidreclaimer/client/ClientResetEvents.java'
REGISTER_LINE = re.compile(r'^(//.*|(import|event\.getDispatcher\(\)\.register\(.*)\bcom\.voidreclaimer\.client\.debug\..*;)?$')


def java_words(path):
    try:
        with open(path, encoding='utf-8') as f:
            return set(re.findall(r'\w+', f.read()))
    except OSError:
        return set()


def drawn_debug():
    """The debug classes something outside client/debug/ names, and those they name in turn: a change to one may show."""
    java = git('ls-files', '--cached', '--others', '--exclude-standard', '--', 'src/main/java').splitlines()
    debug = {os.path.basename(n)[:-5]: n for n in java if n.startswith(DEBUG) and n.endswith('.java')}
    reached, todo = set(), [n for n in java if not n.startswith(DEBUG) and n != REGISTERS]
    while todo:
        for name in sorted((java_words(todo.pop()) & debug.keys()) - reached):
            reached.add(name)
            todo.append(debug[name])
    return {debug[name] for name in reached}


def only_registers(split):
    """Whether every line changed in ClientResetEvents since SPLIT is blank, a comment or registers a debug class's command."""
    lines = [l[1:].strip() for l in git('diff', '-U0', split, '--', REGISTERS).splitlines()
             if l[:1] in '+-' and not l.startswith(('+++', '---'))]
    return bool(lines) and all(REGISTER_LINE.match(l) for l in lines)


def without_debug(files, split):
    """FILES less a debug command's own (see "Not due" above). A debug class taken away stays due: what named it is not known here."""
    if not any(f.startswith(DEBUG) or f == REGISTERS for f in files):
        return files
    drawn = drawn_debug()
    return [f for f in files if not (f == REGISTERS and only_registers(split)
                                     or f.startswith(DEBUG) and f.endswith('.java') and os.path.exists(f) and f not in drawn)]


def due_files(base='origin/main'):
    split = git('merge-base', base, 'HEAD').strip()
    if not split:
        return []
    names = git('diff', '--name-only', '--no-renames', split, '--').split()
    names += git('ls-files', '--others', '--exclude-standard').split()
    # fnmatch's * crosses slashes, so "src/main/java/*/client/*" is src/main/java/**/client/**.
    return without_debug(sorted(n for n in set(names) if any(fnmatch.fnmatchcase(n, g) for g in GLOBS)), split)


def read_report(path):
    """{look: status} from look-regress.sh's report.txt."""
    rows = {}
    with open(path) as f:
        for line in f:
            m = STATUS.match(line)
            if m:
                rows[m.group(2)] = m.group(1)
    return rows


def named_looks(texts):
    """The looks a note names on its "Looks changed:" lines, split at commas and spaces, backticks taken off."""
    found = set()
    for text in texts:
        for line in text.splitlines():
            m = NAMED.search(line)
            if m:
                found.update(w.strip('`.;') for w in re.split(r'[,\s]+', m.group(1)) if w.strip('`.;'))
    return found


def unnamed(rows, texts):
    named = named_looks(texts)
    return sorted(look for look, status in rows.items() if status in ('changed', 'missing') and look not in named)


def file_name(look):
    return look.replace(':', '-') + '.png'


def adopt(folder, current, rows, commit, accept=False):
    """Moves the baseline in FOLDER on: new looks always, changed ones and the drop of missing ones only with accept. Returns what moved."""
    listed = os.path.join(folder, 'looks.txt')
    with open(listed) as f:
        looks = [l.strip() for l in f if l.strip()]
    took, dropped = [], []
    for look, status in sorted(rows.items()):
        if status == 'new' or (accept and status == 'changed'):
            src = os.path.join(current, file_name(look))
            if os.path.exists(src):
                shutil.copyfile(src, os.path.join(folder, file_name(look)))
                took.append(look)
                if look not in looks:
                    looks.append(look)
        elif accept and status == 'missing' and look in looks:
            looks.remove(look)
            pic = os.path.join(folder, file_name(look))
            if os.path.exists(pic):
                os.remove(pic)
            dropped.append(look)
    with open(listed, 'w') as f:
        f.write(''.join(l + '\n' for l in looks))
    with open(os.path.join(folder, 'manifest.json'), 'w') as f:
        json.dump({'commit': commit, 'recorded': time.strftime('%Y-%m-%d %H:%M'), 'looks': looks}, f, indent=1)
    return took, dropped


def main(argv):
    if argv and argv[0] == 'due' and len(argv) <= 2:
        files = due_files(*argv[1:])
        for name in files:
            print(name)
        return 0 if files else 1
    if argv and argv[0] == 'narrow' and len(argv) <= 2:
        looks = narrow_looks(due_files(*argv[1:]))
        for look in looks:
            print(look)
        return 0 if looks else 1
    if len(argv) >= 3 and argv[0] == 'accepted':
        texts = []
        for note in argv[2:]:
            with open(note) as f:
                texts.append(f.read())
        rest = unnamed(read_report(argv[1]), texts)
        if rest:
            print(' '.join(rest))
            return 1
        return 0
    if len(argv) in (5, 6) and argv[0] == 'adopt' and argv[5:] in ([], ['--accept']):
        took, dropped = adopt(argv[1], argv[2], read_report(argv[3]), argv[4], accept=len(argv) == 6)
        print('the look baseline now stands at %s%s%s' % (
            argv[4], '; took ' + ', '.join(took) if took else '', '; dropped ' + ', '.join(dropped) if dropped else ''))
        return 0
    print(__doc__.split('\n\n')[1], file=sys.stderr)
    return 2


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
