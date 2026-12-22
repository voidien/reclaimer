## 2026-12-21: A Charging Pad says when it has too little power (`pad-no-power-line`)

Found by reading the code in the known-issues sweep.

- A pad with less than a second's power for a drone charges nothing, and said only "Charging 0 drones within 8 blocks" with a flat drone hovering beside it.
- Its goggles and Jade now add in gold "Too little power to charge every drone in reach", and so does the line a right-click gives.
- It is not said with no drone in reach, with every drone full, or for a drone another pad charges. What a pad charges and pays is as before.
- Docs: `docs/design/plans.md`, "Done, Charging Pad".
- Test: `HelperBatteryGameTests.aChargingPadChargesADroneAndPaysForIt` reads both lines on an empty pad, a charging one, and an empty one beside it.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-pad-no-power-line`.

Not seen in a client: the test reads both lines; they show where the pad's other lines already do.
