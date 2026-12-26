## 2026-12-25: room air, PR 1: what closes a room, and doors that tell (`room-air-seal`)
Nothing changes in play. The first of six PRs of "Room air and real greenhouses" (approved by the owner on 2026-12-25, `n1225z-air-go`).
- **Tags** `#void_reclaimer:airtight` and `#void_reclaimer:never_airtight`: a pack or addon says which blocks close a room whatever their shape. Never wins over airtight and over our doors; airtight wins over the shape. The first holds only the dome's glass, which `AirlockRoom` named in code before; the second is empty.
- **`DoorMovedEvent`:** told on the server once each time a door or hatch of ours opens, shuts or goes partway, in the world or aboard a vessel, with all its blocks and how far open it was and goes. It can't be cancelled.
- **`#c:carbon_dioxide`:** holds `tfmg:carbon_dioxide` when TFMG is there. Nothing reads it yet.
- These are the parked atmosphere addon's hooks 1 (the tags) and 2 (doors that tell). Hook 1's interface, which faces of a block seal, is not built: the event says how open a door is.
- **What one look costs:** MEASURED
- Tests: unit `DoorGroupsTest.aDoorThatSettlesMovesOnlyIfABlockOfItDoes`; GameTests `RoomSealGameTests` (4); bench `aLookForAClosedRoomBench`. RESULTS
Not seen in a client: nothing visible changed.

## Decisions pending (for the owner)
- (n1225-seal-event-partway) **Does a door that goes from half open to wider tell addons too?** Every change of how far open it is / only from shut to open and back. Taken: every change, with how far, as the atmosphere addon asks for.
- (n1225-seal-never-doors) **Can a pack say that one of our own doors never closes a room?** Yes, `never_airtight` wins over everything / no, our doors always do. Taken: yes; no door of ours is in the tag.
