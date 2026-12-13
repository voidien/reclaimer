## Camera: a loop over the top is the same view (2026-12-13, camera-loop-flip)
- Looping over the top with the free flight turn no longer flips the drawn view upside down and rolls it back over about 0.9 s. `RollSettle.jumped(yaw, pitch, roll, …)` counts a roll jump only when the whole drawn view turned more than `LARGEST_STEP` (45°) in the frame (vanilla's camera turn, `rotationYXZ(pi - yaw, -pitch, -roll)`); looking straight up, a half-turn of both the yaw and the roll is the same view, so `client/camera/CameraSettle` draws it as it is. A hold onto another face and a take-off's roll still ease. Tests: `RollSettleTest.aLoopOverTheTopIsTheSameViewAndNotAJump` (the camcheck CSV's frames 417 and 418) and `aWholeViewJumpStillCounts`; 2 of 2 faults caught. Deletes the known issue `camcheck-core`.
- Client look: `tools/client-test/camcheck.sh` in the test client, 5 PASS of 5 (turn: 715 frames, drawn angle max 0.005° from the game's; it was the WARN at the loop before).
- Known issues: none.

## Decisions pending (for the owner)
- None.
