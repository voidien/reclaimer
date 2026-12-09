## Weather: a longer flare warning with each Dyson tier (2026-12-08, swarm-flare-warning)

- The swarm watches the sun (rows n1206d-swarm-warning and n1206f-swarm-flare-seconds, the owner's answers of 2026-12-06): weather tagged `#void_reclaimer:swarm_watched` warns `weather.flareWarningPerTier` seconds (15) longer for each Dyson tier, so the solar flare, the one tagged by default, warns 45, 60, 75, 90 or 105 seconds ahead at tiers 0 to 4. The tier is `DysonSphereData.tier()`, which never falls below the tier reached, so a swarm thinned by wear still warns as far ahead. The warning is set as the weather is picked or started (`SpaceWeatherTicker.candidate`), so a tier reached during a warning changes the next one.
- `WeatherClock.warningSeconds` (pure) holds the rule; the tag is a new extension point (`docs/design/extension-points.md`), hand-written beside the shipped weather files in `src/main/resources`, since datagen's registry lookup does not hold the hand-written space weather.
- Tests: `WeatherClockTest.aWatchedWarningGrowsFifteenSecondsATierReached` and `weatherTheSwarmDoesNotWatchKeepsItsOwnWarning` (unit); `WeatherGameTests.atDysonTierTwoAFlareWarnsThirtySecondsSooner` (the shipped flare at tier 2 warns 75 seconds, the untagged test storm keeps its 2; batch of its own, since weather and the sphere are world-wide).
- Seen to fail (`tools/fault.py`, 5 of 5 caught): the tier left out of the rule ("tier 0: expected 45 but was 60") and every weather watched ("expected 30 but was 90") in the unit tests; in the GameTest, the tag check dropped ("the swarm lengthened a storm it does not watch: 32"), the tier read as 0 and the tag holding the ion storm instead (both "a flare at tier 2 warns 45 seconds ahead, not 75").
- Not seen in a client: the warning line on the HUD reads the same state, only its seconds are more.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208j-flare-watch-tag, OPEN) Which weather does the swarm warn of sooner? Default taken: a space weather tag `#void_reclaimer:swarm_watched`, holding the solar flare (a pack adds its own). Other options: every weather that strikes along the sun line (`exposure: void_reclaimer:sun_line`), or a `swarm_watched` field in the weather file.
- (n1208j-da-flare-tier-now) The warning adds 15 seconds for the sphere's tier now (never below the tier reached) rather than reading `tierReached` alone: the two agree once a launch has set it, and the tier now also covers a sphere set by a command. Implementation; decided alone.
- (n1208j-da-flare-tag-file) The tag is a hand-written JSON beside the hand-written weather files, not datagen: datagen cannot see those entries to check the tag. Implementation; decided alone.
