## A readout of the flying body's roll in the debug facts (2026-11-23, roll-readout)

**Asked by:** the owner's Build it on the Running page, 2026-11-22, idea `n1120z-roll-readout` (its line leaves `docs/approved-ideas.md` here).

**Built:** the client's debug facts (`/vrphoto debug true`, and the `.txt` beside every `/vrphoto shot`) have one more line: `Client: body roll 22.5 degrees, turning 180.0 a second, fastest 270.0 a second in the last 5 s`, or `Client: body roll: none, thrusters off`. The sums are a pure class, `client/input/RollReadout`, fed the roll once a tick by `ClientFlightRoll`; nothing is saved, sent or changed in flight. To read the roll keys' rate: hold a roll key for a second, take a shot, read "fastest". Listed in `docs/debug-commands.md` under `debug true|false`.

**Defaults taken alone (on the Running page, `n1123b-roll-readout-choices`):**
- The roll read is the view's (the one the roll keys and the mouse turn), not a big body's hull, which follows it at the body's turn rate.
- "Fastest" looks back 5 seconds, so a shot taken a moment after letting the key go still has the rate.
- The line is always there, and says "none, thrusters off" on foot, so a grep for it never comes back empty.

**Tests:** `RollReadoutTest` (9 degrees a tick reads 180 a second; left reads negative; a take-off with a roll on is no turn; 175 to -176 goes the short way; the fastest is kept 99 ticks and gone at 100; off thrusters it is let go; the line's words).

**Known issues:** the Compact Gyro's 270 a second is still unmeasured (`docs/known-issues.md`, "Roll speed; Compact Gyro"); the line is now there to measure it with, in the next client run.

Seen to fail: two faults, two caught (the short way round off: 175 to -176 read as a turn back; the rate left in degrees a tick).
