## 2026-11-17: a real computer burns the orbit keeper on a real vessel, and the keeper's burn works on a Helm nobody flies (`ap-burn-test`)
The owner's approved item of the Helm's autopilot follow-ups (`n1116z-ap-burn-test`, "a GameTest of the orbit keeper's burn on a real ship"). The burn had unit tests with stand-in peripherals and no run on a real Helm; the first real run found the burn could not start.

- **The bug the test found.** `orbit-keeper burn` refused with "It cannot burn: the vessel has no thruster" on every Helm nobody flies (no pilot, no script, parking hold off, the keeper's own warning says the hold must be off): such a Helm only looks at the vessel with no thruster list, so `getThrusterCount()` read 0 (and no fuel, no push), and the keeper checked before it took the Helm. A parked Helm would have counted them, but its hold brakes the orbit the keeper wants to lift.
- **The fix, in the script.** `cannotBurn` takes the Helm first, with its dampener off as the burn does, asks the Helm for its thrusters (each call to the Helm takes a tick, so it has looked again; three asks at most), and lets go with `clearInput` when the vessel cannot burn. The pilot check stays first, so a seated pilot's Helm is not taken.
- **Test.** GameTest `aRealComputerBurnsTheOrbitKeeperToLiftAVesselsClosestPassRoundAFoundBlackHole` (`CCRealComputerGameTests`, computer id 5_226_011, batch `cc_real_burn`): a real computer beside the Helm of `AeronauticsGameTests.holdHull`'s vessel (ion engines and RCS jets, charged), ten edge radii out from a found black hole and sent sideways at the speed whose closest pass is the edge. The keeper says its orbit, burns on the far side and says "Closest pass lifted from A to B blocks", with B past A and past one and a half edges, and lets the Helm go. The test holds each tick to a twentieth of a second for as long as it waits (a burn flies by game time and the computer runs in real time), and the vessel and the hole are removed at the end. `holdHull` is package-private now.
- **Unit tests.** `LuaProgramsTest`'s four keeper-burn tests count the take of the Helm by the check, and one new case checks that a refused burn flies nothing and lets the Helm go.
- **Docs.** `docs/CC_PERIPHERALS.md` (the orbit keeper's row).
- Not seen in a client: the keeper is a computer program.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- **A Helm nobody flies could count its thrusters** (a script's `getThrusterCount()`, `getTranslation()` and `getSupplies()` read 0 and empty on it, because its readout is made with no thrusters to save the walk through them): a script that reads them before it takes the Helm is told a vessel has none. The keeper now works round it; a count every second or so would be cheap and would mend it for every script. Not built, the Helm's tick being the hottest code of the mod.
