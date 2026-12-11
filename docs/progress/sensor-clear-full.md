## UI: "No dust detected" only in the full HUD (2026-12-11, sensor-clear-full)

- The UI audit's top centre ("'No dust detected' stays there permanently"; proposal: "top centre is for transient and urgent lines only ... 'No dust detected' shows only in full mode"): the Dust Sensor's clear line now shows only in the full HUD mode; in no hints, minimal and hidden it goes, and the hum's signal line and bar under it stay (`HudMode.showsIdleLines`, read in `DustSensorLayer.pieces`). Inside a cloud nothing changes. The audit's other half, the sensor's steady state as one row in the bottom-left cluster, is not built.
- Tests: `HudModeTest.onlyTheFullHudKeepsLinesThatSayNothingIsHappening`; faults 2 of 2 caught.
- Not seen in a client: one line fewer in the top centre stack outside the full mode, which `HudModeTest` and the stack's own tests cover; the stack's placement is unchanged.

## Decisions pending (for the owner)
- n1211y-da-sensor-clear-full: the Dust Sensor's "No dust detected" shows only in the full HUD mode (gone in no hints, minimal and hidden); its signal line stays. (Decided alone: what the HUD shows by mode, the UI audit's proposal.)
