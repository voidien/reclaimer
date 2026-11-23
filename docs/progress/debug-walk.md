## A debug walk line for a body's step and pace (2026-11-23, debug-walk)

**Asked by:** the owner's Build it on the Running page, 2026-11-22, idea `n1120z-debug-walk` (its line leaves `docs/approved-ideas.md` here).

**Built:** `/void_reclaimer debug walk [player]` prints one line from the server: `Walk: void_reclaimer:colossus, step 1.25 blocks (0.60 without its size class), pace x1.50, walking speed 0.1500 (0.1000 without the pace)`. The client's half is a line in the photo debug facts (`/vrphoto debug true`, and every shot's `.txt`): `Client: view width x1.000 (x1.250 before the pace x1.50 came off; FOV Effects 100%)`, or `Client: view width: no pace to take off`. `debug/WalkReadout` holds both lines' words; `client/camera/PaceFov` keeps what its last look found. Reads only: nothing saved, sent or changed. Listed in `docs/debug-commands.md`.

**Defaults taken alone (on the Running page, `n1123b-debug-walk-choices`):**
- The server's half is a command and the client's half a line in the photo debug facts, where the other "Client:" lines are; there is no client command of its own.
- The view line gives what our own listener saw (it runs first), so a later mod's change to the view width is not in it.

**Tests:** `WalkReadoutTest` (the words of both lines), and `BodyPresetGameTests.aColossusStepsUpABlockAndWalksHalfAgainAsFast` now also reads the line off a Colossus and off a Mech.

**Not seen in a client:** the "Client: view width" line; it is debug text, to be read in the next client run with a Colossus walking.

Seen to fail: two faults, two caught (the speed without the pace left as the speed with it; the pace read as none, so the Colossus line said x1.00).
