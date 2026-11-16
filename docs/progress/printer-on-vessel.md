## 2026-11-16: a test for the Blueprint Printer on a vessel
Blueprints polish (build order step 6), test only. The printer's two "on a vessel" checks (`BlueprintPrinterBlockEntity.step`: the printer in a ship's plot, and the deployed schematic's anchor in one) had no test; they are the plot cases a player can reach (a printer placed on a ship, a schematic deployed on a ship block). The Swarm's own plot check stays a guard only (a body's eyes are never near plot coordinates).

- **Test:** `BlueprintPrinterGameTests.aPrinterOnAVesselOrForOneDoesNotPrint` (main suite, X 547,000, batch `blueprint_printer`). A 5 x 5 deck with a printer on it is assembled into a ship (`HeldDecks.build`); the printer aboard gets a schematic deployed in open space beside the deck, and a printer in open space, with 20 iron in a chest below it, gets one deployed on the deck, above its top. Both have a full buffer. After four intervals both read `ON_A_VESSEL`, neither box holds a block, the chest still holds 20 iron and neither buffer has spent anything. It shows that a printer in a ship's plot does tick (it read on a vessel, not empty).
- `SchematicPrintGameTests.saveL`, `deployedAt` and `filled` are package-private now, so the printer test makes its schematic the same way.
- **Faults seen to fail** (`tools/fault.py`, one cold run, 2 of 2 caught): without the printer's own plot check it failed on "aboard a vessel it reads FAR"; without the anchor's, on "with a schematic deployed on a vessel it reads FAR".
- `docs/design/ships-and-stations.md` (The Blueprint Printer, Printing) names the test.

## Known issues
- None new.

## Decisions pending (for the owner)
- None new.
