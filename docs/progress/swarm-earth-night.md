## Dyson: the swarm's night band on Ruined Earth, and restored sectors lit at night (2026-12-10, `swarm-earth-night`)
**Asked by:** the Dyson Swarm plan (`swarm-plan.json`, slug `swarm-earth-night`), the owner's answers n1206g-swarm-earth-night ("a band of reflected light across the sky": Build it with the swarm) and n1206g-swarm-earth-days ("restored sectors stay lit at night": Yes).

**Where the plan differed from the code:** Ruined Earth's dimension type has `fixed_time` 4000 (a morning), so the planet never has a night by default, and nothing this PR draws shows in a normal world. It is built anyway, keyed to the time of day, so a datapack that gives Earth a day cycle (or a later PR that does) sees it; whether Earth should get one is a question below.

- `client/render/EarthNightMath` (pure): `night(timeOfDay)` (0 with the sun 0.1 over the horizon, 1 some way below, smoothstep), the band's alpha (0.35 x night x the live satellites' share of 500 x the air's `SkyLook.spaceAlpha`), its brightness along the sun's path (0.3 beside the sun, 1 opposite it), how restored the ground round the player is (25 points within 16 blocks, so the light eases over a sector line), how lit that is (times the light satellites' share of 500: no mirrors, no light), and the lightmap lift.
- `RuinedEarthEffects` and `RuinedEarthFog`: at night the dome and the fog go toward a night blue (less by three quarters where fully lit); a soft band of added light in the swarm's colour runs along the sun's path (`drawNightBand`, timed on the `DYSON_EARTH_SKY` frame-cost line; nothing drawn by day); `adjustLightmapColors` (NeoForge's hook in vanilla's `LightTexture`) raises the sky darkness the lightmap is drawn with toward dusk's (0.8) by how lit the player's place is, adding exactly the sky light vanilla would have drawn with that sky. Sodium, ModernFix, FerriteCore and ImmediatelyFast: the band goes through the existing `renderSky` hook and the light through vanilla's lightmap texture, which Sodium reads as it is; no chunk rendering is touched.
- Client only: the server's light, so mob spawning and crop growth, is vanilla's (dark at night, were there a night).
- Docs: `docs/design/earth.md` (night on Earth), `docs/design/art.md` (the band's look), `docs/design/machines-and-materials.md` (the swarm's look list).

Tests: `EarthNightMathTest` (6 unit tests: the band by time of day, none at Earth's own fixed morning; the band by swarm and air; brightest opposite the sun; a restored sector lit, eased over its edge, dark with no mirrors; the lift equals vanilla's lightmap with the lighter sky, never darker by day; the dome by night and lit ground). No GameTest: nothing runs on the server.

FAULTS_LINE

CLIENT_LINE

Known issues: none new (the planet's fixed morning is the plan's premise, asked below, not a fault of this PR).

## Decisions pending (for the owner)
- (decided alone, look only) The lit-at-night rule is client-side: the lightmap and the dome of a restored sector stay bright where the player stands, and the server's light, mob spawning and crops are unchanged. A server rule would be saved-data/gameplay work for its own PR.
- (decided alone, look only) How lit: up to dusk's sky darkness (0.8 of day), scaled by the light satellites' share of 500 (no mirrors, no light), eased over 16 blocks each side of a sector line; the dome keeps three quarters of its night darkening away.
- (decided alone, look only) The band: along the sun's path, about 6 degrees each side, the swarm's pale blue, added light, alpha 0.35 at a full swarm in clear air, brightest opposite the sun (overhead at midnight); it shows from dusk, fading in as the sun sinks.
- (still a question) Ruined Earth's dimension type has a fixed morning (`fixed_time` 4000), so there is no night there and the band and the lit sectors never show by default. Should Earth get a day cycle (a gameplay change: crops, mob spawning, the Greenhouse's dark, solar, every "Minecraft day" timer), or stay a fixed morning with this left for datapacks? Recommended: keep the fixed morning for now and ask again with the Earth phase's next balance pass.
