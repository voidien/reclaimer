## Data: TFMG's Coal Coke burns in the Heater, its Cooling Fluid stands in for Coolant (2026-12-08, heater-coke-coolant)

- `#void_reclaimer:heater_fuel` gains TFMG's Coal Coke (optional entry): a piece burns as long as a piece of Carbon Flakes (`heater.fuelTicks`).
- A new fluid tag `#void_reclaimer:coolant` (`ModTags.COOLANT`): our Coolant Fluid and TFMG's Cooling Fluid (optional). The two spout steps that took Coolant (the Dyson Shell Truss Module's and the Quantum Receiver's sequenced assemblies) take the tag now, at the same 250 mB (`ModCreateRecipeProvider.spoutTag`, a `neoforge:tag` fluid ingredient).
- Both are IDEA-006's second routes (the owner's answers of 2026-12-07), never required.
- Tests: `TfmgRoutesGameTests` (a Heater under an asking Basin lights a piece of Coal Coke; each of the two recipes has one Coolant step and it takes TFMG's Cooling Fluid).
- Docs: `docs/design/extension-points.md` (the new tag, and the Heater fuel row), `docs/design/machines-and-materials.md` (the Heater and the truss steps). `docs/recipes.md` regenerated (the two steps name the tag, "Coolant").
- Not seen in a client: tags and recipe data, no screen changed.
- Faults caught (`tools/fault.py`, in the generated tags): `tfmg:coal_coke` misspelt in `heater_fuel` fails `aHeaterBurnsTfmgCoalCoke` ("TFMG's Coal Coke is not Heater fuel"); `tfmg:cooling_fluid` misspelt in the `coolant` fluid tag fails `theCoolantSpoutStepsTakeTfmgCoolingFluid` (the truss module's Coolant step).
- Known issues: none.
- Old wording: none.

## Decisions pending (for the owner)

- (n1208a-coke-burn-time) TFMG's Coal Coke burns as long as a piece of Carbon Flakes (`heater.fuelTicks`, 1,600 ticks), and a bucket of Cooling Fluid goes as far as one of Coolant (250 mB a spout step): the plan left these numbers to you; taken one for one, the safest default. A longer coke burn would need a per-item fuel time, which the Heater does not have.
