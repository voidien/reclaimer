#!/usr/bin/env python3
"""Writes the test pack's stand-ins for the big flying bodies: skiff (the Shuttle), freighter (the Frigate) and leviathan (the Titan).

    python3 tools/stand_in_bodies.py            writes the six files
    python3 tools/stand_in_bodies.py --check    exit 1 when a file is not what this writes

The three bodies leave the mod (body overhaul, docs/progress/stand-in-bodies.md), but addons and packs can still add a body like them, so
the tests need one: a body that is only its hit boxes, parks aboard, has a cockpit, mirrored pairs or trim. Each stand-in is a copy, with
its numbers, so a height, mass or speed a test measured on the old body still holds.

It reads the old bodies from git at SOURCE, the commit they were copied from, not from the checkout: they are gone from later ones, and
a later change of theirs is not the stand-ins'. A clone without that commit cannot run it; the written files are what the tests read.
"""
import json
import os
import re
import subprocess
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
SOURCE = '7b11b38268c8a43ecb68226c67b2625cb0e7c6db'
OURS = 'src/generated/resources/data/void_reclaimer/void_reclaimer/'
PACK = 'src/main/resources/gametest_pack/data/void_reclaimer_test/void_reclaimer/'
JAVA = 'src/main/java/com/voidreclaimer/'
NAMESPACE = 'void_reclaimer_test'
# stand-in: (the body it copies, its name, its core module: one its sections can be fitted under)
BODIES = {
    'skiff': ('shuttle', 'Skiff', 'core_mk3'),
    'freighter': ('ship', 'Freighter', 'core_mk3'),
    'leviathan': ('titan', 'Leviathan', 'core_mk4'),
}
# The builder calls of ModItems.section and the section component's own names, in its order.
FIELDS = [('mass', 'mass'), ('budget', 'mass_budget'), ('health', 'max_health'), ('reach', 'reach'), ('intake', 'dust_intake'),
          ('rows', 'base_rows'), ('stability', 'stability'), ('turn', 'turn_rate'), ('wear', 'wear_resistance')]


def show(path):
    return subprocess.run(['git', 'show', f'{SOURCE}:{path}'], cwd=ROOT, capture_output=True, text=True, check=True).stdout


def sections():
    """The basic section of each socket type at SOURCE, by its id: {type id: (item name, component without type and chassis)}. A Mk II is
    a better section for the same socket and is left out."""
    types = dict(re.findall(r'ResourceLocation (\w+) = id\("(\w+)"\);', show(JAVA + 'body/BuiltinBodies.java')))
    found = {}
    for name, kind, tier, spec in re.findall(r'section\("(\w+)", BuiltinBodies\.(\w+), (\d),\s*s -> s(.*?)\);\n', show(JAVA + 'registry/ModItems.java'), re.S):
        if name.endswith('_mk2'):
            continue
        calls = dict(re.findall(r'\.(\w+)\(([\d.]+)f?\)', spec))
        stats = {'tier': int(tier)}
        for call, field in FIELDS:
            if call in calls:
                number = float(calls[call])
                stats[field] = int(number) if number.is_integer() else number
        mounts = {kind_.lower(): int(count) for kind_, count in re.findall(r'\.mount\(ModuleKind\.(\w+), (\d)\)', spec)}
        if mounts:
            stats['mounts'] = mounts
        found[types[kind]] = (name, stats)
    return found


def renamed(old, whole, body):
    """A socket type of the old body as the stand-in's own: ship_keel and bow of the ship become freighter_keel and freighter_bow."""
    return f'{NAMESPACE}:{body}_{old.removeprefix(whole + "_")}'


def stand_in(body, all_sections):
    whole, name, core = BODIES[body]
    chassis = json.loads(show(f'{OURS}chassis/{whole}.json'))
    size = json.loads(show(f'{OURS}size_class/{whole}.json'))
    size['rank'] += 1  # the Diver came in between the Drone and the Mech after SOURCE, and every bigger size moved up one
    sockets, basic = [], {}
    for socket in chassis['sockets']:
        old = socket['accepts'][0].removeprefix('void_reclaimer:')
        kind = renamed(old, whole, body)
        # What else the socket took (a hardpoint takes the Mech's hand) it still takes.
        out = {'id': socket['id'], 'accepts': [kind] + socket['accepts'][1:]}
        out.update((key, socket[key]) for key in ('required', 'parent', 'pivot', 'area', 'mirror', 'boxes') if key in socket)
        sockets.append(out)
        stats = {'socket_type': kind, **json.loads(json.dumps(all_sections[old][1]))}
        if body == 'leviathan' and socket['id'] == 'neck':
            # One core: the Titan's second went with its drive half, which has no stand-in. The neck weighs that core's 1.6 more, as it
            # did before it had one, so the whole body weighs the same.
            del stats['mounts']['core']
            stats['mass'] = 3
        if socket['id'] == chassis['core_socket']:
            stats['chassis'] = f'{NAMESPACE}:{body}'
        basic[socket['id']] = {'id': 'minecraft:iron_block', 'components': {'minecraft:max_stack_size': 1, 'void_reclaimer:section': stats}}
    out = {'size_class': f'{NAMESPACE}:{body}', 'core_socket': chassis['core_socket']}
    out.update((key, chassis[key]) for key in ('cockpit', 'trim', 'docks') if key in chassis)
    out['sockets'] = sockets
    out['basic_body'] = {'core': {'id': 'void_reclaimer:' + core}, 'sections': basic}
    return out, {**size, 'name': {'text': name}}


def text(value, indent=0, open_levels=()):
    """JSON with one line for each socket and each section, so a stand-in can be read."""
    pad = ' ' * indent
    if isinstance(value, dict) and open_levels and open_levels[0] == 'dict':
        rows = [f'{pad}  {json.dumps(key)}: {text(inner, indent + 2, NESTED.get(key, open_levels[1:]))}' for key, inner in value.items()]
        return '{\n' + ',\n'.join(rows) + f'\n{pad}}}'
    if isinstance(value, list) and open_levels and open_levels[0] == 'list':
        return '[\n' + ',\n'.join(f'{pad}  {json.dumps(inner)}' for inner in value) + f'\n{pad}]'
    return json.dumps(value)


NESTED = {'sockets': ('list',), 'basic_body': ('dict',), 'sections': ('dict',)}


def files():
    all_sections = sections()
    for body in BODIES:
        chassis, size = stand_in(body, all_sections)
        yield f'{PACK}chassis/{body}.json', text(chassis, 0, ('dict',)) + '\n'
        yield f'{PACK}size_class/{body}.json', text(size, 0, ('dict',)) + '\n'


def main(args):
    if args not in ([], ['--check']):
        print(__doc__.strip().split('\n\n')[1], file=sys.stderr)
        return 2
    if subprocess.run(['git', 'cat-file', '-e', SOURCE + '^{commit}'], cwd=ROOT, capture_output=True).returncode:
        print(f'stand_in_bodies: this clone has no commit {SOURCE}, which the bodies are copied from', file=sys.stderr)
        return 2
    stale = 0
    for path, wanted in files():
        full = os.path.join(ROOT, path)
        if args:
            if not os.path.exists(full) or open(full).read() != wanted:
                print(f'not what tools/stand_in_bodies.py writes: {path}')
                stale = 1
        else:
            with open(full, 'w') as out:
                out.write(wanted)
            print(path)
    return stale


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
