#!/usr/bin/env python3
"""A default changed in the stale-config snapshot needs its old value on ConfigStale's lists (known issue L218, closed 2026-11-30).

ConfigStaleTest holds `src/test/resources/config_defaults.txt` against the code's defaults and fails when one differs, telling the writer to
add the old value to `ConfigStale.changed` (a number), `changedFlags` (true or false) or `changedEnums` (a name), so an old config file that
kept it is warned about at load, and then to set the snapshot's line to the new value. Only the second step makes the test pass, so a
default changed with the line set and no entry went through unseen. This reads the branch's diff of the snapshot: for each option whose
line changed value, `ConfigStale.java` must hold an entry for that option (its `Config` field, found by the name it is defined with, or
for a feature toggle, which has no field, `Config.TOGGLES.get("key")`) with the old value. tools/verify.sh runs it when the snapshot changes.
The client config is read the same way (backlog n1127d-client-config-snapshot): `client_config_defaults.txt` against `ClientConfig.java`
and the lists of `client/ClientConfigStale.java`, whose entries name `ClientConfig.<FIELD>`.

    python3 tools/config_stale_check.py [BASE]     BASE: the commit the branch is diffed against (default origin/main)

Exit 0: every changed default has its entry (or none changed). 1: one has none, named with the entry to add. An option whose field the
script cannot find is only warned about, so a field defined some other way never stops a ship.
"""
import re
import subprocess
import sys

SNAPSHOT = 'src/test/resources/config_defaults.txt'
CONFIG = 'src/main/java/com/voidreclaimer/Config.java'
STALE = 'src/main/java/com/voidreclaimer/ConfigStale.java'
# Each config the check reads: its snapshot, the file its options are defined in, the file of its lists, the class an entry names and
# the class that holds the lists.
SETS = [
    (SNAPSHOT, CONFIG, STALE, 'Config', 'ConfigStale'),
    ('src/test/resources/client_config_defaults.txt', 'src/main/java/com/voidreclaimer/ClientConfig.java',
     'src/main/java/com/voidreclaimer/client/ClientConfigStale.java', 'ClientConfig', 'ClientConfigStale'),
]

LINE = re.compile(r'^([-+])([\w.]+)=(.*)$')
FIELD = re.compile(r'^\s*([A-Z][A-Z0-9_]*)\s*=\s*BUILDER\b')
DEFINE = re.compile(r'\.define\w*\(\s*"(\w+)"')
PUSH = re.compile(r'(?:\bBUILDER\b.*|^\s*)\.push\(\s*"(\w+)"\s*\)')  # on BUILDER's line, or a line of its own after a long comment
POP = re.compile(r'\bBUILDER\.pop\(\s*\)')
TOGGLE = re.compile(r'\btoggle\(\s*"(\w+)"')


def entry_pattern(owner):
    """An entry on a list naming a field of `owner` (Config or ClientConfig), with or without `ConfigStale.` before its record's name."""
    return re.compile(r'new\s+(?:ConfigStale\.)?Changed(Flag|Enum)?\(\s*' + owner
                      + r'\.([A-Z][A-Z0-9_]*(?:\.get\(\s*"\w+"\s*\))?)\s*,\s*("[^"]*"|[^,()]+?)\s*,')


ENTRY = entry_pattern('Config')


def changed_defaults(diff):
    """(path, old, new) for each option whose line the diff gives a new value; a line only added or only taken out is a new or gone option."""
    removed, added = {}, {}
    for line in diff.splitlines():
        if line.startswith(('---', '+++')):
            continue
        match = LINE.match(line)
        if match:
            (removed if match.group(1) == '-' else added)[match.group(2)] = match.group(3).strip()
    return [(path, removed[path], added[path]) for path in sorted(removed) if path in added and same(removed[path], added[path]) is False]


def fields_by_name(config):
    """Each option's path (its sections, from BUILDER's push and pop, and the name it is defined with) to its Config field, and each bare
    name to the fields defined with it, for a path the sections don't give (a name can stand in two sections). A feature toggle
    (`toggle("key", ...)`, kept in `Config.TOGGLES` with no field of its own) maps to `TOGGLES.get("key")`, the expression an entry names."""
    paths, names, sections, field = {}, {}, [], None
    for line in config.splitlines():
        match = FIELD.match(line)
        if match:
            field = match.group(1)
        for toggle in TOGGLE.finditer(line):
            path, field_of_toggle = '.'.join(sections + [toggle.group(1)]), toggle_field(toggle.group(1))
            paths[path] = field_of_toggle
            names.setdefault(toggle.group(1), set()).add(field_of_toggle)
        for define in DEFINE.finditer(line):
            if field:
                paths['.'.join(sections + [define.group(1)])] = field
                names.setdefault(define.group(1), set()).add(field)
                field = None
        if not match:
            sections += PUSH.findall(line)
            for _ in POP.findall(line):
                if sections:
                    sections.pop()
    return paths, names


def toggle_field(key):
    """The expression a feature toggle's entry names in place of a field."""
    return f'TOGGLES.get("{key}")'


def entries(stale, owner='Config'):
    """Each (field, old value) ConfigStale.java names, from its three lists; a toggle's `TOGGLES.get( "key" )` as `toggle_field` writes it."""
    pattern = ENTRY if owner == 'Config' else entry_pattern(owner)
    return [(re.sub(r'\s+', '', match.group(2)), match.group(3).strip()) for match in pattern.finditer(stale)]


def same(a, b):
    """Whether two written values are the same value: numbers by value (16, 16.0, 16_000 as 16000), anything else by text, any case."""
    a, b = a.strip().strip('"'), b.strip().strip('"')
    try:
        return float(a.replace('_', '').rstrip('dDfFL')) == float(b.replace('_', '').rstrip('dDfFL'))
    except ValueError:
        return a.lower() == b.lower()


def problems(diff, config, stale, owner='Config', holder='ConfigStale'):
    """(missing, unsure): the entries to add, one line each, and the options whose field could not be found. `owner` is the class an
    entry names a field of, `holder` the class of the lists."""
    paths, names = fields_by_name(config)
    kept = entries(stale, owner)
    missing, unsure = [], []
    for path, old, new in changed_defaults(diff):
        fields = {paths[path]} if path in paths else names.get(path.rsplit('.', 1)[-1], set())
        if not fields:
            unsure.append(f'{path} changed from {old} to {new}, and no {owner} field is defined as "{path.rsplit(".", 1)[-1]}": '
                          f'check by hand that {holder}.java holds its old value {old}')
            continue
        if any(field in fields and same(was, old) for field, was in kept):
            continue
        field = sorted(fields)[0]
        kind = ('ChangedFlag', 'changedFlags') if old.lower() in ('true', 'false') else \
            ('Changed', 'changed') if is_number(old) else ('ChangedEnum', 'changedEnums')
        value = f'"{old}"' if kind[0] == 'ChangedEnum' else old
        record = kind[0] if holder == 'ConfigStale' else 'ConfigStale.' + kind[0]
        missing.append(f'{path}: its default went from {old} to {new} and {holder}.java has no entry with the old value: add '
                       f'new {record}({owner}.{field}, {value}, "<today>") to {holder}.{kind[1]}(), so an old config file that kept '
                       f'{old} is warned about at load')
    return missing, unsure


def is_number(text):
    try:
        float(text.replace('_', ''))
        return True
    except ValueError:
        return False


def main():
    base = sys.argv[1] if len(sys.argv) > 1 else 'origin/main'
    failed = False
    for snapshot, config_path, stale_path, owner, holder in SETS:
        diff = subprocess.run(['git', 'diff', base, '--', snapshot], capture_output=True, text=True, check=True).stdout
        if not diff:
            print(f'ok    {snapshot} is as on {base}')
            continue
        with open(config_path, encoding='utf-8') as f:
            config = f.read()
        with open(stale_path, encoding='utf-8') as f:
            stale = f.read()
        missing, unsure = problems(diff, config, stale, owner, holder)
        for line in unsure:
            print('warning: ' + line)
        for line in missing:
            print('FAIL: ' + line)
        if missing:
            failed = True
        else:
            print(f'ok    every default changed in {snapshot} has its old value in {holder}.java')
    if failed:
        print('A changed default with no entry leaves an old config file on the old value with no warning (ConfigStaleTest, known issue L218).')
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
