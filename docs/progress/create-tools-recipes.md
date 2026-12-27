## Fabricator: the Wand of Symmetry and the Plunger Launcher can be made in deep space (create-tools-recipes, 2026-12-26)
- Closes: n1226z-i-unmakeable-create
- **What changed:** two recipes of ours in the Fabricator, both open from the start. Create's Wand of Symmetry takes an ender pearl and obsidian, and Simulated's Plunger Launcher two slimeballs; nothing in the game gives those. Dust stands for them, and the rest is as in their own recipes, which are unchanged.
- **Wand of Symmetry** (`fabricator/wand_of_symmetry`): a Precision Mechanism, a brass ingot, 3 glass, 8 Silicate, 4 Ice and 4 Carbon.
- **Plunger Launcher** (`fabricator/plunger_launcher`): a Precision Mechanism, an Andesite Alloy, a Fluid Pipe, a Rope Coupling, 2 copper ingots, 4 Ice and 8 Carbon. That is Super Glue's dust for two slimeballs.
- Metal and glass are taken by the shared `c:` tags. Each takes 4 energy and 5 seconds.

Tests: `theFabricatorMakesTheWandOfSymmetry` and `theFabricatorMakesThePlungerLauncher` (`FabricatorGameTests`): open from the start, refused a unit of Carbon short with nothing taken, every part and all the dust taken, one item out. Seen to fail (`tools/fault.py`, 2 of 2): a unit of Carbon less, and one copper ingot in place of two.

Known issues: none.

Not seen in a client: the two rows in the Fabricator's list and in JEI; both draw any recipe of the Fabricator the same way.

## Decisions pending (for the owner)
- (n1226z-da-tool-prices) Both prices are placeholders: 8 Silicate, 4 Ice and 4 Carbon in place of the Wand's ender pearl and obsidian, 4 Ice and 8 Carbon in place of the Launcher's two slimeballs. Recommended: keep them. The other option is a dearer Wand, since it saves the most building time.
