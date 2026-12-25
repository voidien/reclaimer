## 2026-12-24: a passenger is no longer lifted off the deck as their ship starts (`relief-allows-lag`)
- **A fault read from the tenth two-player run:** a client sees its ship some ticks late and stands on what it sees, so as the ship got going the server had the passenger behind their true place, with their eyes in the wall aft. Relief (`BodyHarm.relieve`, a body stuck in blocks moved out once a second) took them for stuck and lifted them a block. That happened about five times in 12 rounds, and once the ship flew out from under them just before a portal.
- **The fix:** where only a vessel's blocks are in the eyes, and the eyes are clear a few ticks further along that ship's way (`BodyHarm.behind`), relief waits four looks and frees the body on the fifth. A body in the world's blocks, in a ship at rest, or with no ship's frame is freed at once, as before. So is one in the wall ahead of it on a slow ship; on a fast one (over about 5 b/s) six ticks reach past a one-block wall, so it waits its four looks too.
- `debug relief` says when it waits, and how many looks it has waited.
- Test: `BoxedReliefGameTests.aPassengerBehindTheirShipIsNotMoved`, seen to fail with `tools/fault.py`.
- **Decisions pending (for the owner):** the two numbers, 6 ticks of the ship's way and 4 looks (seconds) of waiting, are defaults taken alone.
Client look: PENDING
