## 2026-12-24: the Registry Plate: a ship's name and number on its hull (`hull-lettering`)
- A thin plate for a hull's side, with the vessel's name and its number in lit letters, read from up to 192 blocks away. Plates side by side, or in rows of one width, are one plate, and the name grows with it. A use opens the ship's log.
- On a station it shows the station's name; docked, its own vessel's. A vessel with a plate and no Helm is registered too.
- Replicator: 4 for 3 metallic and 1 spectral dust and a hull plate, at First Structure; or a brass sheet and a hull plate in a crafting grid. Drafts for the owner.
- For computers: the Helm's six identity functions, on the plate.
- Art made in code (`tools/art/plates/make_plates.py`).
- Tests: `PlateLayoutTest`, `RegistryPlateGameTests`, `CCPeripheralGameTests.theRegistryPlateIsAPeripheral`.
- Seen to fail (`tools/fault.py`): 10 faults, the joining, the turning, the saved name and number, a docked and a station plate, the layout and the recipe among them.
- Client look: a hull with a row of plates, a block of six, a single one and a pair round the corner (`identity-near`, `-side`, `-far` at 50 blocks, `-very-far` at 120), the log opened from a plate, and the log screen with the widest name and numbers at GUI scale 2 and 3; its lower box is now as wide as the name box. The Mk II contacts of a drone 39 blocks off call a new ship by the name it was given (`identity2-contacts`).
- From the review of the whole stack: a plate or Helm docked to another vessel keeps its own number and name, a vessel put away with its chunks keeps its number from a copy, a player cannot name a vessel as we name rocks, a sneaking click opens the Helm's log in flight too, a plate left behind by a ship that went stops joining on it, and a click with a plate in hand puts it beside the one clicked. 9 more faults seen to fail. Left: the known issues `vessel-clamp-broken-while-docked` and `vessel-register-only-grows`.
