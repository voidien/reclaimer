## debug unreadable: what a block keeps as saved, and what its item carries (L134 follow-up, the owner's answer n1128q-debug-unreadable-block, 2026-11-29)
- **What changed:** a read-only `/void_reclaimer debug unreadable <pos>` lists what the block there keeps as saved because a stack could not go back in a slot, list by list, one line a stack with its id, count, slot and why it can't be read now ("item unknown", "components gone_mod:affix", or "reads now (it waits for room)"); `debug unreadable hand` lists what the held item carries of what its block could not read. It reads the lists each such block names (`registry/KeepsUnread`, the helper of `kept-unread-helper`), so a new block that keeps them is covered by itself; any other block is refused.
- **What a block left untaken (the kept-unread-helper review's idea):** for a block set down from an item it could not take all of (a Blueprint Printer holding or keeping a schematic), the read-out adds what waits among the block's components, to be carried on when it breaks: no goggle line, peripheral or saved field shows it (`DebugUnreadable.untaken`).
- **Why:** what a block kept could be seen only in its saved data, so a client look at the kept-item tooltip, or a check of a later part of L134, needed a hand-made save read with an NBT tool.
- **Where:** `debug/DebugUnreadable` (new), `command/ModCommands` (the `unreadable` branch of `debug`), `docs/debug-commands.md`.
- **Tests:** `DebugUnreadableTest` (unit: the reason for each stack, the lines, the one line for nothing) and `KeptItemsGameTests.debugUnreadableListsWhatABlockKeepsAndWhatItsItemCarries` (a Station Core keeping a gone item, a gone component and a far slot's gone item lists each with its reason and slot, its item carries the same, and a stone is refused) and `aPrinterKeepingASchematicCarriesItsItemsOneOnToo` (now also reads the printer's untaken lists through `untaken`).
- The form (one line a stack, a `hand` word for the held item) is mine: row `n1129a-da-debug-unreadable-form` on the Running page.
- Not seen in a client: a debug command's chat lines; the unit test holds their words.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.
