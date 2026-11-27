## body-charging-shade: a body and a Helper Drone charge by the shade rule (2026-11-27)

Row `n1127d-body-charging-shade` on the Running Decisions page, the owner's answer of 2026-11-27 ("Build it"). It came from the
known-issues sweep (`ki-sweep-1127c`).

- **What was so:** `EnergyTicker.sunExposure`, which a body and a Helper Drone charge by, read the game's raw sky light. The game
  takes one step off everything under a lone block at any height, so a ring block far overhead took a fifteenth of a body's
  charge, while the trackers, the Solar Panel, the Greenhouse and the Backup Core had been let off that step since 2026-11-26.
- **Now:** `Sunlight.litIn(level, cell)` gives the sky light of the cell a thing stands in, with the one step let off unless
  something stands in the `sunShadeReach` (8) blocks straight above. `sunExposure` reads it. A block close above still costs a
  fifteenth; a ship's hull overhead still shades fully (`Ships.hullOverhead`).
- **Test:** `SolarTrackerGameTests.aBodysSunlightFollowsTheShadeRule`: open sky, a block 8 above (one fifteenth less), a lone
  block 12 above (nothing less, though the game's light is 14).
- **Docs:** `docs/design/machines-and-materials.md` ("Shade from a block overhead"), `docs/design/world-and-dust.md` (Charge).
- `BackupCoreBlockEntity.skyLight` still reads raw sky light; only tests call it, so it is left alone.

Faults caught: 1 of 1 (`sunExposure` put back on raw `getBrightness`: "a lone block 12 above left a body's sunlight at 9 of 10").

Not seen in a client: the change is a server number with no new word or picture; the GameTest reads the same call a body and a
drone charge by.
