## CC track item 2: the plan for ship control at the Helm (2026-11-11, docs only)

`docs/design/ships-and-stations.md`, item 2 of the CC: Tweaked track, gained "The plan", as item 1 had before its code: where a script's input enters `HelmBlockEntity.serverTick`, the analog `PilotAxes`, the Helm's new Lua functions, what happens when a pilot sits or the script's computer is lost, the pilot-override events, the autopilot as "a speed to hold and a way to face", nine small PRs (A to I) and their tests. No code.

## Decisions pending (for the owner)

- **A script that stops while its computer stays on (CC item 2).** Default taken in the plan: its last input stands, as a computer's redstone output does, with no time limit. The other way: a dead man's switch, so input lapses unless the script calls `setInput` again every few seconds. Changing it later is one check in the Helm's tick.
- **When a pilot takes the seat (CC item 2).** Default taken: the script's six axes are set to zero, and the script sets them again after `vr_pilot_left`. The other way: the old input is kept and flies the ship again the moment the pilot gets up.
- **A script's RCS lock (CC item 2).** Default taken: always on, with no `setRcsLock`, since the owner's answer names the six axes and the dampener. The other way: one more function.
- **`faceVelocity()` (CC item 2).** One command more than the four the owner named (face a direction, hold position, match velocity, approach a dock); it is `Prograde` with no new maths. Default taken: it is in the plan, in PR F, and is dropped on a no.

## Ideas for the owner

- **A script-loss switch on the Helm's own screen** (hold or coast), beside the parking hold: the plan sets it from Lua only, so a player with no computer at hand cannot see or change it except on the goggles line. Client work for the UI plan.
