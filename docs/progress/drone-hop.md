## 2026-11-17: drone takeover 2c, part 2: the hop to and from a drone
The hop from a seat at a station (`Links.hop`) now goes to your helper drones as well as to shells, and from a drone body on to anything. With this, all of drone takeover's server side is built; PR 4, the client, is left.
- **A hop to a drone** comes from the hop picker, which now lists your drones (`Signal.hopRows`), or by id through `ShellReach`, which loads the drone's chunks as it does a shell's. The drone is taken as a link takes it (`Links.link(player, HelperDrone)`, 2b):
  - its whole tag goes into the link, without its stack (that is in slot 0);
  - its row and the link take a new number;
  - it leaves the world, and the player wears its body where it stood.
  It is refused with "not yours" for someone else's drone, and with "not a shell" for an old copy or a drone carrying a stack that can't be read.
- **A hop from a drone body** puts the drone back where its body was, as a wake does (`DroneBodies.back`):
  - its stack comes from slot 0 and its battery from the energy left;
  - its outbox holds the drone's tag, at the link's number, and its row stays a drone's;
  - anything else the body held goes into the main body in the link as pending items, in the same player-file save. So it comes home with the next wake, and nothing is held twice.

  A main body in the link that can't be read refuses any hop out of a drone body (`HOME_UNREADABLE`), as it refuses the wake, before the `ShellLinkEvent.Pre` listeners are asked or anything changes.
- A failure partway through (an addon's listener throwing as the new body goes on) undoes it all: the put-back drone is taken out of the world again, the player stays where they were in the drone body with its stack, and the link and list are as before.
- `ShellLinkEvent.Hopped` fires for these hops with the drone's id.
- `LinkState.Link.withShell` now takes the new body's main-body tag and its drone tag.
- `LinkHopGameTests.linkedAtASeat` is now package-private, so the new tests use the same scene.
- GameTests (`DroneHopGameTests`):
  - `aHopToADroneAndOnPutsEachBodyBackAsWhatItWas`: shell, then drone (by the list), then shell again, then a wake. It checks the slot 0 stack both ways, the drone back at its number with its outbox and row, a second stack going into the main body and home, and the events.
  - `aHopToAnotherOnesDroneIsRefusedAndAFailedHopFromADroneIsUndone`: the link and list after the failure equal those before, the drone's row included.
  - `aHopFromADroneWithAnUnreadableMainBodyIsRefused`: `HOME_UNREADABLE`, nothing changed, both stacks still in the drone body, nothing reported; mended, the hop goes and the second stack goes into the main body.
  - The restart pair `aHopFromADroneOutlivesACrash` (in `build.yml`): link to a drone from a seat, hop to a shell with a second stack in the drone body, then a crash. After it: the second stack in the main body in the link and none in the shell; one drone, at the link's number, with its stack (waited for, not a fixed wait); the shell's old copy gone; the wake brings the second stack home once.
- `aDroneIsNumberedAmongTheShellsButNotOfferedAfterADeath` now expects the hop picker to offer the drone.
- Checks: 55 of 55 filtered GameTests (`DroneHop,DroneRows,LinkHop,DroneTakeover,UplinkSeat,LinkSwap`) and the restart pair passed, after the review's changes. Faults, 7 of 7 caught (`tools/fault.py`): the drone left out of the hop's outbox; the drone body's other stacks not added to the main body; the put-back drone not taken out again when the hop fails; `ShellReach` linking to a drone instead of hopping; the drone's row turned into a shell's; the rollback putting the list back before taking the drone out (its row lost); no refusal for a main body that can't be read.
- Also: `LinkState.KnownShell`'s and `ShellLinkEvent.Hopped`'s docs, and `link hop` in `docs/debug-commands.md`, say drones now.
- **Reviewer** (`.claude/agents/reviewer.md`, save order): no high findings; it traced the save order, a crash at each point, the rollback and the items, and found no loss or double. Taken: a test for `HOME_UNREADABLE`; the restart pair crossing the second stack's way into the main body; the failure test checking the whole list; the main body read before the `Pre` listeners are asked; a wait in place of the fixed 60 ticks after the restart; the three stale docs. Not taken: writing the second stack into the main body's raw tag without reading the rest (a main body read only loosely would lose the same at the wake, which reads it the same way).
- Not seen in a client: nothing a player sees changes beyond the hop picker's drone rows, which use the shell row's layout ("Drone 2, 64 blocks"); PR 4 gives them their icon.

## Ideas for the owner
- (n1117h-census-counts-link) **`link census` should count what the link holds**: the main body in the link and its pending items, a drone's tag in the link or an outbox (its stack), and the outbox bodies. Today a hop out of a drone body looks as if its second stack were lost, though it waits in the main body in the link; counted, every hop, wake and crash would show no change. The link package is where most item bugs have been found. (From the reviewer.)
- (n1117h-break-home-debug) **A debug pair `link break-home <player>` / `link mend-home <player>`** to damage and mend the main body in the link, so the `HOME_UNREADABLE` refusals (wake, hop, a Titan's rejoin) can be checked in the game; each test builds a damaged tag by hand today. (From the reviewer.)
- (n1117h-stuck-drone-body) **A player can be stuck in a drone body**: with a main body in the link that can't be read, they can neither wake nor hop out of the drone body, and its locked slots keep them from dropping what it holds. It needs a broken save to happen. Ways out: let the drone body's other things ride into the next body's pending when the hop is to a shell, or open the locked slots while the main body can't be read. (From the reviewer.)
- (n1117h-hop-event-drone) **`ShellLinkEvent.Hopped` and `Started` could say whether a body is a drone** (`leftWasDrone()`, `isDrone()`), so an addon need not read the player's link to tell. (From the reviewer.)
