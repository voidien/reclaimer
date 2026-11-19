## 2026-11-19: an idle Helm tells how its vessel drifts (`idle-helm-velocity`)
The T14's braking GameTest found it: a Helm with no pilot, no script and no parking hold built its readout with a zero velocity and spin, so a script's `getVelocity()` and `getSpin()` read 0 and the shipped `braking` program said "At rest" of a drifting vessel until it took the Helm.

- `ship/HelmBlockEntity`: the idle tick reads the vessel's velocity and spin from Sable's body, turned into the ship's frame as the flown tick does (`motionInShipFrame`), and builds the readout with them. A parked vessel at rest still reads 0, as it is. The idle readout still looks at no thruster (a walk through them each tick for every empty Helm is what it avoids), so the thruster count, the twelve ways and the supplies stay 0 there: a known issue, and the next PR.
- Test: `AeronauticsGameTests.anIdleHelmTellsHowItsVesselDrifts` (aero, X 441,000): the Helm ship set drifting 2 blocks a second north (the Helm's facing) and 0.5 up, and turning 6 degrees a second left, with no one at the Helm; `getVelocity` reads surge 2, heave 0.5, sway 0 and a speed of about 2.06, and `getSpin` reads yawRight -6, no roll and no pitch.
- Docs: `docs/CC_PERIPHERALS.md` (`getVelocity`, `getSpin`: an idle Helm reads them too), `docs/design/ships-and-stations.md` (Helm PR 3's readout), `docs/known-issues.md` (the idle Helm's thruster readings).
- Fault checks (`tools/fault.py`, one grouped run): 2 of 2 caught. The idle tick given zeros again (velocity read 0 for surge, heave and speed), and the spin alone left at zero (surge 2.0 and sway 0.05 read right, yawRight 0).
- Not seen in a client: a script's readout, with nothing drawn; the pilot's HUD is sent the flown readout, which did not change.

## Known issues
- An idle Helm's `getThrusterCount`, `getTranslation`, `getRotation` and `getSupplies` still read 0 (it looks at no thruster), so the shipped `fuel-gauge` program, once mended, says "none aboard" beside an empty chair. A line in `docs/known-issues.md`; the next PR works them out when asked, as `getAcceleration` does.
