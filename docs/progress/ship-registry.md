## 2026-12-24: vessels have a number, a name and a log (`ship-registry`)
- A vessel with a Helm gets a registry number (VR-0412) and, with no name of its own, one from a word list no other vessel has (`vessel_name_words`, a datapack registry). One from before the register keeps having no name until it is given one (the owner, 2026-12-24).
- Its log counts blocks flown, jumps, crashes and the day it was built. The Helm carries the number, so a dock, a portal, a set-down and a restart keep it all.
- For computers: the Helm's `getRegistryNumber()`, `setVesselName(name)` and `getLogbook()`. To look: `debug vessels`.
- Tests: `VesselRegisterTest`, `ShipRegistryGameTests`, a restart pair, and the portal test reads the number on the far side.
- Not seen in a client: the screen and the plate come in the next two changes, with a look at all three.
