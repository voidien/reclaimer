## The recipe tools read what a Mechanical Crafter's recipe takes (2026-12-26)

- Closes: n1226t-i-reachability-mechanical
- **What was wrong:** `tools/reachability.py` and `tools/pace.py` read `create:mechanical_crafting` with Create's other recipes, by a list of ingredients. It has none: it has a pattern and a key, as a crafting table's recipe has. So all that a Mechanical Crafter makes seemed to need nothing: reachable at once in the first, free in the second (a Crushing Wheel cost 0 of everything).
- **The fix:** both read the pattern and the key. A Crushing Wheel is now made in the Fabricator, from its true price.
- **The page fell by one, and it is meant:** `docs/reachability.md` says 456 Create items where it said 457. The one is the Wand of Symmetry, which takes an ender pearl and obsidian; nothing in the game gives them. Land with `REACH_DROP_OK=1`. The four Starship items and the three payloads stay as they were.
- **More that has no way to it, on paper:** Simulated's Plunger Launcher takes a slimeball. The page does not count that mod. TFMG's engines and potato cannons are out too, but by the tool's fault: it knows no machine for TFMG's casting, nor for its vat, so it finds no way to its steel and aluminium. No table counts TFMG's items, so the page is not wrong for it; left as it is.

Tests: `tools/test_reachability.py` and `tools/test_pace.py`, a made-up Mechanical Crafter's recipe in each.

Seen to fail: `tools/fault.py`, 4 of 4 caught (each tool with the kind taken out of its test for a pattern, reachability's station lost, pace's time lost).

Not seen in a client: tools only.

Known issues: none new.

## Ideas for the owner
- (n1226z-i-unmakeable-create) **A way to the Wand of Symmetry and the Plunger Launcher, or none on purpose.** By the recipes neither can be made: they take an ender pearl and obsidian, and a slimeball, which nothing in the game gives. A recipe of ours in the Fabricator would open each; hiding them in JEI would say that they are not part of this game. (2026-12-26)
- (n1226z-i-fold-check-first) **Check a branch's notes before its heavy job.** `python3 tools/progress_fold.py --check` takes a second, and a landing that fails on its note today finds out after it has waited for the heavy slot. `tools/heavy.sh` could run it first when its job is a ship. (2026-12-26)
