## Gravity Generator G1: negative strength (2026-11-10)
Held bodies plan, Track G1 (the owner's order on "Stretch Calls 11-10b": G1, then G2, then spin gravity). A Gravity Generator's strength now runs from -1 to 1. A negative field pushes: away from the face it stands on in plane mode, away from its middle in point mode. Its "down" turns with it, so a body the field holds stands on the far surface (a plane field's frame is the opposite face). Power is charged by the strength's magnitude. Only a computer sets the strength, as before (`setStrength`); the readout and the goggles show the sign ("strength -50%").

- `GravityField.strength` (-1 to 1), `pullOnly` (a rock's own field never pushes: `NaturalGravity`), `fePerTick` by magnitude, `pull` with a negative strength; `Holds.pulls` turns a pushing plane field's up; the peripheral's and `docs/CC_PERIPHERALS.md`'s words; `docs/design/world-and-dust.md`.
- Saved data: the same `strength` number, now read as -1 to 1. Old saves hold 0 to 1 and read the same.
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/GravityField`, `space/NaturalGravity`, `space/hold/Holds`, `station/GravityGeneratorBlockEntity`, `compat/cc/GravityGeneratorPeripheral`, `GravityFieldTest`, `GravityGameTests`, the two docs.
- Tests: `GravityFieldTest` (the range, the cost, a push where a pull would be, nothing behind a plane or outside the sphere); `GravityGameTests.aNegativePointFieldPushesItemsOut`, `aNegativePlaneFieldLiftsThingsAndHoldsBodiesToTheFarSide` (an item lifted, a Mech held with up DOWN and back to UP at +1), and `aGravityGeneratorKeepsItsSettings` now keeps -1 as the lowest.
- Faults caught, three of three: `Holds.pulls` without the turned up, `fePerTick` without the magnitude, `pull` refusing a strength under zero.

## Known issues (negative gravity)
- Not seen in the client: a body walking a ceiling under a pushing floor field, and the debug gravity overlay's arrows for it.
- With holding off (`gravity.holdBodies` false) a pushing field only pushes; nothing stands under it, since no push is within 30 degrees of world-down unless the generator hangs from a ceiling.

## Ideas for the owner
- **A way to set strength by hand.** Strength, and now its sign, is still set only by a computer. A wrench with a sneak-scroll (Create's value box) on the generator would let a player without CC make a repulsor or a soft field.
