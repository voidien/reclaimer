#!/usr/bin/env python3
"""Tests that docs/reachability.md's header does not depend on the machine that wrote it: no count of the recipes it read, which differs by
the jars on each machine (t1126b-reachability-count, 2026-11-26), and that the committed file carries the tool's own header, so a regeneration
on either machine is a no-op unless what a player can get changed. Reads the tool's text and the doc; it does not run the tool (it needs the jars)."""
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
sys.path.insert(0, HERE)
import reachability  # noqa: E402  (importing it runs nothing: main() is behind __main__)


def main():
    problems = []
    if re.search(r'\d', reachability.HEADER):
        problems.append('the header carries a number: ' + reachability.HEADER)
    source = open(os.path.join(HERE, 'reachability.py')).read()
    if re.search(r'len\(graph\.recipes\)', source):
        problems.append('the tool writes the length of its recipe list into the doc')
    if reachability.missing({'minecraft': 1756, 'create': 1163, 'tfmg': 590}):
        problems.append('a whole read (1756 minecraft and 1163 create recipes) is called short')
    if len(reachability.missing({})) != 2 or 'create' not in ' '.join(reachability.missing({'minecraft': 1756})):
        problems.append('a read with no recipes, or none of Create, is not called short')
    counts = reachability.recipe_counts([{'outputs': ['minecraft:stick']}, {'outputs': ['create:cogwheel']}, {'outputs': ['create:shaft']}, {'outputs': []}])
    if dict(counts) != {'minecraft': 1, 'create': 2, '?': 1}:
        problems.append('recipes are not counted by the namespace of their first output: ' + str(dict(counts)))
    graph = reachability.Graph.__new__(reachability.Graph)
    graph.tags = {('fluid', 'void_reclaimer:coolant'): {'void_reclaimer:coolant_fluid'}, ('item', 'c:ingots'): {'minecraft:iron_ingot'}}
    if graph.groups({'type': 'neoforge:tag', 'amount': 250, 'tag': 'void_reclaimer:coolant'}) != [{'fluid:void_reclaimer:coolant_fluid'}]:
        problems.append('a NeoForge fluid tag ingredient is not read as its fluids: '
                        + str(graph.groups({'type': 'neoforge:tag', 'amount': 250, 'tag': 'void_reclaimer:coolant'})))
    if graph.groups({'tag': 'c:ingots'}) != [{'minecraft:iron_ingot'}]:
        problems.append('an item tag ingredient is not read as its items')
    graph.fluids, graph.recipes = set(), []
    graph.add('create/recipe/mechanical_crafting/wheel.json', {
        'type': 'create:mechanical_crafting', 'pattern': [' I ', 'ISI'], 'key': {'I': {'tag': 'c:ingots'}, 'S': {'item': 'create:shaft'}},
        'result': {'id': 'create:crushing_wheel', 'count': 2}})
    made = graph.recipes[0]
    if sorted(map(sorted, made['inputs'])) != [['create:shaft'], ['minecraft:iron_ingot']] or made['outputs'] != ['create:crushing_wheel']:
        problems.append('a Mechanical Crafter\'s recipe is not read by its pattern and key (n1226t-i-reachability-mechanical): ' + str(made))
    if ['create:mechanical_crafter'] not in made['stations']:
        problems.append('a Mechanical Crafter\'s recipe does not ask for a Mechanical Crafter: ' + str(made['stations']))
    page = ('| Nothing | 4 of 4 | 3 of 3 | 438 |\n| A crafting grid | 4 of 4 | 2 of 3 | 438 |\n| Gone | 1 of 4 | 0 of 3 | 9 |\n')
    if reachability.table(page) != {'Nothing': (4, 3, 438), 'A crafting grid': (4, 2, 438), 'Gone': (1, 0, 9)}:
        problems.append('the table is not read: ' + str(reachability.table(page)))
    fell = reachability.drops(page, page.replace('| Nothing | 4 of 4 | 3 of 3 | 438 |', '| Nothing | 4 of 4 | 3 of 3 | 437 |')
                              .replace('| A crafting grid | 4 of 4 | 2 of 3 |', '| A crafting grid | 3 of 4 | 3 of 3 |').replace('| Gone |', '| Renamed |'))
    if fell != ['"Nothing", Create items: 438 before, 437 now', '"A crafting grid", Starship items: 4 before, 3 now']:
        problems.append('a count that fell is not named, or one that rose or a renamed row is (n1217q-idea-reach-count-verify): ' + str(fell))
    if reachability.drops(page, page):
        problems.append('the same page reads as a drop')
    if reachability.computers(set(reachability.COMPUTERS[1:])) != 'Computers and what joins them, with nothing added: 9 of 10 (not computer).':
        problems.append('a computer that can\'t be made is not named: ' + reachability.computers(set(reachability.COMPUTERS[1:])))
    lines = open(os.path.join(ROOT, 'docs/reachability.md')).read().split('\n')
    if reachability.computers(set(reachability.COMPUTERS)) not in lines:
        problems.append('docs/reachability.md does not say that every computer can be made (the owner, 2026-12-26): '
                        + str([line for line in lines if line.startswith('Computers')]))
    if len(lines) < 3 or lines[2] != reachability.HEADER:
        problems.append('docs/reachability.md\'s third line is not the tool\'s header: run python3 tools/reachability.py')
    for problem in problems:
        print('FAIL: ' + problem)
    if problems:
        sys.exit(1)
    print('ok reachability.md header is the same on every machine')


if __name__ == '__main__':
    main()
