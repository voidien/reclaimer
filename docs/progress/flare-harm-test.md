## flare-harm-test: a test holds a solar flare's harm on a Mech (2026-11-27)

Row `n1127d-flare-harm-test` on the Running Decisions page, the owner's answer of 2026-11-27 ("Build it"), from the
known-issues sweep (`ki-sweep-1127c`). Test code only; the flare is unchanged.

- `WeatherGameTests.aFlareTakesATwentiethOfAMechsHealthASecond` (in the cover test's batch, `weather_cover`: weather is the whole level's, and the two set and restore it within one tick each):
  a preset Mech in the open, the shipped `solar_flare` set active by the level's weather state. Four seconds at full strength
  take four twentieths of the body's health under its plating (4.0 of a Mech's 20.0), four seconds at half strength, the
  weakest a flare comes, half that; and the flare still lasts 20 to 45 s. So the shortest weakest flare takes half a Mech's
  health and the longest strongest more than all of it: the number is still the owner's to keep or change (idea
  `n1123d-flare-harm`), and now a change to it, or to the weather code, shows.
- A test player does not tick: the test ends its spawn protection first (`TestPlayers.endSpawnProtection`; without it the
  flare took nothing) and ends the half second a hurt body is spared before each second's blow.
- The known-issues line on the flare's harm no longer says that no test checks it.
- **Found on the way: the suite depends on the order of its batches.** The test first had a batch of its own
  (`weather_flare`). One more batch name changes the order every batch runs in, and in the new order two other tests failed,
  twice in two verifies: `HeldHandoffGameTests.aStandingBodyLetGoIsLiftedClearNotKicked` (a pig kicked on letting go) and
  `DustGameTests.flyingThroughCloudCollectsItsKind` (a new player holding 67.5 Ice it never gathered). Both pass alone. What an
  earlier batch leaves behind is not found; the flare test shares `weather_cover` instead, so the order on `main` is the old
  one. The known-issues line has the numbers, and the dust test's message now says both of its.

Faults caught: 1 of 1 (`BuiltinWeather.damage` taking twice the share: "four seconds of a full flare took 8.0 of a Mech's 20.0 health, not four twentieths (4.0)").

Not seen in a client: test code only.

Known issues: the suite depends on its batch order (in `docs/known-issues.md`).
