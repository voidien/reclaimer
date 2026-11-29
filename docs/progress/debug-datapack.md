## debug datapack says the ids in the loaded data that name nothing, from the chat (a debug aid, decided alone, 2026-11-29)
- **What changed:** the ids in the loaded data that name nothing (`registry/DatapackChecks`) were said only in the log as a server started, so a datapack maker had to restart to see them again. `/void_reclaimer debug datapack` runs the same check now and says it in chat (`debug/DatapackReadout`): "2 ids in the loaded data name nothing (the recipes and loot tables as of the last /reload, the other data as the world loaded):" and then each line as the log words it, or "Every id the loaded data names exists (...)". It returns the count. Built from the idea "A command for the same list" in "Ideas for the owner" (the start-up check's own PR; it carries no id, so no Closes line: it can leave the list by hand at the next prune).
- **Left:** a `/reload` reloads the recipes and loot tables only, so a fix to a milestone, chassis, hint, Codex entry, relic or space weather still needs the world loaded again; the first line says so.
- **Saved data:** none; read only.
- **Where:** `debug/DatapackReadout`, `command/ModCommands` (`datapack`); listed in `docs/debug-commands.md`; one sentence in `docs/design/extension-points.md` ("Ids that name nothing").
- **Tests:** `DatapackReadoutTest` (none, one in the singular, several in their order); GameTest `ExtensionGameTests.debugDatapackSaysTheIdsTheStartUpCheckFinds` runs the real command and reads what it says against the test pack's two dangling ids, and its return.
- **Decided alone:** row `n1129c-da-debug-datapack` (a debug aid, the standing yes for read-only debug commands and the decide-and-log trial).
- Not seen in a client: a debug command's chat lines, read in the GameTest.

## Ideas for the owner
- None new.

## Decisions pending (for the owner)
- None.
