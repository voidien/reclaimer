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
    lines = open(os.path.join(ROOT, 'docs/reachability.md')).read().split('\n')
    if len(lines) < 3 or lines[2] != reachability.HEADER:
        problems.append('docs/reachability.md\'s third line is not the tool\'s header: run python3 tools/reachability.py')
    for problem in problems:
        print('FAIL: ' + problem)
    if problems:
        sys.exit(1)
    print('ok reachability.md header is the same on every machine')


if __name__ == '__main__':
    main()
