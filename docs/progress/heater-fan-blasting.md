## A lit Heater heats a fan for blasting (2026-11-21, `heater-fan-blasting`)
From the survival run check (the stretch's scope, the owner's briefing of 2026-11-21): Create blasts by fan only over lava or a lit Blaze Burner, and survival in deep space has neither, so no fan could blast. The Refined Metal Nodule (Fan blasting of Metallic Grains, on the way to the Micro-Alloy Sheet) could still be made in a vanilla Blast Furnace, but Create's bulk smelting by fan was out.
- The Heater is in `create:fan_processing_catalysts/blasting` (`ModBlockTagsProvider`). Create's blasting takes a tagged block whose `BlazeBurnerBlock.HEAT_LEVEL` is Fading or more, which the Heater carries: Kindled on Carbon Flakes, Seething on Forge Energy. An unlit Heater (None) blasts nothing. It is in `create:fan_transparent` too, as the Blaze Burner is: the Heater is a full block, and without that the fan's air stopped at it and never reached the items beyond (the first run of the test found it).
- Tests: `FanRigGameTests.everyFanRecipeRunsOnARealFan` runs every blasting recipe of ours twice, over lava and over a Heater lit on Carbon Flakes.
- Run: `FanRigGameTests` passes (all 4 jobs). Faults: the Heater out of the blasting tag, then out of `fan_transparent`: each fails "refined_metal_nodule over a Heater: nothing after 300 ticks".
- Not seen in a client: a fan blasting over a Heater.

## Decisions pending
- **n1121b-heater-fan-blasting** (default taken): a lit Heater counts as a Blaze Burner for a fan's blasting. Other choices: not built, the Blast Furnace being enough; or the Heater for fan smoking too (not looked at: food matters little to an AI).
