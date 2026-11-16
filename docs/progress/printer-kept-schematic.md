## 2026-11-16: the Blueprint Printer keeps a schematic it can't read off the client
Blueprints polish (build order step 6). A printer holding a schematic it can't read (a gone mod's component on it) keeps it as saved, as extensibility rule 9 asks, but its update tag was its save, so the client was sent the kept schematic at every update, could not read it either, and logged "keeps a schematic it can't read" each time (as the Fabricator's pattern did before `keep-unread-items`).

- **The fix:** `BlueprintPrinterBlockEntity.getUpdateTag` leaves the kept schematic out and says only `schematic_kept`; `keepsUnread()` reads either side. The save is unchanged.
- **Test:** `KeptItemsGameTests.aBlueprintPrinterKeepsASchematicItCantRead`, the printer's first test of rule 9: a schematic with a gone mod's component is kept, written back whole with the printer's FE, and no other is taken over it; the client's copy keeps none and knows one is kept; the printer reads unreadable; with the mod back the same entry reads.
- **Faults seen to fail:** FAULT_LINES
- Docs: `docs/design/ships-and-stations.md` ("Kept as saved" under the Blueprint Printer).

## Known issues
- None new.
