## Debug: `fabricator unreadable <pos> [id|component]` (i192, the command)

- **The command** (`/void_reclaimer fabricator unreadable <pos> [id|component]`, beside `replicator unreadable`) gives the
  Fabricator at `pos` an item it can't read, kept with its output as a gone mod's would be: `id` (the default) is an item
  whose id names nothing, `component` a stick with a component that names nothing. It returns what the Fabricator now holds
  unread, and fails with "No Fabricator at ..." anywhere else. It is for looking at the unread count, the break warning and
  the save without removing a mod.
- `FabricatorBlockEntity.keepUnread` is public for it; `UnreadReadout.unreadableItem` makes the two saved items.
- **Test:** `FabricatorGameTests.theDebugCommandPlantsUnreadableItems` runs the command three ways (both kinds, and at a spot
  with no Fabricator), then makes the Fabricator read its unread list again: a saved apple planted beside them goes back to
  the output, the two planted items stay, counted and saved as planted. Seen to fail with the `id` item made readable.
- `docs/debug-commands.md` lists it.
- **Not seen in the game:** the command typed by hand, and the Fabricator's screen with a planted item.
- **Left of i192:** `link census` counting Fabricators' unread entries (`ItemCensus` is compared for equality in many link
  tests, so it wants a careful pass), and the strict "can't be read" rule written beside extensibility rule 9.
