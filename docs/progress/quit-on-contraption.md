## 2026-12-24: quitting on a moving contraption or in a minecart aboard (`quit-on-contraption`)
- A player who logged out in a seat that a running bearing or piston carries aboard a ship was saved with the whole contraption, and it left the ship with them. The login then made both again in the ship's plot, millions of blocks out. Now they get off it as they log out: it stays aboard with its blocks, and they come back beside it. The same holds for a minecart standing aboard.
- Closes the known issue `seat-on-contraption-login`. A save made before this is read as before.
- Known issue, narrow: a crash after such a logout and before the ship's next write (up to 30 seconds) can lose what they rode. Vanilla leaves a vehicle with one player out of the chunk's save, and until the ship is written again its last save is that one (`docs/known-issues/quit-on-contraption.md`).
- Tests: `HeldLoginGameTests.aPlayerOnAMovingContraptionLogsOutBesideIt`, `aPlayerInAMinecartAboardLogsOutBesideIt`.
- Not seen in a client: a login puts the player beside the contraption; nothing new is drawn.
