#!/usr/bin/env python3
"""Writes docs/recipes.md from the generated data, so the list of what makes what can't drift from the game.

    python3 tools/progression.py            write docs/recipes.md
    python3 tools/progression.py --check    fail if docs/recipes.md is stale (tools/verify.sh and CI run this)
    python3 tools/progression.py --page F   also build the Progression Map page into F, to publish as an artifact

Run it from anywhere. docs/progression.md is the hand-kept half: decisions, gates and the order of play.
"""
import glob
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DATA = os.path.join(ROOT, 'src/generated/resources/data/void_reclaimer')
OUT = os.path.join(ROOT, 'docs/recipes.md')

# The order of play. Update REACHABLE when a hole in docs/progression.md closes; tools/reachability.py says what a player can get.
ORDER = ['awakening', 'first_dust', 'first_structure', 'diversified', 'expansion', 'schematic_cutting_torch', 'schematic_runaway_thruster',
         'schematic_ark_cell', 'schematic_cargo_hold', 'schematic_minds_eye', 'schematic_seed_vault', 'starship', 'dyson_tier_1', 'dyson_tier_2', 'earthfall', 'cargo_relay', 'dyson_tier_3', 'first_green', 'monolith_risen', 'restoration']
REACHABLE = set(ORDER[:11])
# Made in survival today, and can't run: what each still needs.
STRANDED = {'cloud_siphon': 'needs rotation or Forge Energy', 'electrolyzer': 'needs rotation and piped water', 'spinner': 'needs rotation',
            'launch_controller': 'needs 64 RPM and payloads', 'charging_pad': 'needs Forge Energy'}
MILESTONE_NAMES = {'dyson_tier_1': 'Dyson Tier 1', 'dyson_tier_2': 'Dyson Tier 2', 'dyson_tier_3': 'Dyson Tier 3', 'schematic_minds_eye': "Mind's Eye schematic", 'cargo_relay': 'Dyson Tier 2 and Earth'}
MACHINES = {'crushing': 'Crushing Wheels', 'milling': 'Millstone', 'mixing': 'Basin and Mixer', 'compacting': 'Basin and Press', 'pressing': 'Mechanical Press',
            'splashing': 'Fan washing', 'blasting': 'Fan blasting', 'deploying': 'Deployer', 'sequenced_assembly': 'Sequenced Assembly', 'freezing': 'Fan freezing'}
DUST = ('metallic', 'silicate', 'ice', 'carbon')
ENVELOPE = re.compile(r'aeronautics_[a-z_]+?_(envelope(?:_encased_shaft)?)$')


def title(text):
    return text.replace('_', ' ').title()


def load_lang():
    with open(os.path.join(ROOT, 'src/generated/resources/assets/void_reclaimer/lang/en_us.json')) as file:
        return json.load(file)


def name_of(lang, item):
    item = item.replace('fluid:', '')
    if item.startswith('#'):
        return title(item.split('/')[-1].split(':')[-1])
    namespace, path = item.split(':') if ':' in item else ('void_reclaimer', item)
    for key in (f'item.{namespace}.{path}', f'block.{namespace}.{path}', f'fluid_type.{namespace}.{path}', f'recipe.{namespace}.{path}'):
        if key in lang:
            return lang[key]
    return title(path)


def milestone_name(milestone):
    if milestone in MILESTONE_NAMES:
        return MILESTONE_NAMES[milestone]
    return title(milestone.replace('schematic_', '')) + ' schematic' if milestone.startswith('schematic_') else title(milestone)


def part_facts():
    """What ModItems says about each part: its tier, kind and the smallest body it fits."""
    with open(os.path.join(ROOT, 'src/main/java/com/voidreclaimer/registry/ModItems.java')) as file:
        source = file.read()
    facts = {}
    for statement in re.findall(r'public static final DeferredItem<ModuleItem>.*?;', source, re.S):
        named = re.search(r'(?:module|tool)\("([a-z0-9_]+)"', statement)
        spec = re.search(r'ModuleStats\.(\w+)\((?:ModuleKind\.(\w+),\s*)?(\d)', statement)
        if named and spec:
            size = re.search(r'(MECH|COLOSSUS|SHIP)_SIZE', statement)
            facts[named.group(1)] = dict(tier=int(spec.group(3)), kind=(spec.group(2) or spec.group(1)).lower(), body=size.group(1).title() if size else None)
    for found in re.finditer(r'section\("([a-z0-9_]+)",\s*BuiltinBodies\.[A-Z0-9_]+,\s*(\d)', source):
        facts[found.group(1)] = dict(tier=int(found.group(2)), kind='section', body=None)
    return facts


def walk(value, into):
    if isinstance(value, dict):
        if 'item' in value:
            into.append(value['item'])
        elif 'fluid' in value:
            into.append('fluid:' + value['fluid'])
        elif 'tag' in value:
            into.append('#' + value['tag'])
        else:
            for child in value.values():
                walk(child, into)
    elif isinstance(value, list):
        for child in value:
            walk(child, into)


def replicator_rows(lang):
    facts = part_facts()
    rows, grouped = [], set()
    for path in sorted(glob.glob(DATA + '/recipe/replicator/*.json')):
        recipe_id = os.path.basename(path)[:-5]
        with open(path) as file:
            recipe = json.load(file)
        if any(c.get('key') == 'shellPrices' and c.get('value') != 'parts' for c in recipe.get('neoforge:conditions') or []):
            continue
        results = recipe.get('results') or [recipe['result']]
        shown_id, name = recipe_id, lang.get('recipe.void_reclaimer.' + recipe_id) or name_of(lang, results[0]['id'])
        envelope = ENVELOPE.match(recipe_id)
        if envelope:
            shown_id = 'aeronautics_<colour>_' + envelope.group(1)
            if shown_id in grouped:
                continue
            grouped.add(shown_id)
            name = ('Envelope' if envelope.group(1) == 'envelope' else 'Envelope Encased Shaft') + ' (16 colours)'
        fact = facts.get(results[0]['id'].split(':')[1], {})
        cost = recipe['cost']
        rows.append(dict(id=shown_id, name=name, cat=recipe['category'].split(':')[1], ms=recipe['milestone'].split(':')[1],
                         cost=[int(cost.get('void_reclaimer:' + kind, 0)) for kind in DUST], sec=recipe['ticks'] // 20,
                         # The second price of a recipe that takes components: what it asks in dust when none are paid (a blueprint, a body with no Fabricator yet).
                         alone=[int(recipe['dust_only'].get('void_reclaimer:' + kind, 0)) for kind in DUST] if 'dust_only' in recipe else None,
                         n=sum(r.get('count', 1) for r in results), items=[[name_of(lang, i['ingredient']['item']) if 'item' in i['ingredient'] else '#' + i['ingredient'].get('tag', '?'), i['count']] for i in recipe.get('inputs', [])],
                         tier=fact.get('tier'), minb=fact.get('body'), kind=fact.get('kind', ''),
                         desc=lang.get('replicator.void_reclaimer.description.' + recipe_id.replace('_parts', ''), lang.get('replicator.void_reclaimer.description.' + recipe_id, '')),
                         st=('stranded' if recipe_id in STRANDED else 'open') if recipe['milestone'].split(':')[1] in REACHABLE else 'blocked', why=STRANDED.get(recipe_id, '')))
    return rows


def machine_rows():
    """Every machine recipe, plus the three custom machines that have no recipe file."""
    rows = []
    for path in sorted(glob.glob(DATA + '/recipe/create/**/*.json', recursive=True) + glob.glob(DATA + '/recipe/freezing/*.json')):
        with open(path) as file:
            recipe = json.load(file)
        kind = recipe['type'].split(':')[1]
        inputs = []
        walk(recipe.get('ingredients', []), inputs)
        walk(recipe.get('ingredient'), inputs)
        if kind == 'sequenced_assembly':
            transitional = recipe['transitional_item'].get('id') or recipe['transitional_item'].get('item')
            for step in recipe['sequence']:
                taken = []
                walk(step.get('ingredients', []), taken)
                inputs += [item for item in taken if item != transitional]
        results = recipe.get('results')
        results = results if results is not None else [recipe['result']]
        outputs = [('fluid:' if 'amount' in r else '') + (r.get('id') or r.get('item')) for r in results]
        chain = os.path.relpath(path, DATA + '/recipe').split('/')
        rows.append(dict(id=os.path.basename(path)[:-5], t=kind, m=MACHINES.get(kind, title(kind)), inp=list(dict.fromkeys(inputs)), out=outputs,
                         heat=recipe.get('heat_requirement'), loops=recipe.get('loops'), chain=chain[1] if chain[0] == 'create' else 'ice'))
    for recipe_id, machine, inputs, outputs, chain in (
            ('electrolyzer_run', 'Electrolyzer', ['fluid:minecraft:water'], ['fluid:void_reclaimer:oxygen_gas', 'fluid:void_reclaimer:hydrogen_gas'], 'ice'),
            ('spinner_run', 'Spinner', ['void_reclaimer:high_purity_graphite'], ['void_reclaimer:carbon_thread'], 'carbon'),
            ('spout_casting', 'Spout on a Depot', ['fluid:void_reclaimer:liquid_silicon', 'void_reclaimer:wafer_mould'], ['void_reclaimer:quartz_wafer'], 'silicon')):
        rows.append(dict(id=recipe_id, t='custom', m=machine, inp=inputs, out=outputs, heat=None, loops=None, chain=chain))
    return rows


def rig_tests():
    """Which test runs each kind of machine recipe for real, read from the tests themselves."""
    tests = {'custom': 'MachineGameTests', 'freezing': 'MachineGameTests'}
    # Recursive: a GameTest class may sit in an area folder (gametest-walk-recursive, 2026-12-04).
    for path in glob.glob(os.path.join(ROOT, 'src/main/java/com/voidreclaimer/gametest/**/*Rig*GameTests.java'), recursive=True):
        with open(path) as file:
            for kind in re.findall(r'(?:AllRecipeTypes|RecipeType)\.([A-Z_]+)', file.read()):
                tests[kind.lower()] = os.path.basename(path)[:-5]
    return tests


def unused_materials(lang, machines):
    """Items our chains make and nothing takes: no recipe, tag or milestone, and not a block you place."""
    taken = set()
    for row in machines:
        taken.update(row['inp'])
    for path in glob.glob(DATA + '/recipe/replicator/*.json') + glob.glob(DATA + '/void_reclaimer/milestone/*.json') + glob.glob(DATA + '/tags/**/*.json', recursive=True):
        with open(path) as file:
            taken.update(re.findall(r'void_reclaimer:[a-z0-9_]+', file.read()))
    made = sorted({o for row in machines for o in row['out'] if o.startswith('void_reclaimer:')})
    return [item for item in made if item not in taken and 'block.void_reclaimer.' + item.split(':')[1] not in lang]


def cell(items, lang):
    return ', '.join(name_of(lang, item) for item in items)


def render(lang):
    rows, machines, tests = replicator_rows(lang), machine_rows(), rig_tests()
    hints = {k.split('.')[2]: v for k, v in lang.items() if k.startswith('milestone.void_reclaimer.') and k.endswith('.hint')}
    # A milestone missing from ORDER would drop its recipes from the page without a word, as Dyson Tier 2's five once were.
    unknown = sorted({row['ms'] for row in rows} - set(ORDER))
    if unknown:
        sys.exit(f'tools/progression.py: recipes open at {", ".join(unknown)}, which ORDER does not list: add each where it comes in play')
    reachable = sum(1 for row in rows if row['st'] != 'blocked')
    out = ['# Recipes', '',
           'Written by `tools/progression.py` from the generated data: run it after changing a recipe, and never edit this by hand. `docs/progression.md` is the hand-kept half.', '',
           f'{len(rows)} rows, with the 16 envelope colours as one and shells at the default price. {reachable} open in survival today.', '',
           '## Replicator', '',
           'Dust is Metallic / Silicate / Ice / Carbon. A recipe that also takes components has two prices: "Dust" is paid with them, "Or dust alone" without them.', '']
    for milestone in ORDER:
        group = sorted((r for r in rows if r['ms'] == milestone), key=lambda r: (r['cat'], r['name']))
        if not group:
            continue
        out += [f'### {milestone_name(milestone)}{"" if milestone in REACHABLE else " (locked in survival)"}', '', hints.get(milestone, ''), '',
                '| Recipe | Makes | Tab | Dust | Time | Also takes | Or dust alone | Tier | Body |', '|---|---|---|---|---|---|---|---|---|']
        for r in group:
            note = f' ({r["why"]})' if r['why'] else ''
            out.append(f"| `{r['id']}` | {r['name']}{' x' + str(r['n']) if r['n'] > 1 else ''}{note} | {r['cat']} | {' / '.join(map(str, r['cost']))} | {r['sec']} s | "
                       f"{', '.join(f'{c} {i}' for i, c in r['items'])} | {' / '.join(map(str, r['alone'])) if r['alone'] else ''} | {r['tier'] or ''} | {r['minb'] + ' up' if r['minb'] else ''} |")
        out.append('')
    out += ['## Machine recipes', '', 'No milestone gates these: having the machines is the gate. Rig is the test that runs the recipe on a real machine.', '',
            '| Recipe | Machine | Takes | Makes | Heat | Rig |', '|---|---|---|---|---|---|']
    for row in sorted(machines, key=lambda r: (r['chain'], r['id'])):
        loops = f" x{row['loops']}" if row['loops'] and row['loops'] > 1 else ''
        out.append(f"| `{row['id']}` | {row['m']}{loops} | {cell(row['inp'], lang)} | {cell(row['out'], lang)} | {row['heat'] or ''} | {tests.get(row['t'], 'not yet')} |")
    out += ['', '## Made and used by nothing', '', 'A chain makes these, and no recipe, tag or milestone takes them.', '']
    out += [f'- {name_of(lang, item)} (`{item.split(":")[1]}`)' for item in unused_materials(lang, machines)]
    return '\n'.join(out) + '\n'


def page(lang, path):
    machines = machine_rows()
    names = {item: name_of(lang, item) for row in machines for item in row['inp'] + row['out']}
    rows = replicator_rows(lang)
    counts = {m: sum(1 for r in rows if r['ms'] == m) for m in ORDER}
    data = dict(rows=rows, procs=machines, names=names, counts=counts, order=ORDER, titles={},
                hints={k.split('.')[2]: v for k, v in lang.items() if k.startswith('milestone.void_reclaimer.') and k.endswith('.hint')})
    with open(os.path.join(ROOT, 'tools/progression_page.html')) as file:
        template = file.read()
    with open(path, 'w') as file:
        file.write(template.replace('/*DATA*/null', json.dumps(data, separators=(',', ':'), ensure_ascii=False).replace('</', '<\\/')))


def main():
    lang = load_lang()
    text = render(lang)
    if '--check' in sys.argv:
        with open(OUT) as file:
            if file.read() != text:
                sys.exit('docs/recipes.md is stale: run python3 tools/progression.py')
        return
    with open(OUT, 'w') as file:
        file.write(text)
    if '--page' in sys.argv:
        page(lang, sys.argv[sys.argv.index('--page') + 1])


if __name__ == '__main__':
    main()
