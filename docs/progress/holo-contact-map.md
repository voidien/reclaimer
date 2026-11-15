## The Holo Projector shows a Vessel Sensor's contacts (2026-11-14)
- CC track item 10 (n1113v, the owner's answer of 2026-11-14 "the Vessel Sensor later gets a Holo Projector contact display"): a Holo Projector's map can show what a Vessel Sensor sees. It is the `map` mode with the subject `contacts`, as the relay map is `network`: CC `setContactMap()` or `setMode("map", "contacts")`, and `/void_reclaimer holo <pos> contacts`. The goggles say "Showing: the vessels a Vessel Sensor sees", and the pinned block when there is one.
- The server draws the picture in `display/HoloContactMap` (pure, `HoloContactMapTest`) from `station/VesselContacts` (the refactor before this), so it needs no CC. The sensor's reach is blue, each vessel a gold cross, a vessel holding others at its Docking Clamps a green cross (drawn last, so never hidden), the projector a white cross in the middle. The map is just wide enough for the whole reach, wherever the sensor stands (`vesselSensorRange` plus the sensor's offset, times 1.1, at least 24 blocks to the edge).
- The sensor is the block the projector is pinned to if that is a Vessel Sensor (nothing if it is not, as a pinned readout), else the nearest within `holo.sourceRange` (8).
- Each picture (on choosing it and every `mapRefreshTicks`, 100) takes one scan's energy from the sensor (`vesselSensorFePerScan`, 200, so 2 FE/t). Without it the reach is grey and no vessel is drawn. With no sensor, only the projector's mark.
- On a ship the marks are in the ship's own axes, so the picture, which turns with the ship, points where each vessel really is. Off a ship the client still adds every ship it knows as a gold dot, as on any map off a ship; those inside the reach fall on the server's crosses.
- GameTest `HoloGameTests.theContactMapShowsTheVesselsTheSensorSees` (batch `contact_map`): no sensor, unpowered, powered (one scan's energy taken), pinned to air, and aboard a deck turned 90°. `CCPeripheralGameTests.theHoloProjectorIsAPeripheral` checks `setContactMap` is a Lua function and `setMode("map", "contacts")`.
- Faults, 6 of 6 caught: vessels drawn in world axes aboard a ship, a picture that takes no energy, a pin ignored for the nearest sensor, and `setMode("map", "contacts")` showing the relay map (the GameTests); vessels drawn while unpowered and a vessel holding others drawn gold (`HoloContactMapTest`; the GameTest cannot see the first, as the block entity hands the picture no vessels when unpowered).

## Known issues
- Nothing tests that a vessel holding others is marked green on a real map: that needs a docked pair in the test. `HoloContactMapTest` checks the colour and the drawing order; the line that reads `docked` in `HoloProjectorBlockEntity.contactPicture` is not covered.
- The relay map (`network`) on a ship is still drawn in world axes while it turns with the ship, so on a turned ship it points the wrong way. The contact map's fix (draw in the ship's axes) would suit it too; not done here (one change per PR).

## Decisions pending (for the owner)
- **A subject of the map mode, not a mode of its own.** Default: `map` with subject `contacts`, beside `network`; CC `setContactMap()`. Undo: a new `contacts` mode id.
- **Which sensor it reads.** Default: the pinned block if it is a Vessel Sensor, else the nearest within `holo.sourceRange` (8 blocks), as a readout chooses.
- **How far the map reaches.** Default: the sensor's whole reach plus a tenth, at least 24 blocks to the edge; it does not zoom out to vessels beyond the reach (it shows none).
- **Colours.** Default: reach blue, vessel gold (as the client's ship dots), a vessel holding others green, the projector white, the unpowered reach grey.
- **Energy.** Default: one scan's energy a picture, from the sensor's own buffer, 2 FE/t at the default config; nothing taken from the projector.
- **Unpowered and with no sensor.** Default: unpowered, the reach grey and no vessel; no sensor, the projector's mark alone, at the default reach's width.
- **On a ship, the ship's axes (heading up).** Default: yes, so the picture points the right way as the ship turns; off a ship, north is up as on every map.
- **No height.** Default: a vessel far above or below is drawn where it is across, with no mark for height; the map is 64 pixels and has no room for labels.
