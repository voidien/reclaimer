## Saves: a Body Blueprint keeps a part from a gone mod instead of losing the whole design (2026-12-01)
- Answers n1201a-x-blueprint-ids (audit finding 80, extensibility rule 9).
- **The bug:** `body/Blueprint` read its part items with the strict `BuiltInRegistries.ITEM.byNameCodec()`, so one part from a removed addon failed the whole `void_reclaimer:blueprint` component, and in a player inventory or a vanilla chest the Body Blueprint stack went with it.
- **The fix:** the design keeps its parts as ids (`ModCodecs.ID`, so a bare id reads as ours) and looks them up when it is used (`Blueprint.item`, `core()`, `sectionItems()`, `moduleItems()`). A part no mod registers now is passed over by building, the missing list, queueing and the assembly view's markers, and is written back as saved, so it comes back with its mod. The saved text is what the strict codec wrote before (old blueprints load unchanged). The network codec sends ids, not registry numbers, so a client gets the gone ids whole too. The tooltip names a gone core by its id.
- The record's maps now keep their order (they were `Map.copyOf`), so a design is written back in the order it was read.
- `docs/design/body.md`'s Body Blueprint line says so.
- **Tests:** `BlueprintKeptIdsTest` (unit: an old blueprint reads the same and is written back unchanged; a gone part is kept on reading, writing and sending; a bare id is ours). GameTest `SectionCareGameTests.aBlueprintKeepsAPartFromAGoneMod`: a saved Body Blueprint stack with a gone section and a gone module goes through the real `ItemStack.CODEC` and back unchanged, and the markers, the missing list and building pass over the gone parts. The three GameTests that build a design by hand now give it ids.
- **Seen to fail** (`tools/fault.py`, 4 of 4 caught): the sections read with the plain `ResourceLocation.CODEC` (`aBareIdIsOursAndIsWrittenInFull`: "expected void_reclaimer:rotor_arm but was minecraft:rotor_arm"); the sections made strict again, an unknown item an error (`aBlueprintKeepsAPartFromAGoneMod`: "gone gone_mod:hull"); a gone section and a gone module looked up as air instead of passed over ("a gone part marked: [gone_socket]", "a gone part marked: [rotor_front_left]").
- Not seen in a client: the only player text changed is the tooltip naming a gone core by its id, which needs a removed addon to show.

## Decisions pending (for the owner)
- None.
