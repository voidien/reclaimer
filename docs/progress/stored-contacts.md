## 2026-12-23: the HUD Link Mk II marks sleeping vessels where they were last seen (`stored-contacts`)
- The owner's answer to `n1223d-q-sensor-loaded-only`: with a powered Vessel Sensor aboard, the Mk II also marks vessels the game has put away, as "Vessel, last seen 400 b" where they stand. Before, a parked ship 400 blocks ahead showed nothing.
- They come from the list that gives a ship its speeds back when it loads (`ShipSpeeds`), which now also keeps how long a ship is and whether it is a loose rock. Old saves load: a ship put away before this has no size until it is seen again.
- Loaded vessels go first among the 64 sent. No chunk is loaded. A computer's scan still lists loaded vessels only.
- Networking: `SensorContactsPayload` says whether a vessel is last seen; the protocol is 24.
- Tests: `ShipSpeedsTest` (4 new), `SensorContactsTest`, `FarContactsTest`, `ShipResumeGameTests.aParkedShipIsRememberedUnloaded` (over a restart), `SensorContactsGameTests.aVesselPutAwayIsSentAsLastSeenWhereItWas`.
- Reviewer: nothing that must be fixed; two small points are the known issue `stored-contacts`.
- Client look: aboard a deck with a charged Vessel Sensor, a ship put away 315 blocks ahead was marked "Vessel, last seen 315 b", between loaded ones with their closing speed, and Ctrl+T took it as the target.
