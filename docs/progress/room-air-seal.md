## 2026-12-25: room air, PR 1: what closes a room, and doors that tell (`room-air-seal`)
Nothing changes in play. The first of six PRs of "Room air and real greenhouses" (approved by the owner on 2026-12-25, `n1225z-air-go`).
- **Tags** `#void_reclaimer:airtight` and `#void_reclaimer:never_airtight`: a pack or addon says which blocks close a room whatever their shape. Never wins over airtight and over our doors; airtight wins over the shape. The first holds only the dome's glass, which `AirlockRoom` named in code before; the second is empty.
- **`DoorMovedEvent`:** told on the server once each time a door or hatch of ours opens, shuts or goes partway, in the world or aboard a vessel, with all its blocks and how far open it was and goes. It can't be cancelled.
- **`#c:carbon_dioxide`:** holds `tfmg:carbon_dioxide` when TFMG is there. Nothing reads it yet.
- These are the parked atmosphere addon's hooks 1 (the tags) and 2 (doors that tell). Hook 1's interface, which faces of a block seal, is not built: the event says how open a door is.
- **What one look costs:** `AirlockRoom.around`, once warm: 0.06 ms for a room of 200 blocks, 1.09 ms for one of 4,096, 0.44 ms for open space to the cap (means of 200). Over 2 ms were only the bench's very first look (3.35 ms, 200 blocks, the game cold) and the worst of the 200 at 4,096 blocks (5.90 ms, cause not looked for). Nothing was optimised.
- Tests: unit `DoorGroupsTest.aDoorThatSettlesMovesOnlyIfABlockOfItDoes`; GameTests `RoomSealGameTests` (5); bench `aLookForAClosedRoomBench`. Seen to fail: 14 of 14 game faults and the unit one. `tools/verify.sh` passes (2026-12-25), the airlock tests as they were.
- **Found by the tests:** a door worked by redstone changes its second half only after the first half's own update, so it tells from `HullDoorBlock.onPlace`, when both halves agree, and not from the methods that open it.
- **Fixed after the review:** a listener that shut a Hull or Pressure Door again inside the event left it half open, its halves chasing each other to the update limit. A half now follows the other as it stands (`HullDoorBlock.updateShape`), not as it stood when it sent the update (`aDoorShutAgainByItsListenerIsWhole`).
Not seen in a client: nothing visible changed.

## Decisions pending (for the owner)
- (n1225-seal-event-partway) **Does a door that goes from half open to wider tell addons too?** Every change of how far open it is / only from shut to open and back. Taken: every change, with how far, as the atmosphere addon asks for.
- (n1225-seal-never-doors) **Can a pack say that one of our own doors never closes a room?** Yes, `never_airtight` wins over everything / no, our doors always do. Taken: yes; no door of ours is in the tag.
