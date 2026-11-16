## 2026-11-16: the Helm's readout shows Create Propulsion's fuel and energy
A known issue of i100 (`i100-helm-takes`): the Helm flies Propulsion's thrusters, but its readout's fuel and energy counted only ours. `HelmBlockEntity.look` now adds what each Propulsion thruster it flies holds (`PropulsionThrusters.held`): a liquid one's fuel in mB (a Thruster, a Liquid Vector Thruster) and an ion one's energy in FE, its multiblock's whole charge through the controller. Propulsion's `getFuelAmountMb` gives an ion thruster's energy (javap of 1.1.5, MIT), so an ion one is read as energy, not fuel. A solid fuel thruster's fuel (items) and a computer's thruster are left out.

- **Test:** `aHelmFliesPropulsionThrustersAndGivesThemBack` (aero): the stern thruster (which W leaves shut) is now an ion one, given 2,000 FE (of its 4,000); while the pilot flies, the readout's energy must be above 0 and its capacity the ion thruster's. Fault-checked: without the Propulsion branch in `look` it fails ("readout showed 0 of 0 FE").

## Decisions pending (for the owner)
- `n1116h-propulsion-solid-fuel`: should the Helm's readout count a Propulsion solid fuel thruster's fuel (items, so a second "fuel" unit beside mB)? Default: left out, as built; the HUD's fuel is mB of liquid.
