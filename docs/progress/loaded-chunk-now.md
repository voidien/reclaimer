## Control: one helper for reading a place only if its chunk is loaded now (2026-12-10, `loaded-chunk-now`)
- `control/LoadedNow` (the owner's "Build it" on `n1209n-idea-loaded-chunk-now`): `chunk`, `loaded` and `blockEntity` (made by no read, `CHECK`) for a place, through `getChunkNow` only, which never loads a chunk or waits for one; null or false outside the build height. `isLoaded` and `hasChunkAt` also count a chunk still loading, and a GameTest with an unticketed chunk cannot tell them apart.
- Moved onto it with no change in what they do: `link/FarScreenPlaces.loadedNow`, `control/BlockReadouts.reader`, `control/BlockFinder.loadedAt` and `network/AskBlockNamePayload.read`.
- `LoadedNowLintTest` reads `control/` and `network/` and refuses `.isLoaded(`, `.hasChunkAt(` and `.hasChunksAt(` there (none are left); its first test pins the pattern. `control/CLAUDE.md` names the helper and the lint.
- Left as they are: `link/FarMenus` (four `isLoaded` reads on a far open), `link/Relays.canCheck`, `link/UplinkSeatBlockEntity` and `link/BodyUplink` (`hasChunkAt`). Moving them would change what they do for a chunk still loading; that is its own bug-fix PR, with a test, not this refactor.
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: no text or look changes.

## Decisions pending (for the owner)
- (Decided alone: implementation detail.) The helper lives in `control/`, beside the rule it serves, and the lint covers `control/` and `network/`, not `link/` yet (see above).
