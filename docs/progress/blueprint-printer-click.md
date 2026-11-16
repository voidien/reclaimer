## Blueprints: a deployed schematic loads the Blueprint Printer by hand (2026-11-15, build-order step 6, PR 4b)
- **The problem:** Create's client takes every right-click made with a schematic in the main hand, on any block but its Schematicannon and Deployer, for its schematic tools (`SchematicHandler.onMouseInput`), and cancels it. So the click never reached the Blueprint Printer, and a player could not load it.
- **The fix:**
  - `mixin/SchematicClickMixin` (client, at the head of `onMouseInput`) lets the click through, as Create does for its own Schematicannon.
  - The rule is in `blueprint/SchematicClicks.takes`: a deployed schematic in the main hand, aimed at a block of the new block tag `#void_reclaimer:takes_schematics` (the printer, by datagen).
  - A schematic not yet deployed keeps Create's deploy tool wherever it is aimed. A sneaking click stays Create's, as before.
- **Tests:**
  - `BlueprintPrinterGameTests.aDeployedSchematicGoesPastCreatesToolsOnlyOntoABlockThatTakesIt` checks the rule. A deployed schematic on the printer passes. A schematic not yet deployed on the printer, a deployed one on a chest, and paper do not.
  - **In the client** (`tools/client-test/quick.sh`, creative, deep space): a printer was set 3 blocks ahead, and a deployed schematic given and held. Create's tool hint was on screen. One right-click loaded the printer (`/data get block` showed the schematic).
  - **Seen to fail:** with `SchematicClickMixin` taken out of `void_reclaimer.mixins.json` and the client restarted, the same click with the same aim (screenshot) left the printer empty.

## Known issues
- None new. The printer's other known issues are in its own entry (`blueprint-printer`).

## Decisions pending (for the owner)
- None new.
