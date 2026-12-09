## Body: the Heavy Salvage Tool (2026-12-08, heavy-salvage-tool)

- A new tool module, `heavy_salvage_tool` (type `heavy_salvage`), Mech and up (`withMinSize(MECH)`), tier 2, mass 0.5, from the Replicator at Expansion (placeholder price: 60 Metallic, 30 Silicate, 30 Carbon, 1 power cell, 4 plates, 120 s). The owner's answers: rows n1207c-heavy-cutter, n1207c-heavy-name, n1207c-more-min-size.
- `ToolModuleType.cutsHeavyParts()` (API, false by default) and the block tag `#void_reclaimer:heavy_salvage` (empty here; the engine assembly, reactor housing and cargo crane join it in heavy-part-blocks). `salvage/HeavySalvage`: a heavy part's break speed is 0 for any tool or hand that does not cut heavy parts, and a break that gets through anyway is refused with an action-bar line. Creative breaks it as anything.
- HUD tool line: short name HEAVY; tooltip and Replicator description.
- Tests: `HeavySalvageGameTests.aDroneCantCarryAHeavySalvageTool` (a Drone with a Mk II core refuses it as too small, a Mech takes it) and `onlyTheHeavySalvageToolCutsAHeavyPart` (on the test pack's heavy block, waxed chiseled copper: the Salvage Tool makes no headway and can't break it; the Heavy Salvage Tool cuts it at speed 20 or more).
- Seen to fail: with the tool's min size gone (a Drone took it: first missed, since the Drone's Mk I core refused it on tier; the test now fits a Mk II core first), the break speed gate gone ("the Salvage Tool makes headway"), the break refusal gone ("the Salvage Tool broke a heavy part") and the tool type's cutsHeavyParts false ("the Heavy Salvage Tool cuts slowly").
- Docs: `docs/design/replicator-and-tools.md`, `docs/design/extension-points.md` (the method and the tag), `docs/progression.md`.
- Placeholder art: `textures/item/heavy_salvage_tool.png` (the Salvage Tool's, recoloured rust). No module model yet: it draws the plain stand-in on the body (`ModuleModelsListedTest.NO_MODEL_YET`).
- No CC peripheral: an item with no block and no state.
- Not seen in a client: a tooltip, a Replicator line, the HUD short name and an action-bar line; owed to the stretch's batch client look.
- Old wording: none.
- Known issues: none.

## Decisions pending
- n1208j-heavy-tool-price (open): the Heavy Salvage Tool's price. Default taken: 60 Metallic, 30 Silicate, 30 Carbon, 1 power cell, 4 plates, 120 s, at Expansion. Options: keep it; cheaper (about the Mining Laser's 50/40/30/40 with a cell and a circuit); dearer (a superconductor too).
- n1208j-heavy-tool-salvages (open): should the Heavy Salvage Tool also do the Salvage Tool's work (fast breaks and the dust refund on salvageable blocks)? Default taken: no, it only cuts heavy parts, so a Mech carries both. Options: no; yes, it does both.
- n1208j-da-heavy-speed (decided alone): it cuts a heavy part at speed 20, as fast as the Salvage Tool takes a salvageable block apart; why: a placeholder that leaves the cut's time to the block's hardness.
- n1208j-da-heavy-test-block (decided alone): the test pack tags waxed chiseled copper as a heavy part, so the GameTest covers a pack's own heavy block; why: the tag is an extension point and needs a test of its own.
