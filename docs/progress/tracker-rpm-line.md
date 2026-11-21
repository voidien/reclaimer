## The Solar Tracker's readout says what it makes (2026-11-21, `tracker-rpm-line`)
Found in the first-hour pass, part 4 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). Placed on a wreck's hull in deep space's sun, a Solar Panel's Jade box said "Sunlight: 100% of full, 10 FE a tick", and a Solar Tracker's beside it only "Sunlight: 100% of full": a player with no Engineer's Goggles (Create's lines show only through them) could not tell that it turns, how fast or how hard.
- **The line** (`goggles.void_reclaimer.solar_tracker.sunlight`): "Sunlight: 100% of full, 16 RPM and 256 SU", the speed it turns at and the stress it gives for that light. A Solar Tracker Mk II says its own (32 RPM and 2,048 SU), and a tracker turned off in config says 0 RPM and 0 SU. Under goggles it stands under Create's capacity lines, as before.
- **`SolarOutput.stress(skyLight, maxStress)`** (pure): the light's share of full, rounded to a whole SU. `SolarTrackerBlockEntity.addMachineLines` passes it with the generated speed.
- `docs/design/machines-and-materials.md`, "The Solar Tracker", says so.

Tests: `SolarOutputTest.theStressReadIsTheLightsShareOfFull` (unit, new): full sun, brighter light, half light, a share that rounds, and the dark.

Client look: a Solar Tracker set on a stone block in deep space (world vrtrack1, GUI 3), aimed at: Jade read "Sunlight: 80% of full, 16 RPM and 205 SU" (80% of 256 SU, rounded), where it had said only "Sunlight: 100% of full" in the first-hour pass.
