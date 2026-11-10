## Mag Boots 4.2: the Mag Boots module (2026-11-10)
The owner's answer on "Stretch Calls 11-10b" (boots-module: build now with a placeholder dust price, unlocking at First Structure). A **Mag Boots** utility module gives a body without legs, a Drone included, what a Mech has built in: the thruster switch on X, and with its thrusters off its boots hold it to `#void_reclaimer:magnetic` blocks by the same rule (`Holds.bootsPull`).

- **The spec:** `ModuleStats.MagBoots(energy_factor)`, the sixteenth and last field the module codec's group can take, so no split was needed yet; the next spec needs one. `flight/BootModules` finds it (a working section, the cheapest counts); `ThrusterFlight.hasSwitch` is legs or the module, and `switchedOff`, the X key's server side and the boots' cost go through it.
- **The item:** `ModItems.MAG_BOOTS` (tier 1, mass 0.3), its tooltip line, the Replicator recipe at 40 metallic and 30 silicate dust, 60 ticks, from First Structure (**a placeholder price**), its description, the creative tab. The X key now reads "Toggle Thrusters (legs or Mag Boots)".
- **No state, so no CC readout:** the switch is the body's own `FlightSettings.thrustersOff`.
- **Placeholder art:** `textures/item/mag_boots.png` is a copy of the Landing Module's icon.
- Files (workflow rule 2's list, written here because the stretch was unattended): `api/body/ModuleStats`, `flight/BootModules`, `flight/ThrusterFlight`, `network/ToggleFlightSettingPayload`, `space/hold/Holds`, `registry/ModItems`, `registry/ModCreativeTabs`, `body/part/ModuleItem`, the lang and recipe providers and their generated files, `gametest/MagBootsGameTests`, `docs/design/` (`extension-points.md`, `ships-and-stations.md`, `ui.md`).
- Test: `MagBootsGameTests.aBootsModuleGivesADroneTheSwitchAndTheHold`: a bare Drone has no switch and is not held; with the module it is held to iron and pays; a stack carrying the spec with a factor of 4 pays four times; thrusters on or the module out lets go. Two faults caught: no switch from the module, and a cost that ignores the factor. The X key's server side (`ToggleFlightSettingPayload`) has no test of its own for the module.

## Known issues (the Mag Boots module)
- Not seen in the client: a Drone walking a hull deck on its boots, and how it drifts with its thrusters off and nothing under it (it moves by vanilla's rules there, as a Mech does).
- A body whose thrusters are off loses the switch, and so flies again, when its module comes out or its section breaks; putting the module back finds the thrusters still off.

## Decisions pending (for the owner)
- **The Mag Boots module's price.** Default taken: 40 metallic and 30 silicate dust, 60 ticks, at First Structure, mass 0.3, tier 1, the plain boots cost (factor 1). All placeholders: say the real numbers.
- **The Mag Boots module's icon** is the Landing Module's until art comes.

## Ideas for the owner
- **Split the module specs before the next one.** `ModuleStats` now fills all sixteen fields its codec can group. A `specs` sub-record (or a map by spec id, which would also let addons add their own specs) should come as its own small PR before any new module kind; the map form needs a careful look at saved stacks.
