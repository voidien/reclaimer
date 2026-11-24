## A Codex page "Rock and ore", and the Starship objective names a rock (2026-11-24, rock-and-ore-page)
**Asked by:** the owner, Running page row `n1124c-no-word-of-rocks` (answered 2026-11-24: a Codex page "Rock and ore", opened by the Mech, and the Starship objective's first line names a rock).

**Why:** in the replay of 2026-11-24 a new Mech's objective read "Starship, 0 of 4 items made; next: Coolant Frame Plate" and nothing said that the plate is pressed, that the press is andesite and iron, or that both are in a rock. The Codex named rock once.

**Changed:**
- `codex/BuiltinCodex`: the page `rock` ("Rock and ore"), under Making, order 100 (between Machines and Helm), opening at Expansion, its icon Metallic Asteroid Rock, its Recipes button the Matter Harvester. Generated `codex/rock.json`.
- Its text: "Past dust, what I need is in rock. Asteroids of Silicate and Metallic rock hold andesite, and ore in their seams; a big one pulls at me as I come near. Rock breaks only to a drill: the Matter Harvester takes its blocks whole, and grinds ore to dust. The Fabricator makes iron from Metallic dust, and from iron and andesite the Create machines, the press first, that make what the Replicator can't." The facts are the game's: andesite veins are in Silicate and Metallic rock (`asteroid/BuiltinVeins`), a rock of about 500 blocks pulls, `fabricator/iron_ingot` takes 4 Metallic.
- The Starship milestone's hint (the dim line under its objective, and the goal a locked recipe shows): "Reach Expansion, mine a rock for andesite and iron, and make a Coolant Frame Plate, a Carbon Composite Plate, a High-Efficiency Solar Cell and a Micro-Alloy Sheet". `docs/recipes.md` regenerated.
- `docs/design/ui.md` says it.

**Not changed:** what Starship asks for, and how a rock is found (the row's other options, the pulse answering with a rock and a far rock's faint point, were not ticked).

**Tests:** `CodexEntryTest.theRockPageOpensWithTheMechAndGivesTheThread` (the page opens at Expansion, its text names andesite, ore, a drill, the Matter Harvester, the Fabricator, iron and the press, and the Starship hint names a rock before the plates); `theBuiltInPagesAreWhole` now asks for thirteen files.

**Fault checks:** 2 of 2 caught. `rock.json` opening at Diversified: `theRockPageOpensWithTheMechAndGivesTheThread` failed ("expected: <void_reclaimer:expansion> but was: <void_reclaimer:diversified>"); the hint without its rock in `en_us.json`: the same test failed ("the rock comes before the plates").

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in a later note.

**Known issues:** none new.

- Closes: n1124c-no-word-of-rocks
