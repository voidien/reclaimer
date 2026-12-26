#!/usr/bin/env python3
"""How long would N of an item take a survival player? Walks the recipe tree down to what is gathered, and prices it in time.

    python3 tools/pace.py ITEM [N] [--rates FILE] [--dust-only] [--drones N] [--json]

ITEM is an id; a bare one is ours (dyson_swarm_satellite_payload). It picks, for every item on the way, the recipe with the fewest dead
ends and then the fewest steps (ours first), adds up the raw needs (dust by kind, gathered items such as ore and rock, fluids, body
energy) and the machine time of each step, and turns them into minutes with rates. The rates come from the config's defaults where it
has one (dust from a cloud, the Replicator's and the Fabricator's times), from the tables below where they are assumptions (Create's
machines), and from --rates FILE over both: a JSON file such as `/void_reclaimer debug pace stop` writes under run/debug/, measured in
play. A rate nobody knows is printed as unknown, with the key that would give it; it is never guessed silently.

A fluid is ITEM too, in mB (`fluid:void_reclaimer:purified_water 8000`), or its bucket (`purified_water_bucket 8`, filled by a Spout, a
new bucket counted for each). --drones N adds how long N helper drones collecting dust at once take for it all.

Read-only: it reads the recipes as tools/reachability.py does (vanilla and the required mods from the Gradle cache and build/, so run
./gradlew build once first; without the jars it still reads ours), and Config.java for the defaults. The owner's ask of 2026-12-20: a
playthrough skips long grinds by command, and says for each skip how long it would really have taken.
"""
import argparse
import json
import math
import os
import re
import sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import progression  # noqa: E402
import reachability  # noqa: E402

ROOT = reachability.ROOT
OURS = reachability.OURS
CONFIG = os.path.join(ROOT, 'src/main/java/com/voidreclaimer/Config.java')
# Ingots a wreck locker gives a few of: a run makes the rest by smelting, so they are not taken as gathered.
MADE = {'minecraft:iron_ingot', 'minecraft:copper_ingot'}
# The order recipes are preferred in when two trees are as short: what a player in our pack reaches for first.
KIND_RANK = {'replicator': 0, 'fabricating': 1, 'crafting': 2}
# Seconds one operation of a Create machine takes at 64 RPM: assumptions, not measured, and not read from Create (machine_seconds in
# --rates replaces any of them). A recipe's own processing_time, where it has one, wins over these.
CREATE_SECONDS = {'pressing': 1.5, 'deploying': 1.5, 'filling': 1.0, 'emptying': 1.0, 'compacting': 1.5, 'mixing': 1.5, 'cutting': 1.5,
                  'crushing': 2.5, 'milling': 2.5, 'splashing': 7.5, 'haunting': 7.5, 'freezing': 7.5, 'stonecutting': 1.5,
                  'item_application': 0.5, 'rolling': 1.5, 'mechanical_crafting': 2.0, 'charging': 5.0}
COOKING = {'smelting': 200, 'blasting': 100, 'smoking': 100, 'campfire_cooking': 600}
# A body flying through a cloud: how fast and how thick, for the default dust rate. Assumptions: --rates replaces the rate.
FLY_SPEED = 10.0
# Dust a minute one helper drone brings to a tank near its cloud: measured in the machine-rate pass of 2026-12-21 (3.5 to 3.6).
DRONE_DUST = 3.5
DENSITY = 0.5


def config_default(name, source=None):
    """The default of the config value named NAME in Config.java (each name used here is defined once there), or None."""
    if source is None:
        with open(CONFIG) as file:
            source = file.read()
    found = re.search(r'define(?:InRange)?\("' + re.escape(name) + r'",\s*(-?[0-9][0-9_.]*)', source)
    return float(found.group(1).replace('_', '')) if found else None


class Rates:
    """What a minute buys: dust by kind, gathered items, energy, and seconds a machine step takes. Each rate says where it came from."""

    def __init__(self, measured=None, config=None):
        measured = measured or {}
        self.config = config if config is not None else {}
        self.dust = {self.kind(k): float(v) for k, v in (measured.get('dust_per_minute') or {}).items()}
        self.items = {k: float(v) for k, v in (measured.get('items_per_minute') or {}).items()}
        self.machines = {k: float(v) for k, v in (measured.get('machine_seconds') or {}).items()}
        self.energy = measured.get('energy_per_minute')
        self.seconds = measured.get('seconds')

    @staticmethod
    def kind(key):
        return key if ':' in key else OURS + key

    def dust_rate(self, kind):
        """(per minute, where it came from) for one dust kind."""
        if kind in self.dust:
            return self.dust[kind], 'measured'
        trickle, scoop = self.config.get('trickle'), self.config.get('scoop')
        if trickle is None or scoop is None:
            return None, 'unknown: no trickle or scoop in Config.java; give dust_per_minute["%s"] in --rates' % kind
        rate = (scoop * FLY_SPEED + trickle) * DENSITY * 60.0
        return rate, ('assumed: config scoop %g a block and trickle %g a second, flying %g blocks a second through a cloud of '
                      'this kind at density %g' % (scoop, trickle, FLY_SPEED, DENSITY))

    def item_rate(self, item):
        if item in self.items:
            return self.items[item], 'measured'
        return None, 'unknown: give items_per_minute["%s"] in --rates (`/void_reclaimer debug pace` measures it)' % item

    def energy_rate(self):
        if self.energy is not None:
            return float(self.energy), 'measured'
        return None, 'unknown: give energy_per_minute in --rates'


def first_group(graph, value):
    groups = graph.groups(value)
    return groups[0] if groups else None


def amount(value, group):
    """How many of one ingredient entry: mB for a fluid (1000 when it says none), else its count or 1."""
    if isinstance(value, dict):
        if any(member.startswith('fluid:') for member in group):
            return int(value.get('amount', 1000))
        return int(value.get('count', 1))
    return 1


def results(graph, value):
    """{item: how many one craft makes}, a chance counted at its odds; a fluid in mB."""
    out = defaultdict(float)
    for entry in value if isinstance(value, list) else [value]:
        if entry is None:
            continue
        for item in graph.outputs(entry):
            if isinstance(entry, dict):
                count = entry.get('amount', 1000) if item.startswith('fluid:') else entry.get('count', 1)
                out[item] += count * entry.get('chance', 1.0)
            else:
                out[item] += 1
    return dict(out)


def parse(graph, path, data):
    """One recipe file as {kind, id, inputs [(group, count)], outputs {item: count}, dust, dust_only, ticks, energy, ops, ours},
    or None for a kind this tool does not price."""
    if not reachability.loaded(data):
        return None
    kind = data.get('type', '?')
    short = kind.split(':')[-1]
    inputs, ops, ticks, outputs = [], [], None, None

    def add(entry, count=None):
        group = first_group(graph, entry)
        if group:
            inputs.append((frozenset(group), count if count is not None else amount(entry, group)))

    if kind in ('minecraft:crafting_shaped', 'create:mechanical_crafting'):
        # A Mechanical Crafter's recipe has a pattern and a key too: read with Create's others it cost nothing.
        if kind == 'minecraft:crafting_shaped':
            short = 'crafting'
        else:
            ops = [short]
        pattern = ''.join(data.get('pattern', []))
        for key in sorted(set(pattern) - {' '}):
            add(data.get('key', {}).get(key), pattern.count(key))
        outputs = results(graph, data.get('result'))
    elif kind == 'minecraft:crafting_shapeless':
        short = 'crafting'
        for entry in data.get('ingredients', []):
            add(entry, 1)
        outputs = results(graph, data.get('result'))
    elif short in COOKING or kind == 'minecraft:stonecutting':
        add(data.get('ingredient'), 1)
        outputs = results(graph, data.get('result'))
        ticks = data.get('cookingtime', COOKING.get(short)) if short in COOKING else None
    elif kind == 'create:sequenced_assembly':
        add(data.get('ingredient'), 1)
        transitional = data.get('transitional_item') or data.get('transitionalItem') or {}
        transitional = transitional.get('id') or transitional.get('item')
        loops = int(data.get('loops', 1))
        for step in data.get('sequence', []):
            ops.append(step['type'].split(':')[-1])
            for entry in step.get('ingredients', []):
                group = first_group(graph, entry)
                if group and transitional not in group:
                    inputs.append((frozenset(group), amount(entry, group) * loops))
        ops = ops * loops
        main = (data.get('results') or [None])[0]
        outputs = results(graph, dict(main, chance=1.0) if isinstance(main, dict) else main)
    elif kind in ('void_reclaimer:fabricating', 'void_reclaimer:replicator'):
        for entry in data.get('inputs', []):
            add(entry['ingredient'], int(entry.get('count', 1)))
        outputs = results(graph, data.get('results') if 'results' in data else data.get('result'))
        ticks = data.get('ticks')
    elif kind.split(':')[0] in ('create', 'createaddition', 'tfmg') or kind == 'void_reclaimer:freezing':
        source = data.get('ingredients')
        source = [data['ingredient']] if source is None and data.get('ingredient') else source or []
        for entry in [source] if isinstance(source, dict) else source:
            add(entry)
        outputs = results(graph, data.get('results') if 'results' in data else data.get('result'))
        ticks = data.get('processing_time') or data.get('processingTime')
        ops = [short]
    else:
        return None
    if not outputs:
        return None
    return dict(kind=short, id=path.replace('/recipe/', ':', 1).removesuffix('.json'), inputs=inputs, outputs=outputs,
                dust={k: float(v) for k, v in (data.get('cost') or {}).items()},
                dust_only={k: float(v) for k, v in data['dust_only'].items()} if data.get('dust_only') else None,
                ticks=ticks, energy=float(data.get('energy', 0.0)), ops=ops, ours=path.startswith('void_reclaimer/'))


class Pace:
    def __init__(self, graph, recipes, gathered, rates, dust_only=False):
        self.graph, self.gathered, self.rates, self.dust_only = graph, set(gathered), rates, dust_only
        self.by_output = defaultdict(list)
        for recipe in recipes:
            for item in recipe['outputs']:
                if recipe['outputs'][item] > 0:
                    self.by_output[item].append(recipe)
        self.solve()

    def priced(self, recipe):
        """The recipe as the player pays it: the dust-only price in place of the inputs and cost when asked and offered."""
        if self.dust_only and recipe.get('dust_only'):
            return dict(recipe, inputs=[], dust=recipe['dust_only'])
        return recipe

    def leaf(self, item):
        return item.startswith('dust:') or item in self.gathered

    def solve(self):
        """The cheapest way to make every item, by score (dead ends, steps): a fixed point, as a shortest path over recipes. A gathered
        item scores (0, 0); one with no recipe, or only recipes that need it back, is a dead end (1, 0). A recipe scores one step more
        than its inputs, so each choice scores above every input it picks and the choices hold no cycle. Ties go to ours, then by
        KIND_RANK, then by id."""
        best = {}
        recipes = [self.priced(r) for item in self.by_output for r in self.by_output[item]]
        while True:
            changed = True
            while changed:
                changed = False
                for recipe in recipes:
                    total, picks = (0, 1), []
                    for group, count in recipe['inputs']:
                        scored = [(self.score(member, best), member) for member in sorted(group)]
                        scored = [pair for pair in scored if pair[0] is not None]
                        if not scored:
                            break
                        score, member = min(scored)
                        total = (total[0] + score[0], total[1] + score[1])
                        picks.append((member, count))
                    else:
                        rank = (0 if recipe['ours'] else 1, KIND_RANK.get(recipe['kind'], 9), recipe['id'])
                        for item in recipe['outputs']:
                            if self.leaf(item) or recipe['outputs'][item] <= 0:
                                continue
                            held = best.get(item)
                            if held is None or (total, rank) < (held[0], held[3]):
                                best[item] = (total, recipe, picks, rank)
                                changed = True
            stuck = [item for item in self.by_output if item not in best and not self.leaf(item)]
            if not stuck:
                break
            for item in stuck:
                best[item] = ((1, 0), None, [], ())
        self.best = best

    def score(self, item, best):
        if self.leaf(item):
            return (0, 0)
        if item in best:
            return best[item][0]
        return None if item in self.by_output else (1, 0)

    def plan(self, item, count):
        """Every step for COUNT of ITEM, each item made in one go: {steps [..], raw {item: n}, dust {kind: n}, energy, unknown_machines}."""
        order, seen = [], set()

        def visit(node):
            if node in seen:
                return
            seen.add(node)
            for member, _ in self.choice(node)[1]:
                visit(member)
            order.append(node)

        visit(item)
        demand = defaultdict(float)
        demand[item] = count
        steps, raw, dust, energy = [], defaultdict(float), defaultdict(float), 0.0
        config = self.rates.config
        for node in reversed(order):
            wanted = demand[node]
            recipe, picks = self.choice(node)
            if wanted <= 0:
                continue
            if recipe is None:
                if node.startswith('dust:'):
                    dust[node[5:]] += wanted
                else:
                    raw[node] += wanted
                continue
            crafts = math.ceil(wanted / recipe['outputs'][node] - 1e-9)
            for member, each in picks:
                demand[member] += each * crafts
            for kind, each in recipe['dust'].items():
                dust[kind] += each * crafts
            seconds, how = self.machine_seconds(recipe)
            step_energy = recipe['energy'] * crafts
            if recipe['kind'] == 'replicator' and seconds is not None and config.get('energy') is not None:
                step_energy += config['energy'] * seconds * crafts
            elif recipe['kind'] == 'crafting' and config.get('energyPerCraft') is not None:
                step_energy += config['energyPerCraft'] * crafts
            energy += step_energy
            steps.append(dict(item=node, wanted=wanted, crafts=crafts, recipe=recipe['id'], kind=recipe['kind'],
                              seconds=None if seconds is None else seconds * crafts, how=how, energy=step_energy))
        return dict(steps=steps, raw=dict(raw), dust=dict(dust), energy=energy)

    def choice(self, item):
        """(recipe, [(member, count)]) chosen for ITEM; (None, []) for a gathered item or a dead end."""
        found = self.best.get(item)
        return (found[1], found[2]) if found else (None, [])

    def machine_seconds(self, recipe):
        """(seconds one craft takes, where that came from), or (None, why) when unknown."""
        kind, config, measured = recipe['kind'], self.rates.config, self.rates.machines
        if kind in measured:
            return measured[kind], 'measured'
        if kind == 'replicator':
            if recipe['ticks'] is None:
                return None, 'unknown: the recipe has no ticks'
            return recipe['ticks'] / 20.0, 'recipe ticks, the body\'s own Replicator (a station is faster)'
        if kind in ('fabricating', 'crafting'):
            ticks = recipe['ticks'] or config.get('craftTicks')
            if ticks is None:
                return None, 'unknown: no craftTicks in Config.java'
            return ticks / 20.0, ('recipe ticks' if recipe['ticks'] else 'config craftTicks') + ', a Fabricator with no Forge Energy'
        if kind in ('spinning', 'electrolysis'):
            if config.get('cycleTicks') is None:
                return None, 'unknown: no cycleTicks in Config.java'
            return config['cycleTicks'] / 20.0, 'config cycleTicks at 64 RPM'
        if kind == 'casting':
            kind = 'filling'
        if kind in COOKING:
            return recipe['ticks'] / 20.0, 'cooking time, one furnace'
        if kind == 'sequenced_assembly':
            total, unknown = 0.0, []
            for op in recipe['ops']:
                if op in measured:
                    total += measured[op]
                elif op in CREATE_SECONDS:
                    total += CREATE_SECONDS[op]
                else:
                    unknown.append(op)
            if unknown:
                return None, 'unknown: no time for ' + ', '.join(sorted(set(unknown))) + ' (machine_seconds in --rates)'
            return total, 'assumed: Create steps at 64 RPM, one at a time, no belt travel'
        if recipe['ticks']:
            return recipe['ticks'] / 20.0, 'recipe processing_time'
        if kind in CREATE_SECONDS:
            return CREATE_SECONDS[kind], 'assumed: Create at 64 RPM'
        return None, 'unknown: give machine_seconds["%s"] in --rates' % kind


def custom(config, fluids=()):
    """Our machines that work from code, as tools/reachability.py's add_custom has them, with their amounts from the config: the
    Spinner, Spout casting and the Electrolyzer. One whose config value is missing is left out (its item is then a dead end)."""
    out = []

    def recipe(kind, inputs, outputs):
        out.append(dict(kind=kind, id='code:' + kind, inputs=[(frozenset([i]), n) for i, n in inputs], outputs=outputs, dust={},
                        dust_only=None, ticks=None, energy=0.0, ops=[], ours=True))

    if config.get('spinnerThreads'):
        recipe('spinning', [(OURS + 'high_purity_graphite', 1)], {OURS + 'carbon_thread': config['spinnerThreads']})
    if config.get('castingAmount'):
        recipe('casting', [('fluid:' + OURS + 'liquid_silicon', int(config['castingAmount']))], {OURS + 'quartz_wafer': 1})
    if config.get('electrolyzerWater'):
        recipe('electrolysis', [('fluid:minecraft:water', int(config['electrolyzerWater']))],
               {'fluid:' + OURS + 'oxygen_gas': config.get('electrolyzerOxygen') or 0, 'fluid:' + OURS + 'hydrogen_gas': config.get('electrolyzerHydrogen') or 0})
    recipe('filling', [('minecraft:bucket', 1), ('fluid:minecraft:water', 1000)], {'minecraft:water_bucket': 1})
    for fluid in sorted(fluids):
        if fluid.startswith(OURS):
            recipe('filling', [('minecraft:bucket', 1), ('fluid:' + fluid, 1000)], {fluid + '_bucket': 1})
    return out


CONFIG_NAMES = ('trickle', 'scoop', 'craftTicks', 'energy', 'energyPerCraft', 'spinnerThreads', 'castingAmount', 'cycleTicks',
                'electrolyzerWater', 'electrolyzerOxygen', 'electrolyzerHydrogen')


def load(rates_file=None, dust_only=False):
    files = reachability.read_all()
    graph = reachability.Graph(files)
    recipes = [r for r in (parse(graph, path, data) for path, data in files if '/recipe/' in path) if r]
    with open(CONFIG) as file:
        source = file.read()
    config = {name: config_default(name, source) for name in CONFIG_NAMES}
    recipes += custom(config, graph.fluids)
    measured = None
    if rates_file:
        with open(rates_file) as file:
            measured = json.load(file)
    gathered = (reachability.SOURCES | reachability.asteroid_drops()) - MADE
    return Pace(graph, recipes, gathered, Rates(measured, config), dust_only)


def quantity(item, count):
    return '%g mB' % count if item.startswith('fluid:') else '%g' % count


def minutes(value):
    return '%.1f min' % value if value < 120 else '%.1f h' % (value / 60.0)


def report(pace, item, count, name=lambda i: i, drones=0):
    """The plan for COUNT of ITEM as lines of text, and the totals as a dict."""
    plan = pace.plan(item, count)
    lines = ['Pace: %d x %s (%s)' % (count, name(item), item), '', 'Steps, made in this order:']
    machine, machine_unknown = 0.0, []
    for step in reversed(plan['steps']):
        if step['seconds'] is None:
            machine_unknown.append(step['item'])
            time = 'time unknown (%s)' % step['how']
        else:
            machine += step['seconds']
            time = '%.0f s (%s)' % (step['seconds'], step['how'])
        lines.append('  %s %s: %d x %s [%s], %s' % (quantity(step['item'], step['wanted']), name(step['item']), step['crafts'], step['recipe'],
                                                    step['kind'], time))
    gather, gather_unknown, assumptions = 0.0, [], []
    lines += ['', 'Raw totals and the time to gather them:']
    for kind in sorted(plan['dust']):
        rate, how = pace.rates.dust_rate(kind)
        lines.append(gathered_line('dust ' + kind, plan['dust'][kind], rate, how))
        if rate:
            gather += plan['dust'][kind] / rate
        else:
            gather_unknown.append(kind)
    for raw in sorted(plan['raw']):
        rate, how = pace.rates.item_rate(raw)
        dead = '' if pace.leaf(raw) else ' (no recipe found and not gathered in deep space)'
        lines.append(gathered_line(name(raw) + ' ' + raw + dead, plan['raw'][raw], rate, how, raw.startswith('fluid:')))
        if rate:
            gather += plan['raw'][raw] / rate
        else:
            gather_unknown.append(raw)
    rate, how = pace.rates.energy_rate()
    lines.append(gathered_line('body energy', plan['energy'], rate, how))
    energy_minutes = plan['energy'] / rate if rate else None
    lines += ['', 'Time:', '  gathering: %s%s' % (minutes(gather), ', not counting ' + ', '.join(gather_unknown) if gather_unknown else ''),
              '  machines:  %s%s' % (minutes(machine / 60.0), ', not counting ' + ', '.join(machine_unknown) if machine_unknown else ''),
              '  energy:    %s' % (minutes(energy_minutes) if energy_minutes is not None else 'unknown'),
              '  estimate:  %s to %s (gathering alone; gathering then every machine step one after another)%s'
              % (minutes(gather), minutes(gather + machine / 60.0), ', plus what is unknown' if gather_unknown or machine_unknown else '')]
    if drones and plan['dust']:
        total = sum(plan['dust'].values())
        lines.append('  drones:    %s for all %g dust, %d drones at %g a minute each (measured 2026-12-21, a tank near the cloud), you doing other things'
                     % (minutes(total / (drones * DRONE_DUST)), total, drones, DRONE_DUST))
    assumptions = ['every milestone the recipes need is reached, and every machine is built already (machines are not priced)',
                   'by-products are thrown away; a chance output counts at its odds; each item is made in one go',
                   'no flying between clouds, rocks and machines, and no trips to empty a full dust meter into a Dust Tank',
                   'the recipe for each item is the one with the fewest dead ends, then the fewest steps, ours first'
                   + (', at the Replicator\'s dust-only price where offered' if pace.dust_only else '')]
    if pace.rates.seconds:
        assumptions.append('measured rates: %.0f s of play, every minute of it counted, the stretches between too' % pace.rates.seconds)
    lines += ['', 'Assumptions:'] + ['  - ' + a for a in assumptions]
    return lines, dict(plan, gather_minutes=gather, machine_minutes=machine / 60.0, unknown=gather_unknown + machine_unknown)


def gathered_line(label, total, rate, how, fluid=False):
    unit = ' mB' if fluid else ''
    if rate:
        return '  %s: %g%s, at %.2f%s a minute (%s): %s' % (label, total, unit, rate, unit, how, minutes(total / rate))
    return '  %s: %g%s, rate %s' % (label, total, unit, how)


def main(argv=None):
    parser = argparse.ArgumentParser(description='How long N of an item would take a survival player, from the recipes and rates.')
    parser.add_argument('item')
    parser.add_argument('count', nargs='?', type=int, default=1)
    parser.add_argument('--rates', help='a rates JSON (debug pace stop writes one under run/debug/)')
    parser.add_argument('--dust-only', action='store_true', help='pay the Replicator\'s dust-only price where it offers one')
    parser.add_argument('--drones', type=int, default=0, metavar='N', help='also say how long N helper drones take to bring the dust')
    parser.add_argument('--json', action='store_true', help='the totals as JSON, not text')
    args = parser.parse_args(argv)
    item = args.item if ':' in args.item else OURS + args.item
    pace = load(args.rates, args.dust_only)
    if not pace.by_output.get(item) and not pace.leaf(item):
        raise SystemExit('pace: no recipe makes %s' % item)
    lang = progression.load_lang()
    lines, totals = report(pace, item, args.count, lambda i: progression.name_of(lang, i), args.drones)
    print(json.dumps(totals, indent=1, sort_keys=True) if args.json else '\n'.join(lines))


if __name__ == '__main__':
    main()
