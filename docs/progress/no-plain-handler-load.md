## Tests: no block loads its items the plain way (no-plain-handler-load)

2026-12-10, a test under the owner's standing yes (idea answered "Later" on the Running page; in `docs/debug-tools-backlog.md`, "The rest").

- Closes: n1201d-no-plain-handler-load

## What was built
- `registry/PlainHandlerLoadTest` (fastTest): a source scan of `src/main/java` that fails on any `.deserializeNBT(` or `ContainerHelper.loadAllItems(` line outside `SavedStacks`, since both skip a stack they can't read and a gone mod's items vanish at the next save. The one allowed line is the Fabricator's output load, whose unreadable stacks are read from the same tag right after (`unreadableInOutput`); the test also fails if that line is no longer found once, so a rewrite of it is looked at again.
- The backlog line is gone.

## Tests
- Faults (`tools/ship.sh --faults`): a plain `inventory.deserializeNBT` added to the Cloud Siphon's load, and the Fabricator's allowed line changed; both caught.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): the scan matches lines, not parsed code, as `KeepsUnreadTest` does; a comment naming `.deserializeNBT(` would also fail it, which is fine for a rule this narrow.

Not seen in a client: a unit test only.
