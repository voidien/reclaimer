## Station Anchor A1, PR 2: the Station Anchor block
- **What:** `station/StationAnchorBlock` and `StationAnchorBlockEntity`, a second station heart (`StationHeart`, PR 1): the small starter station core of First Structure (the owner's answers of 2026-11-05 and 2026-11-06). Sneak-use assembles the blocks connected to it into a station, or sets the station down, through `StationAssembly`, as at a Station Core. A plain right-click says its name, whether it is assembled and the most blocks it takes. It is listed and marked on the HUD like any station, with its own Replicator speed nearby.
- **Config (placeholders):** `station.anchorMaxBlocks` 2,000 and `station.anchorReplicatorSpeed` 1.5.
- **Recipe:** Replicator at First Structure, `DustCost.of(30, 20, 10, 20)`, 60 s (the Station Core is `DustCost.of(80, 60, 40, 100)`, 120 s). Placeholder price.
- **CC:** `compat/cc/StationAnchorPeripheral` (getName, setName, isAssembled, assemble, disassemble, getMaxBlocks, getPosition), rows in `docs/CC_PERIPHERALS.md`.
- **Art:** placeholder textures `station_anchor_side/top/bottom`: the Station Core's with red and blue swapped, toward brass (`docs/art/ASSETS.md`).
- **Saved:** `station_id`, `owner`, `station_name` (no reserved key).
- **Not in this PR (A2):** holding the station exactly still on Forge Energy, the reserve that meets hits, the drift switch, the warnings, and the anchored and let-go events. A2 goes to the reviewer agent and gets the ship-layer fuzz.
- **Tests:** `StationAnchorGameTests.anAnchorIsAStationWithItsOwnReplicatorSpeed` and `anAnchorKeepsItsStationThroughASave` (main); `CCPeripheralGameTests.theStationAnchorIsAPeripheral` (main); `StationGameTests.aStationAnchorAssemblesItsPlatformUpToItsSize` (aero).
- **Fault checked (`tools/fault.py`), each caught:** the Anchor's speed back to 1.0 ("listed with speed 1.0"); `station_id` not saved ("the anchor did not come back from its save"); the Anchor sized as a Station Core ("4 blocks past a limit of 3: ASSEMBLED"); its peripheral left out of `CCCompat` ("CC offers no peripheral for the Station Anchor").

### Decisions pending (for the owner)
Defaults taken alone during the 2026-11-06 stretch; each is easy to change:
- **No chest on the Anchor.** The Station Core's 27-slot chest stays the Core's; the Anchor's screen will be its charge (A2).
- **Every station bonus counts at an Anchor:** Helper Drones charge near it and an Uplink Seat gets its station range and charge rate, as at a Core (they read the station list). Only the Replicator speed and the size differ.
- **The fastest station in range sets the Replicator's speed** when an Anchor and a Core are both near.
- **An unnamed Anchor's station is called "Outpost"** (a Core's is "Station"), so the two read apart on the HUD.
- **Plain right-click shows a status line**; only sneak-use assembles, as at a Core.
