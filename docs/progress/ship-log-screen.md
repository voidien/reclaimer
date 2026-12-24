## 2026-12-24: a ship's log to read and write, and its name in others' contacts (`ship-log-screen`)
- Sneak-use a Helm to open its vessel's log: number, name, blocks flown, jumps, crashes, the day it was built, and a switch for its transponder. A plain use still takes the seat.
- With the transponder on, every player's Mk II contacts call the vessel by its name; off, or unnamed, it is "Vessel". A label of your own still comes first.
- For computers: the Helm's `isTransponderOn()` and `setTransponder(on)`. Network version 25: both players need the same pack.
- Tests: `VesselLogGameTests`, `VesselLogScreenTest`, `FarContactsTest`, `VesselRegisterTest`.
- To look: `/vrphoto screen vessel_log`.
- Not seen in a client: looked at with the Registry Plate, the next change.
