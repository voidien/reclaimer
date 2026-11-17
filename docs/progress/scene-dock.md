## 2026-11-17: `scene dock` stages a dock (`ap-scene-dock`)
The owner's approved item of the Helm's autopilot follow-ups (`n1116z-ap-scene-dock`, "Build it"), the reviewer's idea: `docs/debug-commands.md` had `scene station` and `scene ship` and nothing that stages a dock, so the in-game check of a dock was a dozen commands.

- **What it does.** `/void_reclaimer scene dock` builds a station named Test Dock (a core, a block between, and a Docking Clamp looking south with a redstone block over it) and the scene ship (Test Dock Ship, the one `scene ship` builds) 26 blocks south of the clamp with its bow to it, and moves you to a view from the side. With CC loaded a Computer beside the ship's Helm is switched on with `shell.run("dock")` as its startup (`compat/cc/DockSceneComputer`, named only when CC is loaded), so the ship flies in by the Helm's own `approachDock`; the move into the station restarts the computer and `dock` says where it is. Without CC, `debug sit` and `debug helm script <pos> command dock` do the same. Built once: building again goes back to it, docked or not; a Test Dock Ship with no Helm left is renamed and a new one is built.
- **How.** `TestScenes.Scene.DOCK` (last in the enum, so no scene's spot moves), `TestScenes.dock`, and `buildShip`, the body of the `ship` scene taken out so both build the same ship under their own name.
- **Tests.** GameTest `theDockSceneStandsAShipOffAFreePoweredClampAndBuildingItAgainMakesNoSecond` (aero suite, at the scene's own origin): built twice, one station and one ship, the clamp free, a redstone block on the station, the Helm's approach is that clamp, and with CC a Computer on the ship. `DebugCommandsListedTest` needs `dock` in `docs/debug-commands.md`, which it is.
- **Docs.** `docs/debug-commands.md` (the scene list and what `dock` stages).
- Not seen in a client: the test client is not run in the stretch. The first in-game look is `tools/client-test/quick.sh cmd "/void_reclaimer scene dock"` then a shot.

### Decisions pending (for the owner)
- **Whether the scene's computer docks the ship at once.** Default: yes (its startup is `dock`, as the real-computer dock test's), so the ship is already on its way when you arrive. The other way is a computer that waits for you to type `dock`; it is one line in `DockSceneComputer.STARTUP`.

### Ideas for the owner
- None.
