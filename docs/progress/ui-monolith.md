## UI redo, step 4 goes on: the Data Monolith on the machine standard (2026-12-03)

- **What changed:** the Data Monolith's screen on the machine standard (row n1202k-ui-machine-standard), after the Probe's (stacked on `ui-probe` for `SlotGhost` and the strip's narrow fit).
  - `MonolithScreen`: Kit 3's thin panel (was the thick frame), 216 tall. The status strip under the title: ✓ "Online" while lit, ■ "Dark: no power", with its power bar; the "Power: N%" line went into it (its lang line is gone). A middle pane with trust, houses, the archive line beside the shard slot, and the Raise the Shield row. OUTPUT round the nine tributes under a TRIBUTES header that counts the filled slots (`PaneHeader.draw`, as the Matter Extractor's OUTPUT). An empty shard slot shows a veiled ghost of what it takes (`SlotGhost` on the `archive_items` tag). Locked body slots keep their veil.
  - `MonolithMenu`: a `LIT` data slot (1 while the block is lit), so a far screen with no copy of the block knows too; the slots moved under the strip (`ARCHIVE_Y` 52, `SHIELD_ROW_Y` 72, `TRIBUTES_Y` 111, the inventory at 136) in the same order, so a shift-click goes where it did. `MonolithBlockEntity` fills `LIT` from `isLit()`.
  - `DebugScreens`: the made-up Monolith is lit; its dark look is unlit with no power, so `/vrphoto screen monolith dark` shows the ■ strip.
  - Lang (runData): `screen.void_reclaimer.monolith.lit` "Online", `.dark` "Dark: no power"; `.power` removed.
- **Tests:** `MonolithLayoutTest` (new): every part in its pane, the Shield's row clear of the archive line and slot, the tributes under their header, the panel no taller than 236. `DebugScreensTest` (+1, one widened): the dark look is unlit with no power, the others lit; the picture fills the new slot. `MonolithGameTests.theScreenTakesTributesAndShowsTrust`: the menu's `LIT` reads the block's lit state, dark and then lit.
- **Faults: 4 of 4 caught** (`tools/fault.py`, each failure read): on the light lane, the tributes back at their old row, under the header; the Shield's row back at 65, on the archive's slot; the dark look lit; in GameTests, the `LIT` slot always 0 ("a lit Monolith's screen reads dark").
- **Client look:** seen in the test client (GUI 2): `/vrphoto screen monolith` shows ✓ "Online" with the bar at 100%, trust, houses and the archive line in the middle pane with the shard slot beside the archive line, Raise the Shield in its row, and TRIBUTES 5/9 over its row with its bar; `monolith dark` shows ■ "Dark: no power" in red, 0% and an empty bar, "Archive: needs power". The longest houses line ("Houses: 12 of 16, 24 villagers") ends inside the pane. Not seen: the shard slot's ghost, as every look holds a Data Core there (the ghost is the Probe's, seen there).
- **Placeholder art:** none.

## Ideas for the owner
- None.

## Decisions pending (for the owner)
- (n1203c-da-monolith-standard-layout) **The Monolith's screen on the standard: strip on top (Online / Dark: no power, its power bar), trust, houses, the archive and its shard slot and the Shield's row in one middle pane, the tributes as OUTPUT under a counting header.** I decided this alone (screen layout and wording). Why: the standard's strip says whether it runs; the tributes are what it gives, so they are its output.
