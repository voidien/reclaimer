## 2026-12-21: A full Greenhouse and a full Backup Core say they are full (`full-lines`)

Found by reading the code in the known-issues sweep.

- A Greenhouse whose oxygen tank is full stops. Its goggles and Jade said "Sunlight: 100% of full, 0 mB of oxygen a second", with no reason. They now say in gold "Stopped: its oxygen is full, pipe some out". One switched off in the settings said the same "0 mB" and now says "Switched off in the settings".
- A Backup Core with all three charges said "Sunlight towards the next: 0%", as if the sun did not reach it. It now says "Full: sunlight adds no more charges", and no line about a block shading it, since shade costs a full core nothing.
- When either works is as before.
- Docs: `docs/design/machines-and-materials.md`, "Greenhouse".
- Tests: `GreenhouseGameTests.aGreenhouseInTheSunTurnsWaterIntoOxygenForAPump` and `GogglesGameTests.theGogglesReadTheRelayAndTheBackupCore` read the lines in each state.
- A row on the Running page (decided alone, yours to undo): `n1221m-da-full-lines`.

Not seen in a client: the tests read each line; they show where these blocks' other goggle lines already do.
