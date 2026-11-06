## Fix: a held body faces where its player looks, and previews stay posed
- The client check of `held-body-drawn` (landed earlier on 2026-11-06 without one), on the `scene ship` ship turned to heading 051 with `debug holdbodies on` and `debug hold @s`:
  - **Third person:** the held body was drawn turned by the ship's yaw. `Holds.drawnTurn` took the ship's whole orientation and the renderer then turned the body to the player's own yaw, which is the world's. It now takes only the tilt, the least turn from the world's up to the frame's (`HoldRule.drawnTilt`, unit tested in `HoldRuleTest`). After the fix, held and let-go shots face the same way, and the pigs of `scene frames` still stand on the 45° deck.
  - **The inventory and Body tab previews** were drawn turned too: `HeldClient.push` ran inside them. It does nothing while a screen poses the body now (`BodyRenderer.posed()`).
  - **Another mod cancelling a render:** `HeldClient.beforeRender` runs at `LOWEST` priority and so never for a cancelled render, which has no `Post` to pop the pose it pushed.
- `helm-qe-drain` (also landed without a check) checked out: at the Helm with 16 stone in hand, Q and E dropped nothing and opened no screen.

## Known issues
- **The `scene ship` ship cannot roll.** Holding E at its Helm asks for roll 1.00 (`debug helm`), but its roll authority is 0 and it does not spin, while the pilot HUD lists RR and RL. Either the scene's thrusters sit where they give no roll torque, or the authority misses it. Not looked into yet.
