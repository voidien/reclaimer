## Ships: bay-ghost-box, the Repair Bay leaves a ghost whose block would land outside its box or in a block (2026-12-19, bay-ghost-box)

A fix of the known issue `bay-work-ghost-outside-box` (crash plan PR 8's review). The bay put a ghost back wherever its block landed in the world: a vessel that lost its nose, held snug in a bay, grew past the box when the nose came back, was dropped mid-work and could be left overlapping the frame or a block of the world.

- `station/BayWork.leftOut`: a ghost (its place in the plot empty) whose block's centre would land outside the bay's box (the frame's cells included), or in a world cell that is not loaded or holds a block (the frame's, or one built there), is left alone: never chosen as work, and not counted as left, so the bay is done without it. It stays a ghost, for a drone or the Swarm (outside a bay) or a later hold.
- `helper/RepairWork.count` and `left` take the ghosts to leave out; CC `getWork`'s `ghosts` leaves them out too (`docs/CC_PERIPHERALS.md`, the ROM help).
- `docs/design/ships-and-stations.md`: the bay-work item says so.
- No saved data, packet, event or config change.

Tests: GameTest `BayWorkGameTests.theBayLeavesGhostsOutsideItsBoxOrInABlock` (an arm of four platings, three broken: the one inside put back, the one with stone in its world cell and the one past the box left as ghosts, the bay done, two platings still in its chest).
Faults: 3 in `~/Projects/reclaimer-audit/solo-1218/bay-ghost-box/faults.txt` (the box check, the block check, the left count), caught.
Not seen in a client: no text or picture changes but the CC help line.

## Decisions pending (for the owner)

- (n1219a-q-bay-ghost-box) A Repair Bay leaves a ghost whose block would land outside its box or in a block of the world, and is done without it (the ghost stays for a drone, the Swarm or a later hold). Other ways: put such ghosts back anyway and let the vessel go first, or hold on and say `short` until the vessel is moved. Default taken: leave them (the known issue's own fix); a row on the Running page.
