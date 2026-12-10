# The Control Panel (`control`)

Read `docs/design/ui.md` (the Control Panel bullets: the owner's answers `n1203d-cp-*` and `n1203g-cp2-*`) and `docs/design/plans.md` ("Far machine screens") first. The rules reviews and the plan set here:

- **Every write from afar goes through `ControlReach.check`** (a rename, a setting, a pin, anything a row of the Control tab changes): one gate list, in one order, named in `ControlReach.GATES`. A new write never asks the gates on its own, and a new gate goes into that list, its refusal key into `KEYS` and its words into the lang provider, with a GameTest that stops at it (`ControlReachGameTests`).
- **A write never loads a chunk.** A client can send one again and again. The chunk gate takes the chunk with `getChunkNow` only, as `LoadedNow` does (never `isLoaded`, which counts a chunk still loading; `LoadedNowLintTest` refuses it here and in `network/`), and the block gate reads the block and its block entity from that chunk; the test checks `hasChunk` before and after.
- **The network is read once a write, last** (`FarMenus.reaches`, the far list's own reach), after every cheaper gate: `ControlReachTest` holds the order.
- **The block must still be the one the row named** (its block id, with a block entity): a row is up to a census old (`GridCensus.MAX_AGE`), and a block swapped since is "gone", never written to.
- **A lingering plot is refused** (`Ships.lingering`): a removed ship's plot keeps its block entities a while, but its blocks are nowhere and Sable refuses a change there.
- **No owner check** (the owner's answer `cp-who-writes`; a Backup Core's rename alone wants its owner, `RenameBlockPayload`, owner 12-06): anyone the block is listed for, on their grid or far screens list, and in reach, may write, a LAN guest included. A grid's rows are the player's own gather (`GridCensus.gather`, after `GridGatherEvent`'s listeners and the 256 cap), so a block the tab does not show is not written to.
- **Census and reach read loaded chunks only** (`Ships.entitiesOf`): a grid lists nothing it would have to load.
