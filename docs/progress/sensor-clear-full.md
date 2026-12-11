## UI: "No dust detected" only in the full HUD (2026-12-11, sensor-clear-full)

- The UI audit's top centre ("'No dust detected' stays there permanently"; proposal: "top centre is for transient and urgent lines only ... 'No dust detected' shows only in full mode"): the Dust Sensor's clear line now shows only in the full HUD mode; in no hints, minimal and hidden it goes, and the hum's signal line and bar under it stay (`HudMode.showsIdleLines`, read in `DustSensorLayer.pieces`). Inside a cloud nothing changes. The audit's other half, the sensor's steady state as one row in the bottom-left cluster, is not built.
- Tests: `HudModeTest.onlyTheFullHudKeepsLinesThatSayNothingIsHappening`; faults 2 of 2 caught.
- Client look: 2026-12-11, test client with the Dust Sensor fitted, outside a cloud: in the full HUD "No dust detected" stands at the top centre; after one press of F6 (no hints) the top centre is empty, and in minimal it is too.
- Left: the audit's other half, the sensor's steady state (cloud kind and density, the hum's signal) as one row in the body's cluster, is not built: while flying at 320 x 240 the cluster has only 1 to 2 px to spare (`HudSlotsTest`; a 3 px taller pinned objective already left its toggles out), so one more row would push the toggles off on the smallest screens.

## Decisions pending (for the owner)
- n1211y-da-sensor-clear-full: the Dust Sensor's "No dust detected" shows only in the full HUD mode (gone in no hints, minimal and hidden); its signal line stays. (Decided alone: what the HUD shows by mode, the UI audit's proposal.)
