## 2026-12-22: Body overhaul, a Helm with power charges its pilot (`helm-charges-pilot`)
- A Helm with Forge Energy charges the body of whoever sits in it: 3 energy a second, 10 FE for each energy (the owner's rates; `ship.helmCharge`, `ship.helmChargeFePerEnergy`). A pilot under a closed hull used to run down to the reserve with full batteries around them.
- The Helm took no Forge Energy before. The smallest way that fits the code: it takes it as every ship block does, from any side (a cable, a Hull Battery or a Wired Hull Plate touching it), into a small saved buffer (`ship/HelmPower`, `ship.helmFeBuffer` 1,000 FE, 33 seconds of charging). Nothing can be drawn out, and flying uses none of it: a Helm with no power flies as before. A Helm from an older save loads empty.
- Sunlight and the Helm do not add up: the Helm makes up what the sun does not give, to its rate, and pays only for that. In deep space's open sun (about 1 a second for a plain body) it gives about 2; a sun of 3 or more is left alone.
- The server gives the energy, once a second (`energy/BodyCharge`). A body charges from one block at a time.
- The pilot sees a small "+" on the energy cell that fills next, while it charges. The Helm's goggles say "Charging its pilot", or "No power to charge a pilot".
- Computers: `getEnergy`, `getEnergyCapacity` and `getPilotCharge` on the Helm.
- Tests: `BodyChargeTest`, `EnergyBarLayerTest`, `HelmPowerGameTests` (under a hull aboard a vessel, and in the open sun), `CCPeripheralGameTests.theHelmIsAPeripheral`.
- Seen to fail: five unit faults and five GameTest faults with `tools/fault.py`, all caught.
- Client look: a Drone at the Helm of a small vessel under a roof, a Hull Battery beside it, went from 51 to 60 energy in three seconds, with the "+" on the cell that fills next.
- Not seen in a client: the Helm's two goggles lines (the look aimed past the block).
- Left: the goggles read "No power to charge a pilot" for every empty Helm, also when the config makes that untrue: with `ship.helmChargeFePerEnergy` at 0 it charges for free, with `ship.helmCharge` at 0 it charges nobody.
- Left: the Helm now stores Forge Energy, so an unpinned Holo Projector on the "device" readout can pick it. In an older save, a projector with a Helm to its north and a Hull Battery to its east now shows the Helm's 1,000 FE; pinning the battery puts it back.
- Known issues: `helm-charges-pilot` (the goggles line).

## Decisions pending (for the owner)
- (n1222y-q-helm-buffer) A Helm holds 1,000 FE of its own for charging, 33 seconds of it, and keeps it in the save. Default taken: a small buffer, as every ship block has.
- (n1222y-q-charge-sun) A Helm makes up what sunlight does not give, to its own rate, and does not add to it. Default taken: no adding.
- (n1222y-da-charge-mark) Decided alone: while a block charges the body, a small "+" stands on the energy cell that fills next, and the Helm's goggles say "Charging its pilot" or "No power to charge a pilot".
- (n1222y-q-helm-cc) The Helm's new computer functions are `getEnergy`, `getEnergyCapacity` and `getPilotCharge` (energy a second at its last look). Default taken: those three names.
