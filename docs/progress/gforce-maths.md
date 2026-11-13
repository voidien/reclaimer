## 2026-11-13: G-force, step 1: the plan and the maths (`flight/GForce`)
The owner's go of 2026-11-13: G-force next, the meter first. Their answers are in `docs/design/plans.md` ("G-force", 2026-11-05) and on the G-force calls page (https://claude.ai/artifact/NXznXTSMeYpgvyMHmNPpEU, all seven rows answered): read like an accelerometer; crashes folded in, a hit counting the speed lost as if spent over a twentieth of a tick; your body, a shell while linked, mobs and helper drones; it builds up and cools down like heat; the frame wears first, then parts at random; a setting chooses whether the dampener may hurt; a meter above 5 g, and a red edge and a sound near the limit; 10 g held or 30 g at once, in config.

This PR adds only the pure maths, `flight/GForce`, with `GForceTest` (10 tests). Nothing in the game calls it yet.
- `reading(before, now, pull)`: what an accelerometer reads over one tick, in g. 1 g is 0.08 blocks a tick squared, vanilla's gravity and a full Gravity Generator's pull. The change in velocity less the field's pull: a body held still on a deck under 1 g reads 1, one falling freely reads 0.
- `impact(speedLost)`: a crash, the speed lost over 1/20 of a tick. A hit at 5 blocks a second reads 62.5 g. `speedForImpact` is its inverse: the owner's 30 g at once is a hit at 2.4 blocks a second.
- `load(load, reading, rise, fall)`: the held load, like heat. It closes `rise` of the gap to a higher reading each tick and `fall` of the gap to a lower one. `share(seconds)` turns a time into that share, about two thirds of the way in that time. Five ticks at 25 g leave the load near 3 g; 11 g held passes 10 g after about 5 s (with a 2 s rise); 9 g never does.
- `ticksToReach(reading, limit, rise)`: how long a steady reading takes to reach a limit, for the HUD's warning.
- `over(value, limit)`: the share over a limit, for the harm.

For scale: the starter drone's thrust is 0.375 g and its dampener 0.5 g, so flying a body alone never comes near the limits. Crashes, ships, launches and fields are what can.

### The plan (one PR each, in this order)
1. **This PR:** the maths and the plan.
2. **The meter (`gforce-meter`):** measure, keep the load, show it in a debug readout. No harm yet.
   - Who is measured, and where:
     - **A free-flying body:** on its client, which moves it. The reading is the second difference of its own positions each tick, in the world's frame so a ship carrying it counts, less the field's pull (`space/GravityField`). The client sends one float a tick while the reading is over 1 g, and one 0 when it drops back (a new `GForcePayload`). The server takes the client's word only as far as the body could have gone: its thrust, brake and boost, the field's pull, and a carrying ship's own acceleration, as `BodyCrash` already bounds a crash report.
     - **A held body, a seated body, a linked shell, mobs and helper drones:** on the server, which moves them, from the second difference of their positions.
     - **A crash:** the speed `BodyCrash.heard` already settles, as `GForce.impact`.
   - **The load:** a per-entity value that is never saved. It cools in seconds, so a reload that starts it at 0 loses nothing, and the save format does not change.
   - **The debug readout:** `/void_reclaimer debug gforce [entity]`: the last reading, the load, the peak of the last 5 s, the two limits, and the ticks to the held limit at the current reading. It goes into `docs/debug-commands.md`.
   - **Config:** `gforce.heldLimit` 10, `gforce.instantLimit` 30, `gforce.riseSeconds` 2, `gforce.fallSeconds` 3, `gforce.dampenerHurts`.
3. **The harm (`gforce-harm`, reviewer agent; full CI after it, since it touches wear and health):**
   - Over the held limit, or a reading over the instant limit: the frame wears first, then parts at random (`body/Wear`), then health.
   - A crash goes through it: `BodyCrash` hands its impact to G-force on the same curve as now (`CrashRules.healthShare`, in g).
   - Mobs and helper drones take plain damage.
   - The dampener setting decides whether the dampener's braking counts.
   - A `GForceEvent` in `api/event` lets an addon change or cancel the harm, with a GameTest (extensibility rules 4 and 7) and a row in `docs/design/extension-points.md`.
4. **The HUD, one client step per PR:**
   - a meter above 5 g (`docs/design/ui.md`, a layout slot);
   - then the red edge and the sound near the limit (at 70% of either limit; comfort's reduce-flashing option dims the edge).

## Decisions pending (for the owner)
- **Crashes would hurt from 2.4 blocks a second (2026-11-13, default taken alone, no code yet):** the owner's numbers (30 g at once, a crash spread over 1/20 tick) make a hit hurt from 2.4 blocks a second, where today it hurts from 5 (`crash.safeSpeed`). The default for the harm PR is to follow the owner's numbers, both in config. To keep today's 5 blocks a second, the instant limit would be 62.5 g, or a crash would be spread over 1/10 of a tick.
- **The dampener setting's default:** the owner chose "a setting chooses" whether the dampener's braking may hurt. The default for the harm PR is that it does not, Space Engineers' way (the calls page's lean). A dampener braking at a body's own 0.5 g never comes near the limit anyway; the setting matters only for strong brakes and for ships.
- **Speed set in one tick:** a launch, a winch recall or a gravity field switched on reads as a spike. The default for the meter PR is to count it, like any other change of speed, and list each in the readout, so the harm PR can leave out what the owner wants left out.
- **Where a free body is measured:** the default above is its own client, bounded on the server, because the server sees a client-moved body's positions in uneven bunches, and that jitter alone would read several g. The other way, measuring on the server and smoothing the positions, needs no new payload but smooths away short real spikes.
