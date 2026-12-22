## 2026-12-22: The Diver sits (body overhaul: `diver-seated`)
- In a Helm's chair, on Create's seat, and as the main body left in an Uplink Seat, the Diver sits now, in both looks: on the cushion, a little forward and leaning a little, mitts in its lap, boots over the edge. It breathes, looks about and swings a boot. Before, it stood through the chair. The move is `seated` in `tools/art/models/specs/entity/_diver_moves.js`, the pose key the Mech has since `knight-swap`.
- A body in an Uplink Seat is drawn as high as a Helm's chair holds a rider of its size (`BodyLook.seatDrop` takes the body's scale), so one pose fits both seats. At scale 1, the Mech's, nothing changes; the Diver would have been 0.19 of a block too low.
- It sits forward so that a pack has room behind it. How deep each pack goes into the seat, in blocks, over 16 moments of the move, the worse of the two looks (before: 0.13 to 0.19 for every pack, in both seats):
  - Runner and Crew: clear of both seats.
  - Waker: 0.05 into the Helm's backrest; 0.06 into the halo of the Uplink Seat and a hair into its back cushion.
  - Lifter: 0.06 into the Helm's headrest; its raised arms 0.12 into the halo.
  - The body itself: its upper arms 0.07 into the tips of the Helm's armrests, its air line (shown with no pack) 0.03 into the backrest, 0.03 into either cushion.
- Sitting further forward would clear the Waker's last 0.05 but take the hips off the cushion's edge; the Lifter's arms are taller than the headrest and the halo wherever it sits.
- `frames.js` takes `--size` and a block's own model for `--by`, so the kit's sheets show a small body in either seat as the game does.
- Tests: `DiverRigTest.aSeatedDiverSitsOnTheCushionWithItsPackClearOfTheBack` (both looks in both seats, at the height the game draws them: hips on the cushion, boots over its edge, the Runner and Crew Pack in no part of the seat; the rig names the pose the Helm and the Uplink Seat play), `BodyLookTest.onlyABodyThatCanSitIsDrawnDownInAnUplinkSeat` with the Diver's size. `fastTest` and the art kit's model tests pass. No GameTest: nothing here runs on the server.
- Seen to fail: 6 of 6 unit faults (the pose gone from either rig file, sat too far back, sat too low, the drop not by size, the drop for a body that can't sit).
- Not seen in a client: the look is written and waits for its turn; both looks in both seats, with and without a Runner Pack, were seen in the art kit's pictures only.
- Known issues: none new.
- Left: the look in the game.

## Decisions pending (for the owner)
- (n1222z-da-diver-seated) **The Diver sits on the front of the seat, leaning a little, mitts in its lap.** Before: it stood through the chair. Taken so because a pack needs the room behind it; with no pack there is a gap before the backrest. Yours to undo.
