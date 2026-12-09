## Asteroids: a region's wreck hides in a hollow giant's cavern (2026-12-09, hollow-hidden-wreck)

- The first half of the ambience plan's `hollow-wreck-and-dig` (the owner's answer n1207d-hollow, its "hidden wreck"). Stacked on hollow-giants. The dig (old tunnels, a dead drill rig and a log) is a later PR: its log needs approved words.
- `RelicField.Hideaway` (new; set with `hidingIn`): given a region's open spot and the box it must stay in (the region less its margin, the field's floor and ceiling), a place in that box or null. `RelicField.in` asks it after the spot is drawn and the clearance checked, and keeps the spot's seed and heading, so the region's design is the same and everything that reads `in` (the generator, beacons, the scanner, the cleared regions) agrees on where the wreck lies.
- `AsteroidChunkGenerator.relics` sets the hideaway: the cavern middle (`AsteroidHollows.Hollow.cavern`) of the nearest hollow giant among the bodies of the asteroid cell of the open spot and the 26 round it whose cavern middle is in the box (`AsteroidHollows.hideaway`, config-free). The wreck is written there as any wreck is; one longer than the cavern runs on into the giant's rock.
- Tests: `AsteroidHollowsTest.aWreckHidesInTheNearestCavernInsideItsBox` (unit: the nearer of two hollow giants, a carved place, none outside the box on any side or below its floor, none at share 0, none in a large body); `RelicFieldTest.aHiddenWreckKeepsItsSeedAndStaysInItsRegion` (unit: the same seed and heading, the box inside the region with its margin, a null hideaway changes nothing); GameTest `HiddenWreckGameTests.aWreckHidesInAHollowGiantAndItsBeaconFollows` (with every giant hollow, some of 121 regions' wrecks hide, each in its region, carved out of a hollow giant, with its open seed, and the first's beacon blinks there; with none hollow every wreck is in the open).
- Seen to fail: FAULTS_RESULT
- Docs: `docs/design/machines-and-materials.md` ("Hollow asteroids and crystals"), `docs/design/relics.md` (the rare finds).
- Not seen in a client: a wreck in a cavern, for the stretch's batch client check.
- Known issues: a wreck in a region whose chunks were partly generated before this change may finish in its new place and leave its first chunks' share where it was (as with any change that moves wrecks not yet generated). Every `RelicField.in` call in deep space now asks the asteroid field for 27 cells (each cached), which beacons and the scanner do every few seconds; not measured.

## Decisions pending (for the owner)

- (n1208k-hidden-wreck-reach) Gameplay and numbers: a wreck hides when a hollow giant's cavern lies in its spot's asteroid cell or the 26 round it (about one region in ten at the default hollow share) and inside the region's margin; the nearest such cavern. Default: this.
- (n1208k-hidden-wreck-any-design) Gameplay: any design may hide, a long one running on into the rock round the cavern, rather than only those that fit. Default: any design.
