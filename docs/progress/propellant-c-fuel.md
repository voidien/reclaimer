## Data: Nebulite Propellant in c:fuel, after checking what TFMG does with it (2026-12-09, propellant-c-fuel)

- The create plan's `propellant-c-fuel` (the owner's answer n1207b-propellant-fuel: "c:fuel, after checking what it does in TFMG"). The check, first (TFMG's jar, read only, `javap` and its data): `c:fuel` is TFMG's `TFMGFluidTags.FUEL` (common namespace), read only by the tanks of the Gas Lamp and the Flarestack, which take nothing else. TFMG's engines never read it: an engine fuel is a `FuelType` (a fluid tag, speed, efficiency, stress), built in `BaseFuelTypes` and loaded from the data folder `tfmg_engine_fuels`; the Firebox reads `tfmg:firebox_fuel`, the Blast Stove `tfmg:blast_stove_fuel`, the flamethrower its own registry.
- So `ModFluidTagsProvider` puts Nebulite Propellant's source fluid in `c:fuel`: a Gas Lamp burns it and a Flarestack can flare it off, as any other mod that reads `c:fuel` may. No burn numbers go with the tag. An engine fuel entry would need the owner's numbers: a row (below), not built.
- Tests: `MaterialsGameTests.aGasLampBurnsNebulitePropellant` (the propellant is in `c:fuel`; a placed TFMG Gas Lamp refuses water and takes propellant into its tank).
- Seen to fail: 1/1 GameTest fault: Nebulite Propellant taken out of the generated `c:fuel` tag (lava in its place), caught as "Nebulite Propellant is not in c:fuel".
- Docs: `docs/design/ships-and-stations.md` (after the TFMG fuels in the thruster data map).
- Not seen in a client: a Gas Lamp lit by propellant (a pipe into a placed lamp).
- Known issues: none.

## Decisions pending (for the owner)

- (n1208k-propellant-engine-fuel) Numbers: should TFMG's engines run on Nebulite Propellant, through a `tfmg_engine_fuels` entry, and with what speed, efficiency and stress (TFMG's own fuels carry these three)? Default: no engine entry until the numbers are given; only `c:fuel`.
