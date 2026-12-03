## UI redo: kit 3's item slots, a dark rimless well (2026-12-03, kit3-slots)
- From: the owner in chat, 2026-12-03 ("the borders around the slots in the inventory ... don't look good"); of three mock-ups (a dim 1 px rim, no rim, corner ticks) the owner picked **B, no rim**.
- **What changed:**
  - `kit/slot.png`: kit 2's glowing cyan rounded border on a brown well gave way to a dark well, the slot's middle 16 px, with a 1 px clear margin all round, so slots packed 18 px apart show a 2 px gap of panel. `kit/slot_lit.png` (a chosen slot): a teal well with the kit's cyan (`Kit.CYAN`) 1 px rim. Every screen draws its slots through `Kit.slot`, so all of them changed at once. Placeholders until the owner's art at the same size (`docs/art/assets.csv`, `ASSETS.md`).
  - `BodyInventoryScreen`: an empty locked slot draws no well at all, only the bare panel (`wellShown`), since the dark well looked the same under the old dark veil; a give-only slot keeps its well under a light veil and a dim frame, now kept to the well's 16 px instead of the whole 18.
  - `docs/design/ui.md`: the frame art bullet records the slot pick; the give-only line says how locked slots look now.
- **Tests:** `BodyInventoryLayoutTest.anEmptyLockedSlotHasNoWellAndAGiveOnlyOneKeepsIt`. **Seen to fail:** 2 of 2 faults caught (every slot given a well; a give-only slot left without one).
- Client look: a survival Drone (27 slots) with items left in two now-locked slots, GUI scale 3: open slots read as dark wells with 2 px gaps, the empty locked row as bare panel, the give-only redstone and diamond in their wells with the dim frame, PACK 5/27; the Fabricator's queue shows the lit slot (cyan rim, teal well, the job's bar under it); the Probe Launcher's slots and ghosts read on the new wells.

## Decisions pending (for the owner)
- (n1203h-da-locked-slot-bare) Decided alone (screen layout): with kit 3's rimless well, an empty locked slot in the body inventory shows no well, only the panel; a give-only slot keeps its well with a light veil and a dim frame. Why: the old dark veil over a dark well looked like an open slot.
