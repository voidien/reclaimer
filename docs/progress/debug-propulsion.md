## `debug propulsion`: what a Helm took of Propulsion's thrusters (2026-11-16)

The owner's yes of 2026-11-16 (the briefing: "`debug helm` listing a Helm's taken Propulsion thrusters, plus a debug command that frees one"), the idea from the Helm-over-Propulsion work (i100). The Helm's list of taken thrusters (`HelmBlockEntity.propulsion`, saved as `propulsion_taken`) could be read only from its saved data, and only its length (`propulsionTaken()`) showed in the goggles' count. The Omen was told on 2026-11-16 and left it to the T14.

- **Command:** `/void_reclaimer debug propulsion [at <pos>]` lists each thruster on the list: its place in the level and from the Helm in the Helm's frame, whether it is there, gone or in a chunk that is not loaded, the mode and digital input it has now, and the mode and input the Helm will give back. The Helm is the one the player sits at, or the one `at <pos>` names. `debug propulsion [at <pos>] forget [<index>]` gives one (or all) back to its old mode and input and drops it from the list; one in an unloaded chunk or gone is only dropped.
- **Code:** `debug/PropulsionReadout` (the wording, pure), `PropulsionThrusters.rows` and `forget` (read the world, reuse `giveBack`), two public methods on `HelmBlockEntity` (`propulsionRows`, `forgetPropulsion`; in a vessel's plot that is going it only forgets, as `givePropulsionBack` does), the registration in `ModCommands`. The Helm's own flight code is not touched.
- **Tests:** `PropulsionReadoutTest` (the lines, the singular, the forget message); the aero GameTest `PropulsionHoldGameTests.theDebugPropulsionListsWhatAHelmTookAndForgetsIt` (a Helm whose list holds three thrusters, one standing there, one gone, one in an unloaded chunk: the command lists them, `forget 0` gives the standing one back to its old mode and input, `forget` drops the other two). Fault-checked with `tools/fault.py`: without the give-back in `forget`, without dropping the entry, and with a gone thruster read as standing, the test fails each time.
- **Docs:** `docs/debug-commands.md`.

## Known issues
- A Helm that is not flying gives its thrusters back every tick, so on a loaded vessel the list is empty at rest and shows only while it flies; the command is most use while a pilot is seated, or for an entry whose chunk is not loaded.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- The goggles' Propulsion count could say how many of those the Helm has taken (it counts every Propulsion thruster aboard now).
