## 2026-12-23: turning a ship no longer pushes it ahead (`turn-no-shove`)
- At the Helm a full pitch opened the main engines about a sixth, so the ship crept ahead while its nose came up and the dampener fought it. They stay shut now, and the jets give the turn.
- The cause: a pair of engines side by side has a long lever, but nearly all of it is for a yaw. The allocator counted the whole lever, and gave a thruster with a short one a share in proportion. It now counts the lever about the axis asked for, and under half the best one the share falls by the square (`ThrustAllocator.leverCount`).
- What changed in numbers: a thruster with half the lever that counts in full takes a quarter of a turn, not half; one with a sixth takes none, not a sixth. At half the best lever or more nothing changed for a thruster that turns the ship about that axis alone.
- A ship that turns only by its engines still does. A ship with weak jets and engines set wide turns a little slower where the engines helped from a short lever.
- Closes the first half of known issue L86; the rest is `engines-only-pitch`.
- Decided alone, on the owner's word to tune flight numbers freely this stretch: row `n1223e-da-turn-no-shove`.
- Tests: `ThrustAllocatorTest.aFullPitchLeavesMainEnginesNearTheMiddleShut`, and `aThrusterWithHalfTheBestLeverCountsInFull` with the new share. Seen to fail: 2 of 2 faults.
