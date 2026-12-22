## 2026-12-22: Body overhaul, a Charging Pad charges the body on it (`pad-charges-body`)
- A Charging Pad with power charges a body standing on it as well as helper drones: 6 energy a second, 10 FE for each energy (the owner's rates; `helper.padBodyCharge`, `helper.padBodyFePerEnergy`). A full pad of 6,000 FE holds 600 energy.
- A body counts as on the pad when its box is in the half block over the plate, so a body floating against it counts, and a pad aboard a vessel that lies on its side or upside down works.
- A parked Remote Shell on the pad is charged too, which was a small step: it keeps its energy as a body in use does. It comes out of low power at the same share. A shell nobody has linked into yet is read in what its own core holds (a Mech 250, not the 100 every body starts with), so it is charged too. A wreck and the copy of a body at an Uplink Seat are not charged.
- The rules are the Helm's (`energy/BodyCharge`): the server gives it once a second, the pad makes up what sunlight does not give and does not add to it, a body charges from one block at a time, and the "+" stands on the energy cells.
- The pad's goggles, Jade and right-click say "Charging the body on it", or "No power to charge the body on it". Its tooltip, its Replicator text and its Ponder scene say it charges a body.
- Computers: `getBodiesCharging` on the Charging Pad.
- Tests: `BodyChargeTest`, `ChargingPadTextTest`, `PadBodyGameTests` (in a sealed box, aboard a vessel hung upside down, and a new Mech shell), `CCPeripheralGameTests.theChargingPadIsAPeripheral`.
- Seen to fail: three unit faults and six GameTest faults with `tools/fault.py`, all caught.
- Client look: a Drone on a powered pad under a roof went from 63 to 86 energy in four seconds, with the "+" on the cell that fills next; a right-click read "Charging the body on it", and on a pad with no power "No power to charge the body on it".
- Not seen in a client: the pad's goggles lines, its new Ponder line and a parked body on it.
- Left: two pads under one big body: the one that charged it first keeps it even when it is down to a trickle, so the full pad beside it gives nothing (`BodyCharge.Now.open`).
- Left: a parked shell with a Range Module that leaves low power on a pad relays again only from its owner's next save or link try: the owner's shell list is not told.
- Known issues: `pad-charges-body` (the trickle), `pad-charges-body-2` (the relay).

## Decisions pending (for the owner)
- (n1222y-q-pad-order) With little power, the bodies on a pad are charged before its drones. Default taken: the body first, since a player is standing there waiting for it.
- (n1222y-q-pad-parked) A parked Remote Shell left on a pad is charged at the same rate and price as a body in use. Default taken: yes.
- (n1222y-da-pad-lines) Decided alone: the pad says "Charging the body on it" or "No power to charge the body on it", and its tooltip and Ponder scene name the body too.
- (n1222y-q-pad-cc) The pad's new computer function is `getBodiesCharging`, the number of bodies it charged at its last look. Default taken: that name.
