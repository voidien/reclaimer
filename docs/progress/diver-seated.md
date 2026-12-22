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
