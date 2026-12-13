## Multiplayer: another player's body is drawn rolled (2026-12-13, remote-small-roll)
A gap from the play-test checklist (`docs/PLAYTEST.md` §9d, "a small body of another player never banks as it turns"), fixed as a bug: a body's roll reached the others' screens only while a big body lagged its view.
- `ClientFlightController.reportHeading`: the flying client says its view's roll in flight or adrift (`ThrusterFlight.keepsAttitude`), a small body's too; it said it only while a big body turned. Same payload (`BodyHeadingPayload`), once a change and once a second while rolled, and a last word of no roll.
- `BodyTurning.heard`: a small body's word is kept as its view's roll (it was dropped as `Heard.NONE`); it still has no heading of its own. `BodyTurning.heardRoll` reads the roll heard for a caught-up view.
- `BodyRenderer`: another player's body with no lagging heading rolls by `heardRoll` (it was drawn unrolled). An upright body (the Mech) still never rolls.
- Server effects: none for play. `ThrusterFlight.attitude` reads a small body's `FLIGHT_ROLL` on the server as before; docks and links read yaw and pitch only.
- Tests: `TestScenesGameTests.theServerHoldsAHeardHeadingToTheBodysRate` (a Drone's roll heard, kept, and cleared, with no heading of its own).
- Seen to fail: `tools/fault.py` with `~/Projects/reclaimer-audit/solo-1213a/remote-small-roll/faults.txt` (a small body's word dropped again).
- Not seen in a client: it needs two players (`tools/client-test/mp.sh`); the play test shows it. §9d no longer lists it as known.
- Docs: `docs/design/body.md`, the roll paragraph.
- Ref: `remote-small-roll`.

## Decisions pending (for the owner)
- None.
