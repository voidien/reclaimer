#!/usr/bin/env python3
"""What can a survival player actually get? Works it out from every recipe in the game and writes docs/reachability.md.

    python3 tools/reachability.py
    python3 tools/reachability.py --check-drop [REF]
        reads only docs/reachability.md: fails when a count of its table is lower than in REF's copy (origin/main by default), as
        tools/verify.sh runs it when the page changes (n1217q-idea-reach-count-verify: a false hole sat on the page 8 days unnoticed).
        A drop that is meant (an item taken out of the game) passes with REACH_DROP_OK=1 in the environment.

Reads vanilla and every required mod from the Gradle cache and build/, so run ./gradlew build once first. It starts from what deep
space gives (SOURCES), and repeats until nothing new turns up: a recipe counts once its inputs and machine are in hand. This is a
paper result, not a played run. Add a scenario to SCENARIOS to ask "what would this change open?" before building it.
"""
import glob
import subprocess
import sys
import json
import os
import re
import zipfile
from collections import defaultdict

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CACHE = os.path.expanduser('~/.gradle/caches/modules-2/files-2.1')
JARS = ['build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar', 'build/create-libs/dev.eriksonn.aeronautics*.jar',
        'build/create-libs/dev.simulated_team.simulated*.jar', 'build/create-libs/dev.ryanhcode.offroad*.jar']
CACHED = ['net.neoforged/neoforge/*/*/neoforge-*-universal.jar', 'maven.modrinth/create/*/*/create-*.jar', 'maven.modrinth/createaddition/*/*/*.jar',
          'maven.modrinth/create-tfmg/*/*/*.jar', 'maven.modrinth/create-propulsion-simulated/*/*/*.jar', 'curse.maven/create-advanced-electricity-addon-*/*/*/*.jar',
          'curse.maven/create-advanced-computer-technic-*/*/*/*.jar', 'cc.tweaked/cc-tweaked-1.21.1-forge/*/*/cc-tweaked-1.21.1-forge-*.jar']
LOADED = {'minecraft', 'create', 'createaddition', 'tfmg', 'createpropulsion', 'aeronautics', 'simulated', 'offroad', 'computercraft', 'neoforge', 'void_reclaimer',
          'light_bulb_addon_create_crafts_and__addions', 'advanced_computer_technic', 'sable', 'jei', 'geckolib'}
OURS = 'void_reclaimer:'
ELECTRIC = 'light_bulb_addon_create_crafts_and__addions:'
# What a survival player can take from deep space: rock, the Dense Core at the middle of a big rock, ore with a Mining Laser, and wreck lockers. Replicator recipes are added by milestone,
# and what asteroid rock drops (stones, ice and snow, ore drops) is read from its loot tables (asteroid_drops).
SOURCES = {OURS + name for name in ('asteroid_silicate', 'asteroid_ice', 'asteroid_carbon', 'asteroid_metallic', 'rich_asteroid_silicate', 'rich_asteroid_ice', 'rich_asteroid_carbon',
                                    'rich_asteroid_metallic', 'dense_core', 'void_alloy', 'relic_scrap', 'data_shard', 'schematic')} | {
    'minecraft:raw_iron', 'minecraft:raw_copper', 'create:raw_zinc', 'minecraft:raw_gold', 'minecraft:coal', 'tfmg:raw_lead', 'tfmg:raw_nickel', 'tfmg:raw_lithium',
    'minecraft:iron_ingot', 'minecraft:copper_ingot'}
EARLY = ['awakening', 'first_dust', 'first_structure', 'diversified', 'expansion']


def asteroid_drops():
    """What asteroid rock gives in today's game, read from its generated loot tables: stones, ice and snow (the Harvester), ore drops."""
    drops = set()
    for path in glob.glob(os.path.join(ROOT, 'src/generated/resources/data/void_reclaimer/loot_table/blocks/*asteroid_*.json')):
        with open(path) as file:
            table = json.load(file)
        for pool in table.get('pools', []):
            for entry in pool.get('entries', []):
                if entry.get('type') == 'minecraft:item' and entry.get('name'):
                    drops.add(entry['name'])
    return drops
MACHINES = {'create:' + name for name in ('shaft', 'cogwheel', 'large_cogwheel', 'hand_crank', 'mechanical_press', 'basin', 'mechanical_mixer', 'deployer', 'encased_fan', 'spout',
                                          'depot', 'millstone', 'crushing_wheel', 'belt_connector', 'fluid_pipe', 'mechanical_pump', 'fluid_tank', 'item_drain', 'mechanical_saw')}
RAW = {'minecraft:crafting_table', 'minecraft:oak_planks', 'minecraft:oak_log', 'minecraft:stripped_oak_log', 'minecraft:andesite', 'minecraft:dried_kelp'}
HEAT = {'@HEATED', '@SUPERHEATED', '@FANHEAT', '@FANCAMP'}
# The owner's plan (docs/progression.md): the Replicator makes wood, asteroids hold stone and more, and a Fabricator does the rest.
WOOD = {'minecraft:oak_planks', 'minecraft:oak_log', 'minecraft:stripped_oak_log'}
ROCK = {'minecraft:stone', 'minecraft:cobblestone', 'minecraft:andesite', 'minecraft:granite', 'minecraft:diorite', 'minecraft:redstone', 'minecraft:quartz',
        'minecraft:ice', 'minecraft:packed_ice', 'minecraft:snowball', 'minecraft:powder_snow_bucket'}
STARSHIP = [OURS + name for name in ('coolant_frame_plate', 'carbon_composite_plate', 'high_efficiency_solar_cell', 'micro_alloy_sheet')]
LATER = [OURS + name for name in ('dyson_shell_truss_module', 'atmospheric_catalyst_core', 'quantum_receiver')]
# What makes and joins computers (the owner, 2026-12-26: Advanced Electricity's are the main ones), each to be made from today's game.
COMPUTERS = [ELECTRIC + name for name in ('computer', 'laptop', 'server', 'server_rack', 'router', 'pc_monitor', 'network_monitor', 'security_camera', 'wall_cable', 'usb_stick')]
# (what is added to today's game, extra items, extra abilities)
SCENARIOS = [('Nothing', set(), set()), ('A crafting grid', set(), {'@GRID'}), ('19 Create machines from the Replicator', MACHINES, set()),
             ('Those machines and heat', MACHINES, HEAT), ('Table, wood, andesite, kelp and heat', RAW, HEAT),
             ('Those and Crushing Wheels', RAW | {'create:crushing_wheel'}, HEAT), ('Those and a Packed Ice route', RAW | {'create:crushing_wheel', 'minecraft:packed_ice'}, HEAT),
             ('Redstone and quartz in rock in place of the Wheels', RAW | {'minecraft:redstone', 'minecraft:quartz', 'minecraft:packed_ice'}, HEAT),
             ('Owner\'s plan, if the Fabricator runs crafting recipes', WOOD | ROCK, HEAT | {'@GRID'}),
             ('Owner\'s plan, with kelp from the Fabricator too', WOOD | ROCK | {'minecraft:dried_kelp'}, HEAT | {'@GRID'}),
             ('Owner\'s plan, if the Fabricator has only its own list of 19 machines', WOOD | ROCK | MACHINES, HEAT),
             ('Owner\'s plan and the sunlight block\'s rotation', WOOD | ROCK, HEAT | {'@GRID', '@ROT'})]
# Rotation in deep space: none of Create's own sources work there. A Hand Crank needs a hand on it all the while, water wheels need
# flowing water and a windmill wind, so the owner's table (docs/progression.md, "Rotation and Forge Energy") counts none of them. A steam
# engine turns only on a boiler: a fluid tank, water and a block in create:passive_boiler_heaters under it (a Blaze Burner needs a blaze, and
# our Heater isn't one). An Electric Motor needs Forge Energy, and the only Forge Energy is an alternator, which needs rotation first.
STEAM = {'create:steam_engine', 'create:fluid_tank', 'fluid:minecraft:water'}
BOILER_HEAT = {'minecraft:campfire', 'minecraft:soul_campfire', 'minecraft:flint_and_steel', 'minecraft:magma_block', 'minecraft:lava_bucket'}
STATIONS = {'crafting': [['minecraft:crafting_table', 'create:mechanical_crafter', '@GRID', OURS + 'fabricator']], 'fabricating': [[OURS + 'fabricator']], 'smelting': [['minecraft:furnace', '@FANHEAT']], 'blasting': [['minecraft:blast_furnace', '@FANHEAT']],
            'smoking': [['minecraft:smoker', '@FANCAMP']], 'campfire_cooking': [['minecraft:campfire', '@FANCAMP']], 'stonecutting': [['minecraft:stonecutter', 'create:mechanical_saw']],
            'smithing': [['minecraft:smithing_table']], 'pressing': [['create:mechanical_press'], ['@ROT']], 'crushing': [['create:crushing_wheel'], ['@ROT']],
            'milling': [['create:millstone', 'create:crushing_wheel'], ['@ROT']], 'mixing': [['create:mechanical_mixer'], ['create:basin'], ['@ROT']],
            'compacting': [['create:mechanical_press'], ['create:basin'], ['@ROT']], 'deploying': [['create:deployer'], ['@ROT']], 'item_application': [], 'filling': [['create:spout']],
            'emptying': [['create:item_drain']], 'splashing': [['create:encased_fan'], ['@ROT'], ['fluid:minecraft:water']],
            'haunting': [['create:encased_fan'], ['@ROT'], ['minecraft:soul_sand', 'minecraft:soul_soil']], 'cutting': [['create:mechanical_saw'], ['@ROT']],
            'mechanical_crafting': [['create:mechanical_crafter'], ['@ROT']], 'sandpaper_polishing': [], 'freezing': [['create:encased_fan'], ['@ROT'], ['minecraft:powder_snow_bucket']],
            'rolling': [['createaddition:rolling_mill'], ['@ROT']], 'charging': [['createaddition:tesla_coil']]}


def jars():
    found = []
    for pattern in JARS:
        found += glob.glob(os.path.join(ROOT, pattern))
    for pattern in CACHED:
        found += [path for path in glob.glob(os.path.join(CACHE, pattern)) if 'sources' not in path]
    return found


def read_all():
    """Every recipe and tag file, from the jars and our generated data, as (path inside data/, parsed json)."""
    files = []
    for jar in jars():
        with zipfile.ZipFile(jar) as archive:
            for name in archive.namelist():
                if name.startswith('data/') and name.endswith('.json') and ('/recipe/' in name or '/tags/' in name) and '/datapacks/' not in name and '/advancement/' not in name:
                    try:
                        files.append((name[5:], json.loads(archive.read(name))))
                    except ValueError:
                        pass
    for base in ('src/generated/resources/data', 'src/main/resources/data'):
        for path in glob.glob(os.path.join(ROOT, base, '**/*.json'), recursive=True):
            relative = os.path.relpath(path, os.path.join(ROOT, base))
            if '/recipe/' in relative or '/tags/' in relative:
                with open(path) as file:
                    files.append((relative, json.load(file)))
    return files


def loaded(data):
    """Whether a recipe's mod conditions hold in our pack: none names a mod we don't load, or says "not loaded" of one we do."""
    for condition in data.get('neoforge:conditions') or []:
        if condition.get('type') == 'neoforge:mod_loaded' and condition.get('modid') not in LOADED:
            return False
        inner = condition.get('value')
        if condition.get('type') == 'neoforge:not' and isinstance(inner, dict) and inner.get('type') == 'neoforge:mod_loaded' and inner.get('modid') in LOADED:
            return False
    return True


class Graph:
    def __init__(self, files=None):
        """FILES: what read_all() returns, when the caller has read it already (tools/pace.py reads the recipes again, with their counts)."""
        self.tags = defaultdict(set)
        self.recipes = []
        self.replicator = []
        files = read_all() if files is None else files
        for path, data in files:
            found = re.match(r'([^/]+)/tags/(item|items|fluid|fluids)/(.+)\.json$', path)
            if found:
                kind = found.group(2).rstrip('s')
                for value in data.get('values', []):
                    self.tags[(kind, f'{found.group(1)}:{found.group(3)}')].add(value.get('id') if isinstance(value, dict) else value)
        self.fluids = {'minecraft:water', 'minecraft:lava', 'minecraft:milk'}
        for path, data in files:
            if '/recipe/' not in path:
                continue
            for entry in data.get('ingredients', []) if isinstance(data.get('ingredients'), list) else []:
                if isinstance(entry, dict) and 'fluid' in entry:
                    self.fluids.add(entry['fluid'])
            for result in data.get('results') or []:
                if isinstance(result, dict) and 'amount' in result and 'id' in result:
                    self.fluids.add(result['id'])
        for path, data in files:
            if '/recipe/' in path:
                self.add(path, data)
        self.add_custom()

    def expand(self, kind, tag, seen=None):
        seen = seen if seen is not None else set()
        if (kind, tag) in seen:
            return set()
        seen.add((kind, tag))
        out = set()
        for value in self.tags.get((kind, tag), ()):
            out |= self.expand(kind, value[1:], seen) if value.startswith('#') else {value}
        return out

    def groups(self, value):
        """An input as a list of groups: every group is needed, and any one member of a group will do."""
        if value is None:
            return []
        if isinstance(value, str):
            return [{value}]
        if isinstance(value, list):
            any_of = set()
            for child in value:
                for group in self.groups(child):
                    any_of |= group
            return [any_of] if any_of else []
        if 'item' in value:
            return [{value['item']}]
        if value.get('type') == 'neoforge:tag':
            # NeoForge's fluid tag ingredient (Coolant in the Dyson truss and the Quantum Receiver since heater-coke-coolant): an item
            # tag has no type. Read as an item tag it found no item and the page showed a hole that was not there.
            return [{'fluid:' + f for f in self.expand('fluid', value['tag'])} or {'#fluid:' + value['tag']}]
        if 'tag' in value:
            return [self.expand('item', value['tag']) or {'#' + value['tag']}]
        if 'fluid' in value:
            return [{'fluid:' + value['fluid']}]
        if 'fluid_tag' in value or 'fluidTag' in value:
            tag = value.get('fluid_tag') or value.get('fluidTag')
            return [{'fluid:' + f for f in self.expand('fluid', tag)}]
        if 'ingredient' in value:
            return self.groups(value['ingredient'])
        if 'children' in value:
            return self.groups(value['children'])
        return []

    def outputs(self, value):
        if value is None:
            return []
        if isinstance(value, list):
            return [o for child in value for o in self.outputs(child)]
        if isinstance(value, str):
            item = value
        else:
            item = value.get('id') or value.get('item') or (value.get('fluid') and 'fluid:' + value['fluid'])
        if not item:
            return []
        return ['fluid:' + item if item in self.fluids else item]

    def add(self, path, data):
        if not loaded(data):
            return
        kind = data.get('type', '?')
        short = kind.split(':')[-1]
        inputs, outputs, steps = [], [], []
        if kind in ('minecraft:crafting_shaped', 'create:mechanical_crafting'):
            # A Mechanical Crafter's recipe has a pattern and a key as a table's has, and no list of ingredients: read with Create's others
            # it seemed to need nothing (n1226t-i-reachability-mechanical).
            short = 'crafting' if kind == 'minecraft:crafting_shaped' else short
            for key in set(''.join(data.get('pattern', []))) - {' '}:
                inputs += self.groups(data.get('key', {}).get(key))
            outputs = self.outputs(data.get('result'))
        elif kind == 'minecraft:crafting_shapeless':
            short = 'crafting'
            for entry in data.get('ingredients', []):
                inputs += self.groups(entry)
            outputs = self.outputs(data.get('result'))
        elif kind in ('minecraft:smelting', 'minecraft:blasting', 'minecraft:smoking', 'minecraft:campfire_cooking', 'minecraft:stonecutting'):
            inputs, outputs = self.groups(data.get('ingredient')), self.outputs(data.get('result'))
        elif kind == 'minecraft:smithing_transform':
            short = 'smithing'
            for key in ('template', 'base', 'addition'):
                inputs += self.groups(data.get(key))
            outputs = self.outputs(data.get('result'))
        elif kind == 'create:sequenced_assembly':
            inputs = self.groups(data.get('ingredient'))
            transitional = data.get('transitional_item') or data.get('transitionalItem') or {}
            transitional = transitional.get('id') or transitional.get('item')
            for step in data.get('sequence', []):
                steps.append(step['type'].split(':')[1])
                for entry in step.get('ingredients', []):
                    inputs += [g for g in self.groups(entry) if transitional not in g]
            outputs = self.outputs(data.get('results'))
        elif kind == 'void_reclaimer:fabricating':
            # The Fabricator's own recipes: items, dust and energy, at a Fabricator (made in the Replicator).
            short = 'fabricating'
            for entry in data.get('inputs', []):
                inputs += self.groups(entry['ingredient'])
            outputs = self.outputs(data.get('results') if 'results' in data else data.get('result'))
        elif kind == 'void_reclaimer:replicator':
            results = data.get('results') or [data['result']]
            needed = [g for i in data.get('inputs', []) for g in self.groups(i['ingredient'])]
            self.replicator.append((data['milestone'].split(':')[1], [r['id'] for r in results], needed))
            return
        elif kind.split(':')[0] in ('create', 'createaddition', 'tfmg') or kind == 'void_reclaimer:freezing':
            source = data.get('ingredients')
            source = [data['ingredient']] if source is None and data.get('ingredient') else source or []
            for entry in [source] if isinstance(source, dict) else source:
                inputs += self.groups(entry)
            outputs = self.outputs(data.get('results') if 'results' in data else data.get('result'))
        else:
            return
        self.recipes.append(self.recipe(short, inputs, outputs, data.get('heat_requirement'), steps))

    def recipe(self, kind, inputs, outputs, heat=None, steps=()):
        stations = [list(group) for group in STATIONS.get(kind, [['@' + kind]])]
        if kind == 'sequenced_assembly':
            stations = [['create:belt_connector'], ['@ROT']] + [group for step in steps for group in STATIONS.get(step, [['@' + step]])]
        return dict(inputs=inputs, outputs=outputs, heat=heat, stations=stations)

    def add_custom(self):
        """Our machines that work from code, a Spout filling a Bucket, which Create does with no recipe file, and a log stripped by an axe."""
        for inputs, outputs, kind in (
                (['fluid:minecraft:water', OURS + 'electrolyzer'], ['fluid:' + OURS + 'oxygen_gas', 'fluid:' + OURS + 'hydrogen_gas'], 'pressing'),
                ([OURS + 'high_purity_graphite', OURS + 'spinner'], [OURS + 'carbon_thread'], 'pressing'),
                (['fluid:' + OURS + 'liquid_silicon', 'create:depot', OURS + 'wafer_mould'], [OURS + 'quartz_wafer'], 'filling'),
                (['minecraft:bucket', 'fluid:minecraft:water'], ['minecraft:water_bucket'], 'filling')):
            self.recipes.append(self.recipe(kind, [{i} for i in inputs], outputs))
        # Advanced Electricity's Circuit Workbench, whose boards, hardware and finished computers come from its code: each asks for all six
        # parts here, more than any one takes, and hardware for the advanced board too, which only its higher tiers need.
        parts = [{ELECTRIC + p} for p in ('circuit_workbench', 'resistor', 'capacitor', 'transistor', 'chip', 'relay', 'led')]
        for board in ('basic', 'control', 'processor'):
            self.recipes.append(self.recipe('item_application', parts + [{ELECTRIC + 'circuit_board_blank'}], [ELECTRIC + 'circuit_board_' + board]))
        for hardware in ('cpu', 'ram', 'gpu', 'disk'):
            self.recipes.append(self.recipe('item_application', parts + [{ELECTRIC + 'circuit_board_blank'}, {ELECTRIC + 'circuit_board_advanced'}], [ELECTRIC + hardware]))
        for case, device in (('pc_case', 'computer'), ('server_case', 'server'), ('laptop_case', 'laptop')):
            self.recipes.append(self.recipe('item_application', [{ELECTRIC + p} for p in ('circuit_workbench', case, 'cpu', 'ram', 'disk')], [ELECTRIC + device]))
        # A placed log stripped with any axe: a right-click, which no recipe file holds.
        axes = {'minecraft:' + tier + '_axe' for tier in ('wooden', 'stone', 'iron', 'golden', 'diamond', 'netherite')}
        for wood in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry'):
            self.recipes.append(self.recipe('item_application', [{'minecraft:' + wood + '_log'}, axes], ['minecraft:stripped_' + wood + '_log']))

    def solve(self, items, abilities):
        have = set(SOURCES) | asteroid_drops() | set(items) | set(abilities)
        # Heat is checked as the solve goes: the Heater gives it part way, once a Heater and its fuel can be made.
        pending = list(self.recipes)
        changed = True
        while changed:
            changed = False
            if '@ROT' not in have and STEAM <= have and have & BOILER_HEAT:
                have.add('@ROT')
            if '@ROT' not in have and (OURS + 'solar_tracker' in have or OURS + 'steam_turbine' in have):
                have.add('@ROT')
                changed = True
            # Our Heater: heated on Carbon Flakes, superheated on Forge Energy (a Crafts & Additions alternator turning).
            if '@HEATED' not in have and {OURS + 'heater', OURS + 'carbon_flakes'} <= have:
                have.add('@HEATED')
                changed = True
            if '@SUPERHEATED' not in have and OURS + 'heater' in have and (('createaddition:alternator' in have and '@ROT' in have) or OURS + 'solar_panel' in have):
                have.add('@SUPERHEATED')
                changed = True
            for milestone, outputs, inputs in self.replicator:
                if milestone in EARLY or milestone.startswith('schematic_'):
                    if all(have & group for group in inputs) and not have.issuperset(outputs):
                        have.update(outputs)
                        changed = True
            left = []
            for recipe in pending:
                if have.issuperset(recipe['outputs']):
                    continue
                hot = (recipe['heat'] != 'heated' or '@HEATED' in have or '@SUPERHEATED' in have) and (recipe['heat'] != 'superheated' or '@SUPERHEATED' in have)
                if hot and all(any(s in have for s in group) for group in recipe['stations']) and all(have & group for group in recipe['inputs']):
                    have.update(recipe['outputs'])
                    changed = True
                else:
                    left.append(recipe)
            pending = left
        return have


# No count of the recipes it read: the jars' recipes differ by machine (4233 on one, 4043 on the other, from the same commit), so a number made
# a regeneration on either change the line and nothing else (the owner's answer of 2026-11-26, t1126b-reachability-count).
# The least a full read finds of each (4043 recipes on 2026-11-26: 1756 for minecraft and 1163 for create, by the namespace of a recipe's first
# output): fewer means a jar was not found, as in a fresh worktree that has not run ./gradlew build, and the table would read 0 of 4 where it
# should read 4 of 4. The tool then writes nothing. This replaces the header's count as the sign that the read was whole.
MINIMUM = {'minecraft': 1000, 'create': 500}


def recipe_counts(recipes):
    """How many recipes each namespace has, by the namespace of the first output."""
    counts = defaultdict(int)
    for recipe in recipes:
        outputs = recipe['outputs']
        counts[outputs[0].split(':')[0] if outputs and ':' in outputs[0] else '?'] += 1
    return counts


def missing(counts):
    """What a read is short of: a line for each namespace below its minimum, empty when the read was whole."""
    return [f'{namespace}: {counts.get(namespace, 0)} recipes, at least {least} expected' for namespace, least in MINIMUM.items()
            if counts.get(namespace, 0) < least]


HEADER = ('Written by `tools/reachability.py` from every recipe in vanilla, Create and the addons: run it after changing what a player can get. '
          'It starts from what deep space gives and asks what a survival player can make. A paper result, not a played run.')


ROW = re.compile(r'^\| (.+?) \| (\d+) of \d+ \| (\d+) of \d+ \| (\d+) \|$')
COLUMNS = ('Starship items', 'Dust payloads and Catalyst', 'Create items')


def table(text):
    """The page's table: each scenario's name and its three reachable counts."""
    return {m.group(1): tuple(int(m.group(i)) for i in (2, 3, 4)) for m in map(ROW.match, text.split('\n')) if m}


def computers(have):
    """The page's last line: how many of COMPUTERS can be made with nothing added, and which can't."""
    lacking = [name.split(':')[1] for name in COMPUTERS if name not in have]
    return f"Computers and what joins them, with nothing added: {len(COMPUTERS) - len(lacking)} of {len(COMPUTERS)}" + (f" (not {', '.join(lacking)})." if lacking else '.')


def drops(old, new):
    """A line for each count that is lower in NEW than in OLD, in a scenario both pages have (a new or renamed one has nothing to fall from)."""
    before, after = table(old), table(new)
    return [f'"{name}", {column}: {was} before, {now} now' for name in after if name in before
            for column, was, now in zip(COLUMNS, before[name], after[name]) if now < was]


def check_drop(ref):
    """--check-drop: 0 when no count fell from REF's page, 1 when one did (unless REACH_DROP_OK=1), 2 when REF's page can't be read."""
    shown = subprocess.run(['git', 'show', f'{ref}:docs/reachability.md'], cwd=ROOT, capture_output=True, text=True)
    if shown.returncode != 0:
        print(f'reachability: no docs/reachability.md at {ref} to compare with: {shown.stderr.strip()}', file=sys.stderr)
        return 2
    with open(os.path.join(ROOT, 'docs/reachability.md')) as file:
        fell = drops(shown.stdout, file.read())
    if not fell:
        print(f'ok reachability: no count fell from {ref}')
        return 0
    print(f'reachability: {len(fell)} count(s) fell from {ref}:\n  ' + '\n  '.join(fell), file=sys.stderr)
    if os.environ.get('REACH_DROP_OK') == '1':
        print('REACH_DROP_OK=1: taken as meant.', file=sys.stderr)
        return 0
    print('A false hole sat on this page 8 days once: check the recipe or the tool. If the drop is meant (an item taken out of the game), '
          'say so in the PR note and run again with REACH_DROP_OK=1.', file=sys.stderr)
    return 1


def main():
    if len(sys.argv) > 1 and sys.argv[1] == '--check-drop':
        if len(sys.argv) > 3:
            raise SystemExit('reachability: --check-drop takes one REF at most')
        raise SystemExit(check_drop(sys.argv[2] if len(sys.argv) == 3 else 'origin/main'))
    graph = Graph()
    short = missing(recipe_counts(graph.recipes))
    if short:
        raise SystemExit('The read of the jars was not whole (' + '; '.join(short) + '): run ./gradlew build once, and check the Gradle cache, then run this again. '
                         'docs/reachability.md was not written.')
    lines = ['# Reachability', '', HEADER, '',
             '| Added to today\'s game | Starship items | Dust payloads and Catalyst | Create items |', '|---|---|---|---|']
    for name, items, abilities in SCENARIOS:
        have = graph.solve(items, abilities)
        lines.append(f"| {name} | {sum(i in have for i in STARSHIP)} of {len(STARSHIP)} | {sum(i in have for i in LATER)} of {len(LATER)} | {sum(1 for i in have if i.startswith('create:'))} |")
    lines += ['', computers(graph.solve(set(), set()))]
    with open(os.path.join(ROOT, 'docs/reachability.md'), 'w') as file:
        file.write('\n'.join(lines) + '\n')
    print('\n'.join(lines[6:]))


if __name__ == '__main__':
    main()
