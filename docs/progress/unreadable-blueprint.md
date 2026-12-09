## Tooling: debug unreadable hand lists a held Body Blueprint's gone parts (2026-12-09, unreadable-blueprint)

Built under the owner's standing yes for read-only debug commands (2026-11-16), from the debug-tools backlog, when the stretch's approved work was used up.
- `debug/DebugUnreadable`: `debug unreadable hand` on a held Body Blueprint now also lists each part no loaded mod registers (its mod has gone), one line each, by socket for a section and by kind, index and socket for a module, in the design's order: "  Its Body Blueprint keeps 2 part(s) no loaded mod registers; building passes over them:", then "    socket left_arm: gone_mod:claw_arm: item unknown" and "    sensor 1 on torso: gone_mod:lidar: item unknown". A Blueprint whose parts all read adds no line. Before, gone parts showed only in a core's tooltip, as a count by id. Read-only: it reads the `void_reclaimer:blueprint` component and the item registry.
- `docs/debug-commands.md`: the row of `debug unreadable` says so.
- Closes: n1201c-unreadable-blueprint
- Tests: `DebugUnreadableTest.aBlueprintNamesEachGonePartBySocketOrMountAndNothingWhenAllRead` (unit). Seen to fail: `tools/fault.py` dropped the line a gone section adds: the test failed, 1 of 1 caught.
- Not seen in a client: a debug command's chat lines, which no player reads in play; the unit test checks them word for word.
- Known issues: none.
