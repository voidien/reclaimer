## 2026-12-23: a locked room in three hand-drawn wrecks (`template-locked-room`)
- The survey ship, the ore freighter and the lots ship each have a shut room behind their aft bulkhead (the owner's Build it on n1222z-idea-template-locked-room): a two-block Sealed Door, a Relic Locker with one roll of the crawlspace's cache, as the generated rooms have. Waking the wreck opens it, and nobody is held in.
- Every wreck of the three has its room, and it is shut: the damage leaves the walls round it. The rest of the ship is damaged as before.
- Each ship is three blocks longer (18, 24 and 28).
- For packs: a template with a Sealed Door has a locked room of its own, and a locker or chest saved in a template with a loot table keeps it. Until now the design's loot went over it.
- Known limit: one of these wrecks that was only half made when this version came in gets its other half from the new drawing, so its hull can have a step at the chunk's edge.
- Tests: `LockedRoomGameTests.aDrawnLockedRoomIsShutInEveryWreck` (60 wrecks of each), `aDrawnLockedRoomHoldsItsOwnCache`, `aDrawnDoorWithNoRoomKeepsNoWall`.
- Seen to fail: `tools/fault.py`, 4 of 4 caught.
- Client look: the three ships placed whole, from four sides and above: longer by the room, shut, with the door aft. The room itself was not looked into from inside.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-template-rooms: which drawn wrecks have a room, and what lies in it. Default: the three crewed ships, one each, with the cache the generated rooms have. Recommended: keep it.
