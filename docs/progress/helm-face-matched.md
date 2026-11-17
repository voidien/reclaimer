## 2026-11-17: `faceVelocity` looks the way the ship goes past the vessel it matches (`n1116z-ap-face-velocity-matched`)
The owner answered the Running page's row `n1116z-ap-face-velocity-matched` "Build it" (2026-11-17). A script that matched speed with a vessel (`matchNearestVessel()`) and then asked for `faceVelocity()` got the nose along the ship's way in the world, which beside a vessel going the same way points nowhere useful.

- **The change:** `Autopilot.FaceVelocity.facing` takes the velocity of the matched vessel (`Situation.matched()`, already handed to every command) off the ship's before it picks the way; with no match it is the world's way as before. Slower than `SLOWEST` (0.1 blocks a second) past that vessel it asks nothing, so a ship pacing the other vessel exactly leaves the nose to the script's RCS lock. The Helm needed no change: it already hands the matched vessel's velocity to every command.
- **Not a `matchVelocity`:** a standing `matchVelocity` command is replaced by `faceVelocity` and takes its match with it (one command at a time, as before), so this is for the match a script makes with `matchNearestVessel()`, or a pilot's match left standing.
- **Tests:** `AutopilotTest.faceVelocityLooksTheWayTheVesselGoesPastTheOneItMatches` (the way past the vessel, back from a faster one, nothing when pacing it, the world's way with none matched) and the GameTest `AeronauticsGameTests.aScriptsFaceVelocityLooksPastTheVesselItMatches` (spot 423_000: the gyroscope rig matches a stone vessel going north a little slower and so goes north-east past it; the nose, which starts north, turns onto that way and not onto the ship's own).
- **Docs:** `docs/CC_PERIPHERALS.md` (the `faceVelocity()` row) and the autopilot table in `docs/design/ships-and-stations.md`.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
