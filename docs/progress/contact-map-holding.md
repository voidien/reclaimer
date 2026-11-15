## A station holding a docked vessel is green on a real contact map (2026-11-15, tests only)
- Closes the known issue of "The Holo Projector shows a Vessel Sensor's contacts" (2026-11-14): "Nothing tests that a vessel holding others is marked green on a real map: that needs a docked pair in the test. `HoloContactMapTest` checks the colour and the drawing order; the line that reads `docked` in `HoloProjectorBlockEntity.contactPicture` is not covered."
- `StationGameTests.aContactMapMarksAStationHoldingAVesselInItsOwnShade` (aero suite, X 122,800): the docked pair of `aVesselSensorFlagsAStationWithAVesselDocked` (a two-stone visitor slid up to a station's clamp and docked by hand), with a Holo Projector on a contact map and a charged Vessel Sensor 64 blocks west, four pixels from the station, so the projector's own mark, drawn last, does not cover it. A fresh picture at each step: before docking the station and the visitor are each the plain (gold) shade at their height; docked, the station is the holding (green) shade; let go, it is plain again.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold), both in `HoloProjectorBlockEntity.contactPicture`: a contact never drawn as holding ("with the vessel docked the map showed the station as plain"), and holding read the wrong way round ("before docking the map showed holding; visitor holding").
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
