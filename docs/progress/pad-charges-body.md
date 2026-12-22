## 2026-12-22: Body overhaul, a Charging Pad charges the body on it (`pad-charges-body`)
- A Charging Pad with power charges a body standing on it as well as helper drones: 6 energy a second, 10 FE for each energy (the owner's rates; `helper.padBodyCharge`, `helper.padBodyFePerEnergy`). A full pad of 6,000 FE holds 600 energy.
- A body counts as on the pad when its box is in the half block over the plate, so a body floating against it counts, and a pad aboard a vessel that lies on its side or upside down works.
- A parked Remote Shell on the pad is charged too, which was a small step: it keeps its energy as a body in use does. It comes out of low power at the same share. A wreck and the copy of a body at an Uplink Seat are not charged.
- The rules are the Helm's (`energy/BodyCharge`): the server gives it once a second, the pad makes up what sunlight does not give and does not add to it, a body charges from one block at a time, and the "+" stands on the energy cells.
- The pad's goggles, Jade and right-click say "Charging the body on it", or "No power to charge the body on it". Its tooltip, its Replicator text and its Ponder scene say it charges a body.
- Computers: `getBodiesCharging` on the Charging Pad.
- Tests: `BodyChargeTest`, `ChargingPadTextTest`, `PadBodyGameTests` (in a sealed box, and aboard a vessel hung upside down), `CCPeripheralGameTests.theChargingPadIsAPeripheral`.
- Known issues: none.

## Decisions pending (for the owner)
- (n1222y-q-pad-order) With little power, the bodies on a pad are charged before its drones. Default taken: the body first, since a player is standing there waiting for it.
- (n1222y-q-pad-parked) A parked Remote Shell left on a pad is charged at the same rate and price as a body in use. Default taken: yes.
- (n1222y-da-pad-lines) Decided alone: the pad says "Charging the body on it" or "No power to charge the body on it", and its tooltip and Ponder scene name the body too.
- (n1222y-q-pad-cc) The pad's new computer function is `getBodiesCharging`, the number of bodies it charged at its last look. Default taken: that name.
