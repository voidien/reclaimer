## 2026-12-22: Ships, the Helm's goggles speak of power only where it needs some (`helm-goggles-charge`)
- An empty Helm's goggles said "No power to charge a pilot" also where the config makes that untrue: with `ship.helmChargeFePerEnergy` at 0 it charges for free, with `ship.helmCharge` at 0 it charges no one. It says so now only while both are above 0 (`HelmPower.outOfPower`). Neither is a default, so a game with the default config looks the same.
- Tests: `HelmPowerTest`; `HelmPowerGameTests.aPoweredHelmChargesItsPilotUnderAHull` reads an empty Helm's goggles with each of the two at 0.
- Seen to fail: 4 of 4. In the game test, a Helm that asks only whether it is empty says it has no power with the price at 0; in `HelmPowerTest`, three changes to the rule itself.
- Not seen in a client: the line itself is unchanged; only when it shows changed.
- Known issues: none new; `helm-charges-pilot` is fixed.
