## 2026-12-21: A Vessel Sensor shows its power (`sensor-says-power`)

Found by reading the code in the known-issues sweep.

- A Vessel Sensor runs on Forge Energy, a little per scan, and showed nothing of it: no goggle line, and Jade had no line on what a scan takes. A player whose program was refused, or whose Holo Projector showed no contacts, could learn why only from the program's error.
- Engineer's Goggles now show what it holds and "A scan takes 200 FE" (the setting's own number), or in gold "Too little power: a scan takes 200 FE". Jade shows the scan line under its own energy bar.
- It has a ticker now, only for this: once a second it sends the client what it holds, and only when that has changed.
- What a scan takes, and when one is refused, are as before.
- Docs: `docs/design/ships-and-stations.md`, the vessel sensor.
- Test: `CCVesselSensorGameTests.aVesselSensorNeedsPowerForEachScan` reads both lines and what a client is sent.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-sensor-says-power`.

Not seen in a client: the test reads both lines; they show where every other block's goggle lines do.
