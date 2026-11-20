## `debug ghosts` reads without dropping, with each ghost's verdict (2026-11-19)

The approved idea `n1118a-ghosts-debug-verdicts` (the owner, 2026-11-19, the ideas page). Before, looking at a vessel's ghosts also dropped the ones found gone, which hid why a ghost was dropped.

- `blockwear/Ghosts.of` is now a judge (`judge`) that gives every ghost a verdict:
  - `STANDING`;
  - `FILLED`: its place is filled, so the next look drops it;
  - `CUT_OFF`: it reaches no block of its ship, so the next look drops it;
  - `UNSEEN`: its ship isn't loaded there; kept, not shown;
  - `UNREAD`: its block can't be read; kept as saved, not shown.

  `of` drops the filled and the cut off as before; its result is unchanged. The new `Ghosts.verdicts` returns every ghost with its verdict and drops nothing.
- `debug ghosts` reads the verdicts. Per ship: how many ghosts it keeps and how many of each verdict, then the first six, each with its place, its block when standing, and its verdict (`BlockWearDebug.ghostLines`). `debug ghosts clear` is as before.
- The verdicts are plain strings, not an enum, as a debug readout's words.
- Tests: `BlockWearGameTests.aBlockBrokenAboardAVesselLeavesAGhostUntilFilled` now reads the verdicts before each drop:
  - the filled hull's ghost is said to be filled, and the count line reads "2 standing, 1 filled";
  - the ghost left by hand far off is said to be cut off;
  - both stay kept until `of` looks.

  `ghostsKeepTheNewestAndWhatCantBeJudged` checks that where no vessel is, every ghost is "where the ship isn't loaded".
- Docs: `docs/debug-commands.md` (`debug ghosts`).

Seen to fail (`tools/fault.py`, 4 of 4 caught):
- `verdicts` dropping as `of` does: "reading the verdicts dropped a ghost or didn't say the hull's place is filled";
- every gone ghost called cut off, never filled: the same message;
- a ghost whose ship isn't loaded called unreadable: "where no vessel is, the verdicts are [... its block can't be read ...]";
- `debug ghosts` not counting the verdicts: "debug ghosts counts ... 0 standing, 0 filled, 0 cut off ...".

Not seen in a client: chat lines only, their text checked by the GameTest.
