## Machines: every part of a computer can be made in deep space (computer-parts, 2026-12-26)
Step 2 of the computers and servers plan. The owner's answer (`n1226s-computers-parts`): in the Fabricator, from dust and our own parts.
- **What changed:** the Fabricator makes three blank circuit boards (3 copper sheets, 6 Silicate, 3 Carbon), two capacitors (an iron nugget, a copper wire, 2 Carbon) and four LEDs (a redstone, a copper wire, 4 Silicate). Nothing else kept a computer, laptop, server, rack, router, monitor or camera out of reach.
- **The recipe checker** (`tools/reachability.py`) knows the addon's Circuit Workbench, whose boards, hardware and finished computers have no recipe file, and its page ends with how many of ten computer items can be made: 10 of 10.
- **Still out of reach until the resources plan:** the addon's Chip Fab (diamonds) and its printer (ink).

Tests: `theFabricatorMakesTheComputerPartsSpaceLacks`; `tools/test_reachability.py` holds the page to 10 of 10.

Seen to fail (`tools/fault.py`, two faults, both caught): the LED one Silicate dearer, a board fewer. With the three recipes taken out the checker says 3 of 10.

Not seen in a client: recipes only, in the Fabricator's list and JEI like the others.

## Decisions pending (for the owner)
- (n1226y-parts-price) **The three computer parts' prices and when they open.** Taken alone: 2 to 9 dust a batch, open from the start, since the copper wire already asks for a Rolling Mill. Recommended: keep.
