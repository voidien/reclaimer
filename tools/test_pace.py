#!/usr/bin/env python3
"""Tests tools/pace.py on recipes made up here, with no jars: the counts it reads from each recipe kind, the recipe it picks, the
demand it adds up, the rates it uses and names, and that it reads the rates file `/void_reclaimer debug pace stop` writes (the sample
the Java side's PaceTallyTest writes the same of, src/test/resources/pace-rates-sample.json)."""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
import pace  # noqa: E402
import reachability  # noqa: E402

V = 'void_reclaimer:'


def graph():
    made = reachability.Graph.__new__(reachability.Graph)
    made.tags = {('item', 'c:plates'): {V + 'plate'}}
    made.fluids = {'minecraft:water', V + 'liquid_silicon'}
    return made


def shaped(out, count, pattern, key):
    return {'type': 'minecraft:crafting_shaped', 'pattern': pattern, 'key': {k: {'item': v} for k, v in key.items()},
            'result': {'id': out, 'count': count}}


def replicator(out, count, cost, inputs=(), ticks=100, dust_only=None):
    data = {'type': 'void_reclaimer:replicator', 'milestone': V + 'first_dust', 'cost': cost, 'ticks': ticks,
            'inputs': [{'count': n, 'ingredient': {'item': i}} for i, n in inputs], 'result': {'id': out, 'count': count}}
    if dust_only:
        data['dust_only'] = dust_only
    return data


def make(recipes, gathered=(), rates=None, config=None, dust_only=False):
    made = graph()
    parsed = [pace.parse(made, 'void_reclaimer/recipe/' + name + '.json', data) for name, data in recipes.items()]
    return pace.Pace(made, [p for p in parsed if p], gathered, pace.Rates(rates, config or {}), dust_only)


def main():
    problems = []
    made = graph()
    table = pace.parse(made, 'void_reclaimer/recipe/t.json', shaped(V + 'table', 2, ['AAA', 'ABA'], {'A': V + 'plate', 'B': V + 'core'}))
    if sorted((sorted(g)[0], n) for g, n in table['inputs']) != [(V + 'core', 1), (V + 'plate', 5)] or table['outputs'] != {V + 'table': 2}:
        problems.append('a shaped recipe\'s inputs are not counted from its pattern: ' + str(table))
    wheel = pace.parse(made, 'create/recipe/mechanical_crafting/wheel.json', dict(
        shaped(V + 'wheel', 2, ['AAA', 'ABA'], {'A': V + 'plate', 'B': V + 'core'}), type='create:mechanical_crafting'))
    if (sorted(count for _, count in wheel['inputs']), wheel['outputs'], wheel['ops']) != ([1, 5], {V + 'wheel': 2.0}, ['mechanical_crafting']):
        problems.append('a Mechanical Crafter\'s recipe is not read by its pattern and key (n1226t-i-reachability-mechanical): ' + str(wheel))
    sequence = {'type': 'create:sequenced_assembly', 'ingredient': {'item': V + 'frame'}, 'loops': 3, 'transitional_item': {'id': V + 'part'},
                'sequence': [{'type': 'create:deploying', 'ingredients': [{'item': V + 'part'}, {'item': V + 'cell'}]},
                             {'type': 'create:filling', 'ingredients': [{'item': V + 'part'}, {'type': 'neoforge:single', 'amount': 250, 'fluid': 'minecraft:water'}]},
                             {'type': 'create:pressing', 'ingredients': [{'item': V + 'part'}]}],
                'results': [{'id': V + 'payload'}, {'id': V + 'scrap', 'chance': 0.1}]}
    seq = pace.parse(made, 'void_reclaimer/recipe/s.json', sequence)
    if sorted((sorted(g)[0], n) for g, n in seq['inputs']) != [('fluid:minecraft:water', 750), (V + 'cell', 3), (V + 'frame', 1)]:
        problems.append('a sequenced assembly\'s step inputs are not taken once a loop, the transitional item left out, a fluid in mB: ' + str(seq['inputs']))
    if seq['ops'] != ['deploying', 'filling', 'pressing'] * 3 or seq['outputs'] != {V + 'payload': 1.0}:
        problems.append('a sequenced assembly\'s steps are not run once a loop, or its junk counts as its result: ' + str(seq))
    rep = pace.parse(made, 'void_reclaimer/recipe/r.json', replicator(V + 'truss', 8, {V + 'metallic': 1.0}, [(V + 'plate', 2)], 400, {V + 'metallic': 3.0}))
    if rep['dust'] != {V + 'metallic': 1.0} or rep['dust_only'] != {V + 'metallic': 3.0} or rep['ticks'] != 400 or rep['inputs'][0][1] != 2:
        problems.append('a Replicator design\'s cost, dust-only price, ticks or input count is not read: ' + str(rep))
    gone = dict(shaped(V + 'x', 1, ['A'], {'A': V + 'plate'}), **{'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'not_in_pack'}]})
    if pace.parse(made, 'void_reclaimer/recipe/g.json', gone) is not None:
        problems.append('a recipe for a mod not in the pack is priced')

    # Demand: two consumers' needs are added before the crafts are rounded up; a recipe makes 4, so 6 wanted is 2 crafts, not 3.
    world = make({'plate': replicator(V + 'plate', 4, {V + 'metallic': 2.0}, ticks=40),
                  'a': shaped(V + 'a', 1, ['AAA'], {'A': V + 'plate'}), 'b': shaped(V + 'b', 1, ['AAA'], {'A': V + 'plate'}),
                  'top': shaped(V + 'top', 1, ['AB'], {'A': V + 'a', 'B': V + 'b'})})
    plan = world.plan(V + 'top', 1)
    plates = [s for s in plan['steps'] if s['item'] == V + 'plate']
    if not plates or plates[0]['crafts'] != 2 or plan['dust'] != {V + 'metallic': 4.0}:
        problems.append('demand is not added up before rounding to whole crafts: ' + str(plan))
    if [s['item'] for s in plan['steps']][0] != V + 'top' or [s['item'] for s in plan['steps']][-1] != V + 'plate':
        problems.append('the steps are not in order from the item down: ' + str([s['item'] for s in plan['steps']]))

    # The pick: a dead end loses to a longer way from what is gathered; a cycle (gear from block, block from gear) ends.
    world = make({'short': shaped(V + 'gear', 1, ['A'], {'A': V + 'unobtainium'}),
                  'long1': shaped(V + 'gear', 1, ['A'], {'A': V + 'rod'}), 'long2': shaped(V + 'rod', 1, ['A'], {'A': 'minecraft:raw_iron'}),
                  'cycle1': shaped(V + 'block', 1, ['A'], {'A': V + 'gear'}), 'cycle2': shaped(V + 'gear', 9, ['A'], {'A': V + 'block'})},
                 gathered={'minecraft:raw_iron'})
    plan = world.plan(V + 'gear', 2)
    if plan['raw'] != {'minecraft:raw_iron': 2.0} or [s['recipe'] for s in plan['steps']] != ['void_reclaimer:long1', 'void_reclaimer:long2']:
        problems.append('the pick is not the way with no dead end, or a cycle was followed: ' + str(plan))
    world = make({'only': shaped(V + 'wafer', 1, ['A'], {'A': V + 'unobtainium'})})
    plan = world.plan(V + 'wafer', 1)
    if plan['raw'] != {V + 'unobtainium': 1.0}:
        problems.append('a dead end is not kept as a raw need: ' + str(plan))
    lines, totals = pace.report(world, V + 'wafer', 1)
    text = '\n'.join(lines)
    if 'no recipe found' not in text or 'items_per_minute["void_reclaimer:unobtainium"]' not in text or V + 'unobtainium' not in totals['unknown']:
        problems.append('an unknown rate is not named with the key that would give it:\n' + text)

    # Rates: the config's default named, a measured one over it, and the dust-only price when asked.
    world = make({'plate': replicator(V + 'plate', 1, {V + 'metallic': 2.0}, [(V + 'scrap', 1)], ticks=40, dust_only={V + 'metallic': 6.0})},
                 gathered={V + 'scrap'}, config={'trickle': 0.1, 'scoop': 0.1, 'energy': 1.5})
    rate, how = world.rates.dust_rate(V + 'metallic')
    if abs(rate - 33.0) > 1e-9 or 'assumed' not in how or 'scoop 0.1' not in how:
        problems.append('the default dust rate is not the config\'s, flying 10 a second at density 0.5, named: %s %s' % (rate, how))
    plan = world.plan(V + 'plate', 3)
    if plan['raw'] != {V + 'scrap': 3.0} or abs(plan['energy'] - 3 * 2.0 * 1.5) > 1e-9 or plan['steps'][0]['seconds'] != 6.0:
        problems.append('a Replicator step\'s time (ticks / 20) or energy (config energy a second) is wrong: ' + str(plan))
    cheap = make({'plate': replicator(V + 'plate', 1, {V + 'metallic': 2.0}, [(V + 'scrap', 1)], dust_only={V + 'metallic': 6.0})},
                 gathered={V + 'scrap'}, dust_only=True).plan(V + 'plate', 3)
    if cheap['raw'] or cheap['dust'] != {V + 'metallic': 18.0}:
        problems.append('--dust-only does not pay the dust-only price in place of the inputs and cost: ' + str(cheap))
    with open(os.path.join(ROOT, 'src/test/resources/pace-rates-sample.json')) as file:
        sample = json.load(file)
    measured = pace.Rates(dict(sample, machine_seconds={'replicator': 1.0}), {'trickle': 0.1, 'scoop': 0.1})
    rate, how = measured.dust_rate(V + 'metallic')
    if how != 'measured' or rate != sample['dust_per_minute'][V + 'metallic']:
        problems.append('a dust rate in the stopwatch\'s file is not used: %s %s' % (rate, how))
    item = sorted(sample['items_per_minute'])[0]
    if measured.item_rate(item) != (sample['items_per_minute'][item], 'measured'):
        problems.append('an item rate in the stopwatch\'s file is not used: ' + str(measured.item_rate(item)))
    if pace.Rates({'dust_per_minute': {'ice': 5}}).dust_rate(V + 'ice') != (5.0, 'measured'):
        problems.append('a bare dust kind in a rates file is not read as ours')
    world = make({'plate': replicator(V + 'plate', 1, {V + 'metallic': 2.0}, ticks=400)}, rates={'machine_seconds': {'replicator': 1.0}})
    if world.plan(V + 'plate', 2)['steps'][0]['seconds'] != 2.0:
        problems.append('a measured machine time does not replace the recipe\'s ticks')
    if pace.config_default('scoop', 'X = B.defineInRange("scoop", 1_000.5, 0.0, 9.0);') != 1000.5 or pace.config_default('nope', 'x') is not None:
        problems.append('a config default is not read, or a missing one is not None')
    if pace.config_default('trickle') is None or pace.config_default('craftTicks') is None:
        problems.append('Config.java no longer defines trickle or craftTicks once by those names: tools/pace.py reads them')
    # Our fluids' buckets are filled by a Spout, vanilla's lava is not ours to price, and --drones says the time for all the dust.
    filled = {out: r for r in pace.custom({}, {V + 'purified_water', 'minecraft:lava'}) for out in r['outputs']}
    bucket = filled.get(V + 'purified_water_bucket')
    if bucket is None or sorted((sorted(g)[0], n) for g, n in bucket['inputs']) != [('fluid:' + V + 'purified_water', 1000), ('minecraft:bucket', 1)]:
        problems.append('a bucket of our fluid is not a bucket and 1000 mB of it: ' + str(bucket))
    if 'minecraft:lava_bucket' in filled:
        problems.append('a bucket of a fluid that is not ours is priced as if we made it')
    world = make({'plate': replicator(V + 'plate', 1, {V + 'metallic': 300.0, V + 'ice': 120.0}, ticks=40)})
    text = '\n'.join(pace.report(world, V + 'plate', 1, drones=2)[0])
    if 'drones:    60.0 min for all 420 dust, 2 drones at 3.5' not in text:
        problems.append('--drones does not give all the dust over the drones\' rate:\n' + text)
    if 'drones:' in '\n'.join(pace.report(world, V + 'plate', 1)[0]):
        problems.append('the drones line shows with no --drones')
    for problem in problems:
        print('FAIL: ' + problem)
    if problems:
        sys.exit(1)
    print('ok pace: counts, picks, demand and rates')


if __name__ == '__main__':
    main()
