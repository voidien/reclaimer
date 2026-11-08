## The Solar Tracker Mk II (the owner's answer, 2026-11-08)
- `solar_tracker_mk2` (`machine/SolarTrackerMk2BlockEntity`, a subclass of the first tracker with its own numbers) turns at 32 RPM and gives up to 2,048 SU, by the same light rule: enough for one alternator at 32 RPM. Config: `solarTrackerMk2Rpm` and `solarTrackerMk2Stress`, with the `solarTracker` toggle covering both tiers.
- Fabricator: a Solar Tracker, a High-Output Solar Sail and 4 andesite alloy, with 40 Metallic, 60 Silicate and 20 Carbon (placeholder price). The sail is made from three Starship items, so the Mk II follows Starship. `docs/progression.md` counts the Solar Sail as used.
- CC: the Solar Tracker peripheral serves both tiers. Tests: `SolarTrackerGameTests.aMk2TrackerTurnsFasterWithMoreStress`, and `CCPeripheralGameTests.theSolarTrackerIsAPeripheral` now checks the Mk II too.
- Faults caught: the Mk II using the first tracker's stress, and its speed.
- **Placeholders:** `block/solar_tracker_mk2_side.png` and `_end.png`, tinted from the Receiver's. No Ponder scene (listed in `docs/ponder-catalog.md`). Not looked at in a client.
