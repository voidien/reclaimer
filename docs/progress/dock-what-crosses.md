## 2026-12-25: what crosses to a docked vessel today (`dock-what-crosses`)
The first step of filling a docked vessel through its clamp (`n1226b-core-more`): tests, and one fix they led to.
- A docked vessel is blocks of the station's plot (`station/DockedShip`), so what touches works as in one build. `DockCrossingGameTests` (Aeronautics suite) states it:
  - With a plain block between, a running pump and a charged Wired Plate of the station bring nothing to the vessel's tank and Hull Battery.
  - Where the pipe ends at the vessel's Strapped Fuel Tank and the plate touches its Hull Battery, water and power cross. Power goes either way, towards the emptier battery. The totals stay the same, and the vessel leaves with what crossed.
  - Strapped Fuel Tanks end to end across the seam are one tank while docked. Each piece keeps its own share until something fills or drains the tank; then all of it is shared out evenly over the pieces of both, and the vessel leaves with that.
- **Fixed: the tank of a vessel that left stayed open at the end where the station's had been.** Sable sets a vessel's blocks without `onPlace`, where a tank looked at its ends. It looks soon after it is set or loaded now (`StrappedTankBlockEntity.onLoad`). What the tanks held was right all along.
- For the clamp's cable side (the third step): a vessel's battery that touches a station's plate already drains into a station with less, so a clamp that fills must not send that power round again.
- Tests: the four of `DockCrossingGameTests` pass, and `EnginePiecesGameTests` (6) still does. The whole suites were not run.
- Seen to fail: 5 of 5 faults caught (`tools/fault.py`): a plate that reaches a block too far, power made as two blocks even out, a tank that shares out less than it holds, a tank that does not look at its ends as it is loaded, and a lifted tank that hands on what was copied.
- Left: only a Docking Clamp is tested. A Docking Collar and a Hangar Cradle dock through the same `DockedShip`. Chemical Thruster, Bio Engine and Dust Tanks were not tried.
- Known issues: a docked vessel's strapped tank shares its fuel with a station's it stands end to end with (`docs/known-issues/dock-what-crosses.md`).
- Not seen in a client: the closed end is read from the block's state; the models for it are the ones a broken tank already shows.

## Decisions pending (for the owner)
- (n1226d-da-dock-tanks-join) **Strapped Fuel Tanks of a station and a docked vessel that stand end to end:** default taken: left as they are, one tank while docked, shared out evenly once anything fills or drains it, so the vessel can leave with less than it came with. The other way: a docked vessel's tank stays its own.
