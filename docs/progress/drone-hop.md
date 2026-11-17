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

  A main body in the link that can't be read refuses such a hop (`HOME_UNREADABLE`), as it would refuse the wake.
- A failure partway through (an addon's listener throwing as the new body goes on) undoes it all: the put-back drone is taken out of the world again, the player stays where they were in the drone body with its stack, and the link and list are as before.
- `ShellLinkEvent.Hopped` fires for these hops with the drone's id.
- `LinkState.Link.withShell` now takes the new body's main-body tag and its drone tag.
- `LinkHopGameTests.linkedAtASeat` is now package-private, so the new tests use the same scene.
- GameTests (`DroneHopGameTests`):
  - `aHopToADroneAndOnPutsEachBodyBackAsWhatItWas`: shell, then drone (by the list), then shell again, then a wake. It checks the slot 0 stack both ways, the drone back at its number with its outbox and row, a second stack going into the main body and home, and the events.
  - `aHopToAnotherOnesDroneIsRefusedAndAFailedHopFromADroneIsUndone`.
  - The restart pair `aHopFromADroneOutlivesACrash` (in `build.yml`): link to a drone from a seat, hop to a shell, then a crash. After it: one drone, at the link's number, with its stack; the shell's old copy gone; the wake works.
- `aDroneIsNumberedAmongTheShellsButNotOfferedAfterADeath` now expects the hop picker to offer the drone.
- Not seen in a client: nothing a player sees changes beyond the hop picker's drone rows, which use the shell row's layout ("Drone 2, 64 blocks"); PR 4 gives them their icon.
