## A Charging Pad for dark bases: done
- `charging_pad`: a half block that charges Helper Drones nearby on Forge Energy, for a base the sun can't reach. It costs a fraction of a Station Core and reaches 8 blocks, against the Core's 32. It pays 10 FE a tick for each drone it charges, so an idle pad costs nothing, and two pads in reach of one drone charge it once. A pad on a moving station works, since the pad looks for the drones. Right-click reads it, and it has a CC peripheral.
- **Placeholders:** `block/charging_pad_top.png`, `block/charging_pad_side.png`, listed in `docs/art/ASSETS.md`.
- **Prices are placeholders:** 45 dust and 30 s at the Expansion milestone, with the Helper Drone.
- **Seen in a client:** the half block and its art, and the right-click line. Not seen: a real drone charging at one in a client; the GameTest covers that.
- **Tests:** `aChargingPadChargesADroneAndPaysForIt`, `theChargingPadIsAPeripheral`, four faults caught, each by its own line.
