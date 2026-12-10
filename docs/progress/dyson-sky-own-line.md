## Debug: /vrclient framecost times the Dyson sky in deep space on its own line (2026-12-10, `dyson-sky-own-line`)
- `FrameCost.DYSON_SKY` ("render/DysonSky in DeepSpaceEffects sky", in `COVERED`): a probe right around `DysonSky.render` inside the deep-space sky, as the Earth sky's `DYSON_EARTH_SKY` already was, so the swarm and shell's cost is one number in one run instead of the sky line less the same line at tier 0 in a second scene. The sky line still holds it. `docs/debug-commands.md`'s `framecost` row says so.
- `FrameCostCoveredTest.theDeepSpaceSkyTimesTheDysonSkyApart`: the call sits alone between a probe's start and its end as `DYSON_SKY`, a covered row of its own named for the deep-space sky (the Replicator's probe check is now shared as `assertCallProbed`).
- Fault check (in the ship's hold, `--faults`): the probe ended under the sky's row, a line slipped between the probe's start and the call, the row left out of `COVERED`.
- Closes: n1202b-dyson-sky-own-line
- Not seen in a client: one more row in a debug report; the probe's placement is read from the source by the unit test.

## Decisions pending (for the owner)
- (Decided alone: tools.) The row is named "render/DysonSky in DeepSpaceEffects sky", after the Earth sky's "render/DysonSky in RuinedEarthEffects sky", rather than the idea's bare "render/DysonSky", so the two skies' swarm rows stay apart.
