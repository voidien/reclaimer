## G4, part one: the Artificial Mass block (2026-11-11)
- `station/ArtificialMassBlock` and its block entity: on Forge Energy (a base of 5 FE a tick plus up to 40 more by the mass set, a 20,000 FE buffer; config `massFeBase`, `massFePerMass`, `massFeBuffer`), lit while it runs, switched off by redstone. Its mass, 0 to 1, is set by a computer (`ArtificialMassPeripheral`: `getMass`, `setMass`, `getPulledMass`, `isOnline`, `isPowered` and the energy reads). A right-click and Create's goggles read it out.
- Printed in the Replicator after Starship for dust (120, 40, 20, 40) and 1 Dense Core: a placeholder price, by the owner's "dust and 1 Dense Core, like the generator".
- Nothing pulls on it yet: that is part two (`pulledMass` is what it will read). Its screen is part three; until then only a computer changes the mass, and a new block is at full mass.
- Placeholder textures: `block/artificial_mass.png`, `block/artificial_mass_lit.png` (the generator's side, darkened and brightened).
- Tests: `CCPeripheralGameTests.theArtificialMassIsAPeripheral`, `MassRulesTest`. Faults caught: redstone ignored, mass while dark, power not by the mass set.

## Decisions pending (for the owner)
- **The mass block's power numbers:** 5 FE a tick always, plus 40 at full mass (a Gravity Generator of radius 16 uses 31). All three are config.
- **Its price:** 120 metallic, 40, 20, 40 dust and 1 Dense Core, 2 minutes, after Starship: the generator's price with more metal.
