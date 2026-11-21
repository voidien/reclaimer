## Docking: nearer and slower (2026-11-21, `dock-numbers`)
The owner's change on the Running page (row `n1120b-dock-numbers`, "Nearer and slower (2 blocks, 1 a second)").
- `link.dockReach` 3 to 2 blocks, box to box, and `link.dockMostSpeed` 2 to 1 block a second against the frame (`Config`). The key, the right-click and the server's check all read them (`link/Docks`).
- A world's `void_reclaimer-common.toml` written before keeps 3 and 2, and the log now says so as the game loads (`ConfigStale`, both added with their old defaults).
- Tests: `DockingGameTests` (7 of 7). Its frames now park 2 blocks off, centre to centre (a Drone's box and a Mech's were 2.5 apart at 3); the key test's farther Mech sits at 2.4, still in reach, and its Drone frame at 2, so it is refused for its chassis, not its distance. `aDockIsRefusedUnlessEveryRuleHolds` adds a Mech 2.5 blocks off box to box (`FRAME_TOO_FAR`) and one going 1.5 blocks a second (`SPEEDS_DIFFER`). Faults: `dockReach` back to 3 and `dockMostSpeed` back to 2 were each caught by those two lines.
- Not flown in a client: a dock at 2 blocks and under 1 block a second.

Two follow-ups from the reviewer of Colossus PR 3a (`colossus-boxes`) are closed, nothing built:
- **`BodyBoxes.kind` is not cached.** It stops at the first socket with boxes, and it runs a few times a tick for each body. A cache keyed by chassis would have to be cleared on every datapack reload, and that costs more than it saves.
- **A crash breaks blocks for a walker with extra boxes, flying or not, as before for every big body.** Only the client's thruster flight reports a crash (`ThrusterFlight.crashed`, `ClientFlightController.reportCrash`), so a walking Colossus never sends one. A server check on flight would guard only against a modified client, which a singleplayer mod does not guard against anywhere else.
