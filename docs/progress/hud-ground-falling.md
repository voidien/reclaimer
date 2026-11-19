## 2026-11-18: resting on an asteroid is not falling
A known issue from "GRAV on the HUD" (2026-11-10, `docs/known-issues.md`): "FALLING: DAMPENER OFF" showed while a body rested on a big asteroid with its dampener off, since the flight readout did not look at the ground.

- `client/hud/FlightHudLayer.statusKey` (new, pure): which status line the readout shows. In a gravity field with the dampener off a body off the ground reads "FALLING: DAMPENER OFF" as before; one resting on the ground reads "Dampener OFF", or "TOO HEAVY" when its thrusters cannot lift it. Every other line is as before. The lang keys stay written in full, so `TranslationKeysTest` still checks them.
- Unit test `FlightHudStatusTest`: the ground case, and every other line as before.
- `docs/known-issues.md`: its line is gone.

Seen in a client on 2026-11-18 (`drone-waiting-for`) on a large asteroid: "HOVER", then "FALLING: DAMPENER OFF" on the way down, and no "FALLING" once it rested.
