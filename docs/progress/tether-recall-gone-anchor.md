## Fix: a Tether recall never winches toward an anchor that is gone (2026-11-30)
- **What changed:** a recall hold in the winch's range now looks at the clip's anchor before the winch starts, as the far recall's teleport already did (`Tether.lostAnchor`, shared by both; it loads the anchor's chunk once to look). An anchor broken while nobody was near, or a clip woken back from a saved copy (a body's tag or an outbox kept while its player was offline, or a shell in a chunk not loaded), used to start the winch toward empty space, spending energy, since `Tether.validate` skips unloaded chunks; now the clip is dropped and the player told it is lost, as a teleport toward it did. The known issue `anchor-removed-saved-copies` keeps only what remains: such a copy still shows its clip until validate or a recall drops it.
- **Tests:** `TetherGameTests.aRecallHoldTowardAGoneAnchorInAnUnloadedChunkDropsTheClipAndNeverWinches` (a clip to a place 250 blocks off, its chunk not loaded and no anchor there: through the hold the winch never starts, and the clip is dropped, its teleport cooldown kept).
- **Fault checks (`tools/fault.py`):** 2 of 2 caught. Dropping the `!lostAnchor` look from the winch's start, and making `lostAnchor` count any loaded level as a standing anchor, each fail the new test with "the winch started toward an anchor that is gone, at hold tick 20".
- Not seen in a client: no new text (the "tether lost" line is the one a teleport already said).

## Ideas for the owner
- (n1130a-debug-tether) **A read-only `debug tether [player]`**: the clip's place, whether its chunk is loaded, whether an anchor stands there, and the recall state (holding, ticks held, winching). Why: `tether who <pos>` asks from the anchor's side only; a stale clip like this one is read from the player's side in one command. (From the known-issues triage.)

## Decisions pending (for the owner)
- None.
