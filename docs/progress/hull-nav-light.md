## 2026-12-24: a Nav Light (`hull-nav-light`)
The fourth step of the owner's "more building blocks for ships and stations".
- **Nav Light** (`hull/NavLightBlock`): a small dome on any face, a ship light like the Hull Lamp and Light Strip (Forge Energy, dye, redstone off, power shared with the lights it touches). A wrench makes it flash, one short flash every two seconds. The flash is in the texture alone, so a fleet of them costs no block or light update.
- **CC:** `isFlashing()` and `setFlashing(flashing)` on the ship light's peripheral; an error on the lights that can't flash.
- Tests: `HullDetailGameTests.aNavLightFlashesForAWrench`, `CCPeripheralGameTests.theShipLightIsAPeripheral`, `LightModelsTest`, `LightTintTest.aLitLensIsItsDyeAtFullBrightness`.
- A lit lens takes the colour its dye gives sign text (`LightTint.lens`): green dye itself is an olive, and the first look showed a lime starboard lamp.
- A wrench on one turned the readout on instead of the flash; it goes to the flash now (`NavLightBlock.useItemOn`). Faults (`tools/fault.py`): 6 of 6 caught.
Client look: seen in a test client, 2026-12-24: seven colours side by side on a wall, red and green tell apart, and one flashing beside steady ones. The light it throws and a computer setting the flash were not looked at.
