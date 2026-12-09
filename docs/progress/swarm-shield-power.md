## Earth: the swarm's Forge Energy carries part of a pylon's stress (2026-12-09, swarm-shield-power)

- From the Dyson swarm plan (`swarm-shield-power`), with the owner's answer n1206f-swarm-shield-share ("up to a quarter").
- A Shield Pylon takes Forge Energy on any side (`PylonBlockEntity.swarmInput`, registered in `MachineSetup`), spent as it comes, never stored, at most a second's worth of `earth.pylonSwarmFe` between looks. Once a second the FE taken that second sets the share of `earth.pylonStress` the swarm carries (`shield/PylonSwarm`, pure): up to `earth.pylonSwarmShare` (0.25) at 256 FE a tick, a like part below. `calculateStressApplied` asks the rest, and a change updates the rotation network at once. The share is saved (`swarm_carried`).
- Goggles: "Swarm carries 25% of its stress (256 FE a tick)" while it carries any. CC: `getSwarmShare()`, `getSwarmEnergy()` (`docs/CC_PERIPHERALS.md`).
- Tests: `PylonSwarmTest` (3 unit tests); `ClimateShieldGameTests.theSwarmsEnergyCarriesAQuarterOfAPylonsStress`: through the capability a cable finds, a second's worth goes in and no more, the pylon then asks 384 of 512 SU per RPM, and 512 again once the energy stops.
- Docs: `docs/design/earth.md` (Climate Shield).
- Not seen in a client: one goggles line.
- Seen to fail (`tools/fault.py`): 7 of 7 faults caught (no look, the stress not lowered, the FE never cleared, four seconds taken, the capability not registered, the share past its most, a full need of 0).
- Known issues: none. The rotation network's update on a change (`updateStressFor`) is not reached by the GameTest, whose pylon has no network.

## Decisions pending
- n1209m-swarm-shield-fe: 256 FE a tick carries the whole quarter (config `earth.pylonSwarmFe`).
- n1209m-swarm-shield-any-fe: any Forge Energy counts, not only a Swarm Dish's.
- n1209m-swarm-shield-names: config `earth.pylonSwarmShare`, `earth.pylonSwarmFe`; CC `getSwarmShare()`, `getSwarmEnergy()`.
