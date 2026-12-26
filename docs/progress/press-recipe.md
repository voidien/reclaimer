## 2026-12-25: the Powered Press can be made (`press-recipe`)
"Made and reached" of the owner's Powered Press (rows `n1225w-press-go` and `n1225w-press-price`): until now it was in creative mode only.
- **Recipe:** `replicator/powered_press`, in the Blocks tab, opens at Expansion with the Power Cell. The owner's price: a Mechanical Press, 2 Power Cells, 2 circuits, 4 plates and 60 dust. The components are our own kinds by tag (`void_reclaimer:components/...`), as every Expansion recipe takes them, so a stand-in serves. The 60 is what it costs beside its components, so there is no second price in dust alone, as with the Survey Scanner.
- **JEI:** the Powered Press is shown as a place for Create's own Pressing category.
- Its line in the Replicator is the one under its name. The wiki and the test's list of items with no recipe no longer say it is creative only.
- `docs/progression.md`, `docs/recipes.md` made again; `docs/reachability.md` does not change.
- Tests: `EveryItemHasARecipeOrAReasonTest` (its reason for having none is gone), `PoweredPressRecipeTest`, `PressingPlacesTest`, `PoweredPressGameTests.theReplicatorMakesAPressFromExpansionOn`.
- Seen to fail (`tools/fault.py`): 8 of 8 faults: another block for the Mechanical Press, 70 dust, an earlier milestone (in the unit test and in the game), another JEI category, one Power Cell, another item made (in the game and in the list of items with no recipe).
- Still to come: its Ponder scene. The moving ram, light and sound are `press-look`.
- Client look (2026-12-25): the recipe in the Replicator and in JEI (30, 15 and 15 dust, 90 seconds, Expansion), and the press beside JEI's Pressing recipes.
- The owner's answers of 2026-12-25: 30 Metallic, 15 Silicate and 15 Carbon (`n1225y-press-dust-kinds`); 90 seconds (`n1225y-press-time`).
