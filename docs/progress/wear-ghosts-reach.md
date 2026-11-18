## 2026-11-18: the Swarm puts back every ghost in reach, two a use (block wear PR 6d)
This is the owner's answer to `n1118b-refill-which`: "every ghost in reach, two a click, as printing does". It replaces 6c's aimed click.
- `SwarmRefill.use`: a plain use of the Swarm puts back ghosts within `nanite.printReach` (16) of the eyes, with nothing to aim.
  - Reach is measured in each vessel's own frame, as the vessel lay in the tick that put the eyes nearest the ghost (click rewind, `GhostPrint.eyesFor`), as printing measures a Monolith's ghost.
  - It puts back up to `nanite.printCells` (2) a use, the nearest first. It goes round again in the same use while one it just filled holds the next, so a hole hanging on another fills once that one is back, even when it is nearer.
  - Each ghost is paid and placed as in 6c.
  - Put nothing back, it says why once, for the nearest ghost: the block it needs, the body in the way, or refused. When every ghost in reach hangs on others further off, it says "Nothing left to print from here". It then builds nothing else and does not cool down.
  - With no ghost in reach, the Swarm does what it did before.
- The vessels are found from the ghosts' own list (`Ghosts.places`, new, and `anyPlace`), as `GhostSync` finds them. Sable's box query (`getAllIntersecting`) found no vessel right after it was assembled, in the GameTest.
- `ToolModules.NANITE_SWARM`, in order:
  1. a Monolith ghost or a schematic in reach is printed;
  2. a use aimed at a worn block mends it;
  3. ghosts in reach are put back;
  4. otherwise it builds.
- Client: `GhostAim` now only says whether a drawn ghost, its place empty, is within the Swarm's reach (`anyInReach`). `ClientNaniteController` treats that as printing:
  - the click goes to the Swarm, on a block too, unless the block has a use of its own (`GhostPrint.clickPrints`);
  - no white outline is drawn then, as with printing.

  6c's aimed target and its face sent as the click are gone.
- GameTest `BlockWearGameTests.theSwarmPutsTwoGhostsInReachBackAUse` replaces 6c's test. A vessel is a wall of hull plating five wide and two high, with upside-down stairs; nothing is aimed at except for the mend.
  - The stairs come back from the offhand first, for 1 energy, and the Swarm cools down.
  - Three broken in the top row: two come back on one use and the third on the next, from the pack.
  - A use aimed at a failing hull beside a ghost mends it, and the ghost waits.
  - With none carried, nothing is placed and the Swarm does not cool down. Nothing is placed with the body in the place, or from 18 blocks off (the reach is 16).
  - A ghost hanging in front of another, nearer the eyes, fills in the same use once the one behind is back.
  - A place in the world is no ghost.
- Checks:
  - The block wear, nanite and click rewind GameTests (22) and fastTest pass.
  - Faults 6 of 7 caught, the one missed retested:
    - caught: the use never refills; no limit of two; no second round (the nearer hanging ghost stays); the mend not first; no body check;
    - missed at first: the exact reach check. From 30 blocks off the rough pre-filter (reach + 4) already ruled the ghost out. The out-of-reach step moved to 18 blocks off, and that fault was then caught.
  - Seen in the headless client with Sodium: the 6c test vessel with its stairs and two hull plating worn past failing. Looking up into open space with nothing aimed at, one right-click put back two of the three and the next the last, the stairs from the offhand.
- Docs: `docs/design/plans.md` (6d), `docs/design/replicator-and-tools.md` (the Swarm). 6c's note records the answers to its three rows.

## Decisions pending (for the owner)
- **A use aimed at a worn block mends it, even with ghosts in reach** (Running row `n1118b-refill-mend-first`). Aiming at a worn block says what you want, and printing has no mend to weigh against. The other way puts the ghosts back first, always, and a worn block is mended only once none is left in reach.
