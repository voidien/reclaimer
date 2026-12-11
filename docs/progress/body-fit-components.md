## Tests, CI & debug tools: body fit takes a module with components (2026-12-11, body-fit-components)

- `/void_reclaimer body fit <player> <module>` read the module as a bare item id, so a module whose meaning is a component could not be fitted by command: the Gravimeter carrying the Orbital Computer had to be fitted by hand in the Body tab before a look at the orbit panel. The module is now read as `/give` reads an item (`ItemArgument`), components and all: `body fit @s void_reclaimer:gravimeter[void_reclaimer:orbital_computer={}]`. A bare id works as before. `ModCommands.register` takes the command build context for it. `docs/debug-commands.md` says so.
- Tests: `BodyGameTests.theFitCommandPutsAModuleInANamedMount` gains the case (the Orbital Computer not fitted before, fitted after the command with the component).
- Seen to fail: `tools/fault.py`, 1 of 1 caught: the command taking the bare item and dropping its components ("a Gravimeter named with its upgrade's component was not fitted carrying it").
- Client look: (2026-12-11, `scene orbit hole aboard`, then `body fit @s void_reclaimer:gravimeter[void_reclaimer:orbital_computer={}]`) the command fitted the upgraded Gravimeter, and the ridden deck's orbit panel read "ORBITAL COMPUTER: VESSEL" with its speed, passes, lap, burn and point-of-no-return rows: the look owed for `orbit-ship`'s retitle.
- Known issues: the suggestions list the module ids only; the components are typed.

## Decisions pending (for the owner)
- n1211w-da-body-fit-components: `body fit` reads its module as `/give` does, so a module can be fitted carrying components (a debug aid; decided alone).
