## A Station Anchor puts a hit station back where it holds it (2026-11-29, `anchor-put-back`)
The owner's answer of 2026-11-29, `n1128o-anchor-put-back`: "Put it back gently, paid like a stop." Known issue L94: a held station is stopped after the physics step that moved it, so each hit shifted it a step and nothing put it back (`AnchorHold.hold` only took speed away).
- **Fix:** `AnchorHold` keeps each held station's place: a copy of its pose (`Loaded.places`) from the first step an Anchor held it. Its centre of mass is sent to where that pose puts it now, so a block built on the station or a ship docked to it moves nothing. The place is kept while the level is loaded and never saved, so a station loaded again is held where it loaded. It is forgotten once no Anchor aboard holds it, the last Anchor goes or the config is 0.
  - **The way back:** each step, once the stop is paid in full, `wayBack` sends the station a share of the way left: a fifth of it a step for `station.anchorPutBackSeconds` (new config, 1; 0 puts nothing back). It is never slower than 0.25 blocks or radians a second (the speed keeper's slowest, below which the physics lets a body sleep short of its place), never faster than 2 blocks or 0.5 radians a second, and never more than the way left in a step. The next step's stop pays for that motion, like any other. A station is at its place within 0.005 blocks (`AT_PLACE`), or within a step of the float grid Sable keeps a ship's place on where that is coarser (`ShipKinematics.roundingStep`: 0.0625 a step 620,000 blocks out, where a finer tolerance chased a block-built station's grid offset for ever, paying a stop each step). A station whose centre of mass Sable has not worked out yet is stopped as before and only not put back.
  - **A deliberate move:** further than 8 blocks or 30° from its place (a jump, a teleport), it was moved on purpose and is held where it is now.
  - **Ending a hold:** the way back sent last step (`Loaded.sentBack`) is taken off again whenever no stop pays for it: let go, the switch thrown, the last Anchor gone, or a stop paid in part; and forgotten when the station is found at rest, so a later let-go does not take off a speed it no longer has. A reserve that cannot pay a stop in full puts nothing back.
  - **The speed keeper** is told the station was stopped on purpose while it is sent back, or it would give the station its old drift back on top.
- **Tests (`AnchorHoldGameTests`), near the origin so Sable's float grid is fine (half a thousandth a step):**
  - `aHitStationIsPutBackWhereItIsHeld` (6_100): a station hit at 4 blocks a second with a spin of 0.5 is put back within 0.006 and turned back within half a degree 40 ticks on, still, having spent more than the hit's stop.
  - `aStationMovedOnPurposeIsHeldWhereItIsNow` (6_300): teleported 30 blocks, it is 0.00000 from where it landed 40 ticks on, and still.
  - `aStationLetGoMidPutBackIsLeftStill` (6_500): hit, then switched to drift 3 ticks in, it drifts 0.00000 in the next 20 ticks and is still.
  - `aBlockBuiltOnAHeldStationDoesNotSlideIt` (6_700): four blocks built on a corner (mass 101 to 117) leave it 0.00007 off and still (620,000 blocks out it read 0.0235: the grid, not the place).
  - The class's other twelve tests still pass (16 of 16), `aChargedAnchorHoldsItsStationStill` among them.
- **Faults (`tools/fault.py`, the whole class, on a green baseline):**
  - Putting back switched off (main's behaviour): caught. The first version's run read "0.12500 from its place, turned 0.7169° off".
  - The deliberate-move reset taken out: caught, "2.35000 from where it landed".
  - The way back left on at a let-go: caught.
  - 3 of 3.
- **Reviewer (Opus, high, on 8ddd97e95, the first version):** it blocked. This version answers each finding:
  - (1) A jumped station was dragged back toward where it jumped from, then flung past it: now the deliberate-move reset, and the way back is capped.
  - (2) The place was the old centre of mass in the world, so a docked ship or a block built slid the station: now the place is a pose.
  - (3) The way back was left on the station when the hold ended between two steps: now `sentBack` is taken off.
  - (4) A broken Anchor's place was never forgotten: forgotten with the last Anchor now.
  - (5) The payment check could not fail: it now asks for more than the hit's stop.
  - (6) A null centre of mass is guarded.
  - Its ideas are under "Ideas for the owner".
- **Second reviewer read (on fde5e2495):** it confirmed (1) to (6) fixed, and found the 0.03 tolerance hid Sable's float grid at the test spots, not a fault of the place: acted on, with the grid-scaled tolerance and the tests near the origin. Also acted on: a way back left in `sentBack` when the station came to rest (a later let-go would have flung it), the slowest speeds raised to the keeper's, and a missing centre of mass now keeps the stop. Left as they are, and known: a way back a contact already ate (pressed against the ship that hit it) is still taken off at a let-go, up to 2 blocks a second; a hit faster than about 160 blocks a second at one physics step a tick moves a station past `PLACE_LOST` in one step, and it is then held where the hit left it (main's behaviour); the partial-payment, broken-Anchor and listener paths have no test of their own.
- `docs/known-issues/L94.md` is deleted and the list rebuilt (`tools/known_issues.py`). `docs/design/ships-and-stations.md` says so under the Anchor's hold.
- Not seen in a client.

## Decisions pending (for the owner)
- (n1128t-anchor-put-back-time) **How long a hit station takes to be put back: 1 second.** It is `station.anchorPutBackSeconds`, a default taken alone (a number, so a question). It is long enough to read as gentle and short enough that a docking ship's bump is undone before the next. Options: 1 second (recommended) / Half a second / 3 seconds / Other (say in the note).

## Ideas for the owner
- (n1128t-anchor-moved-hook) **One "moved on purpose" call** (say `AnchorHold.moved(ship)`), made by the Jump Drive, `debug ship jump`, the Docking Clamp and anything else that teleports or re-masses a station. Every system that keeps a pose (the Anchor's place, `ShipPrecision`) would then reset at once, instead of guessing from the distance. Later recommended.
- (n1128t-debug-anchor-place) **`debug anchor` prints the kept place:** the offset and angle from it, and the way back sent last step. Later recommended.
- (n1128t-anchor-pay-the-push) **Pay for the push back too, not only the stop.** It roughly doubles the cost, but an Anchor could then refuse a put-back it cannot finish. A balance question. Later recommended.
