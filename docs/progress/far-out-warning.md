## The pilot HUD's far-out row (2026-11-11)

The owner's answer on the running decisions page: two steps, a note at 1,000,000 blocks and a warning at 4,000,000.

- While at a Helm on a ship, off Earth, the rows right of the hotbar gain one over the speed: amber "FAR OUT: COARSE MOTION" (short "FAR OUT") once the largest coordinate reaches 1,000,000, red "TOO FAR OUT: MOTION IN STEPS" (short "TOO FAR") from 4,000,000 (`PilotHudLayer.farOut`, pure, 0, 1 or 2).
- Client config `helmFarOutNote` and `helmFarOutWarning` (0 to 30,000,000; 0 switches a step off).
- The row shares its place with Earth's vertical-speed row: a row each made the pilot's stack overlap the top centre at GUI 320x240 under a boss bar (`HudSlotsTest`), so the tallest stack is as tall as before.
- Tests: `PilotHudLayerTest.farOutIsANoteThenAWarningByTheLargestCoordinate` (fault-checked: the warning step moved, "expected: <2> but was: <1>"); the two short forms in `HudShortFormsTest`.
- Seen in the client with the two limits lowered: the amber and the red row, short forms at that width.
- Full CI is due: this is the fifth code merge since c252c4fd (unless the T14's Spire fix lands first and takes the run).

## Decisions pending (for the owner)

- **The far-out row's words.** Default: "FAR OUT: COARSE MOTION" / "TOO FAR OUT: MOTION IN STEPS". Say other words and they change in the lang provider.
- **On Earth the far-out row does not show** (the vertical speed keeps the row). Default taken because Earth's sectors lie within about a thousand blocks of its centre. Alternative: on Earth the speed row takes the far-out colour.
- **The limits are client config**, since the row is display only. Alternative: common config, if a server should set them.
