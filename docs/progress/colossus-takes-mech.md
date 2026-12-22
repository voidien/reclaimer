## 2026-12-22: The Mech rides in the Colossus as its core (`colossus-takes-mech`)
- The Colossus takes a docked Mech, as the Mech takes a Drone and the Frigate, Shuttle and Titan take a Mech: one line of data, `docks` on the `colossus` chassis (`BuiltinBodies`). The right-click and Y dock and undock it, and when the Colossus is lost the Mech gets out alive and leaves a wreck (the escape pod). The code was the modular body's already and is not changed.
- The core rule is the one every pair has: the Mech's core must run the Colossus's parts, so it needs a Core Mk III. The Mech Core Kit's Mk II is refused with "my core can't run that frame's parts".
- A Mech with a Drone docked in it is refused, as the Frigate, Shuttle and Titan refuse it: "a frame takes one docked body, and this one is already part of a dock". The Mech keeps its Drone. A Drone alone docks into a Mech only.
- Tests: `ChassisDocksTest`, `ColossusChassisTest`; `ColossusDockGameTests` (the round trip by right-click with what each carries, the three refusals and their words, the escape), and the restart pair `aMechAndItsColossiOutliveACrash` (an escape and a dock on disk only in the player file).
- Seen to fail: six faults, all caught: the Colossus taking a Drone in place of a Mech (all three `ColossusDockGameTests`), a Mech with a Drone in it let in, the lost Colossus left a shell and not a wreck, the dock not saved in the player file (the restart pair), and in `BuiltinBodies` the wrong dock and no dock (`ChassisDocksTest`, `ColossusChassisTest`).
- Known issues: none.
- Not seen in a client: no words or drawing changed; the Mech aboard is hidden, as a docked body always is, and the Assembly view's marker and the boot line take the names of whatever is docked.
- Left: chains (a Drone in a Mech in a Colossus) stay refused, row n1120a-dock-chains.

## Decisions pending (for the owner)
- (n1222y-q-colossus-dock-core) A Mech needs a Core Mk III to ride in a Colossus, the rule every dock pair has. Default taken: the same rule, so the Mk II Mech is refused.
- (n1222y-q-colossus-dock-mass) A basic Mech aboard a basic Colossus weighs 12.7 on a mass budget of 12, so the two fly about 5% over it, a little slower and thirstier, and a half turn takes about 4.7 s where the Colossus alone takes 3. Default taken: no number changed. The other choices: a budget of 13 or 14 for the Colossus, or less of a docked body's mass counted (in every pair).
