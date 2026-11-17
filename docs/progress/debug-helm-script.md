## 2026-11-17: `debug helm script`, a stand-in computer that flies a Helm from chat (`n1116z-ap-debug-helm-script`)
The owner answered the Running page's row `n1116z-ap-debug-helm-script` "Build it", with the note "Build this before any more CC integration", so it comes first of the autopilot rows. Before this, nothing in `docs/debug-commands.md` flew a Helm with no player: `debug helm at <pos>` only reads one a computer flies.

- **The command (`/void_reclaimer debug helm script <pos> ...`, `debug/HelmStandIn`, `ModCommands`):** the stand-in computer does one thing at the Helm that stands at `<pos>` (named as `debug helm at` names it), then the Helm's own readout (`flyerLines`: who flies it, the script's holds and axes, the dead man's switch's ticks left) is printed.
  - `axes <surge> <sway> <heave> <roll> <pitch> <yaw>`: a computer's `setInput`, any number held to -1 to 1; the stand-in takes the Helm in place of any other script.
  - `dampener on|off` and `rcslock on|off`: the script's own switches, touching no axis.
  - `loss hold|coast`: the Helm's own setting for a lost script (`setOnScriptLoss`).
  - `lose`: the stand-in is cut off as a computer is when it is shut down: the Helm finds it gone within a second (its own check, not a shortcut) and drops its input, then holds or coasts as set. The next command makes a new stand-in.
  - `clear`: lets go of the Helm, as `clearInput` does; false (and a message) when the stand-in is not the Helm's script.
  - `command face <x> <y> <z>`, `command facevelocity`, `command hold [<x> <y> <z>]`, `command match`, `command dock`, `command clear`: the autopilot commands (`faceDirection`, `faceVelocity`, `holdPosition`, `matchVelocity`, `approachDock`, `clearAutopilot`), each saying if it was taken or why not.
- **The seam:** `HelmBlockEntity.Computer` is a two-method interface with no CC in it, so the stand-in is a small class that is always attached until cut off. The steering, the thrusters, the supplies, the speed cap, the dead man's switch (`helmScriptTimeout`: give `axes` again, or the stand-in is lost) and the loss all work as for a computer, because they are the same code.
- **The idea's wording:** the approved idea says `debug helm command <name>`; the commands live under `debug helm script <pos> command <name>` so every stand-in action names its Helm the same way.
- **Tests:** `AeronauticsGameTests.aDebugStandInFliesTheHelmAndIsLostLikeAComputer` (half of surge opens the stern engine about half way and the Helm names the stand-in; its switches touch no axis; `faceDirection` is taken, read back by `getAutopilot` and ended by `command clear` with the Helm kept; cut off under `coast` the Helm drops it within 25 ticks and the engine goes quiet; a new command is a new stand-in, and under `hold` a loss holds the vessel; `clear` answers true then false). `DebugCommandsListedTest` holds the listing.
- **Client look:** none needed; no screen or player text, a chat command.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
