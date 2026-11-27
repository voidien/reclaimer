## drone-full-owner: a full collector waits at its collect point when its owner has no room, and says so once (2026-11-26)

Replay finding 77 (row `n1126h-drone-follows-full-owner`, built on its recommended option under the stretch's brief "fix what the replay finds"; the row stays open for the owner to change it). A Helper Drone with a full tank flew to its owner every `helper.pause`, gave nothing when the owner's store was at its top, and so stayed on the owner for good: 290 blocks from its collect point in the replay, with nothing said.

- `HelperDrone.tickCollecting`: the owner counts as reachable only with room for some dust the tank holds (`roomFor`); a waiting collector flies back to its collect point; the owner is told once on the action bar (`message.void_reclaimer.helper.owner_full`), and again only after the drone has given or the store had room.
- Test: `HelperCollectGameTests.aFullCollectorWhoseOwnerHasNoRoomWaitsAtItsPointAndSaysSoOnce` (its own batch): the drone waits within 6 blocks of its point and over 12 from the owner, one line in 200 ticks, the store unchanged; the store emptied, the dust arrives. Three faults caught.

Known issues: not tested: the flight back to the point of a collector that set off and found the owner full on arrival (the test's drone never leaves its point).

CLIENT_LOOK

## Decisions pending (for the owner)
- Built without your answer, on the recommended option of row `n1126h-drone-follows-full-owner` (waits at its collect point, says so once). The row's other options: only the line, or leave it.
