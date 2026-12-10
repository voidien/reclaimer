## Debug: debug blockid shows a block's id and what the finder returns (2026-12-10, `debug-blockid`)
- `/void_reclaimer debug blockid [pos]` (`debug/BlockIdReadout`, the owner's "Build it" on `n1209n-idea-debug-blockid`): the block looked at, or at `pos`: its block entity's stable id (`control/BlockIdentity`), never giving one, or why it has none (no block entity; none yet; its class saves no attachments, the new read-only `BlockIdentity.refused`), whether it is in a ship's plot or a removed ship's lingering plot, and what `control/BlockFinder.find` returns for that id from that place. Read-only: a block that holds its id is found at its own place, so the finder neither searches nor renews a copy's id. Listed in `docs/debug-commands.md`.
- Tests: `BlockIdReadoutTest` (an id'd block found here with its world point, a lingering one the finder cannot find, the three reasons for no id).
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: chat lines from a debug command.

## Decisions pending (for the owner)
- None.
