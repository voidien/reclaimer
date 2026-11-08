## Helm cap indicator on the pilot HUD (i047 item 2, 2026-11-07)
- The Helm's readout carries its speed cap (`Readout.speedCap`, config `ship.helmSpeedCap`, one float more in the payload). `Readout.atCap()` is true from the last block a second under the cap, the ramp where the keys ease off (`HOLD_RAMP`), and over it.
- At the cap the pilot's speed row turns amber and reads "119.9 b/s AT CAP", or "119.9 CAP" where room is short (`PilotHudLayer.speedForms`). Under it, the row is the usual "49.7 b/s".
- Tests: `PilotHudLayerTest.theSpeedRowSaysWhenTheHelmsCapHoldsTheShip` (under, in the ramp, over, no cap sent) and the readout's codec round trip in `AttitudeTest`. Fault-checked: with no ramp, the ramp case failed; with the cap not read back, both codec tests failed.
- Seen in the headless client (`scene ship`, `debug sit`, `debug shipspeed 0 0 -97`, forward held): "119.9 b/s AT CAP" in amber.

## Ideas for the owner
- **The Helm cap didn't hold on low power (seen while checking this):** with forward held from 97 b/s, the scene ship reached 119.9 b/s against a cap of 100, its energy at 10% and the ship tumbling (roll -126). At full power the cap brought 120 b/s down to 98.6 within a second. Whether a starved ship should be allowed past its cap, or the keys' push should stop at the cap whatever the brakes can do, is a balance call. A GameTest with dry RCS thrusters would pin it down.
- **A goggles readout covers the pilot's rows:** looking at an RCS Thruster while seated, its "Firing at 24% throttle / Energy" panel draws over the speed and exit rows on the right. Hiding the block readouts while piloting, or moving them left of the stack, would keep the rows readable.
- **The CC Helm peripheral could report the cap:** `speedCap` is in the readout now, so a `getSpeedCap()` or an `atCap` field would be one line.

## Decisions pending (for the owner)
- **What "wire-order replay test helper" (i047 item 1) means:** no review note, progress file or code says more than those words, so it was not built. Default: left for the owner to describe; the next i047 items went ahead.
