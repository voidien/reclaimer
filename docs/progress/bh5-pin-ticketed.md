## Black holes Phase 5: a ship that has had a chunk ticket keeps its remembered speeds pinned (2026-11-29)
- **What changed:** the owner's answer `n1129h-pin-ticketed` ("Also pin any ship once it had a ticket"). Until now only a station's remembered speeds were pinned, never evicted for room (n1129d-bh5-pin-speeds). A ship a lit Relay keeps loaded was safe while lit. But once the Relay went dark and the ship unloaded, its row could be evicted, and it then woke at Sable's 90% of its speed, which can sink an orbit.
  - Now `ShipTickets.hold` (a lit Relay, an Uplink Seat) marks the ship kept pinned for good (`ShipResume.keepPinned`, `ShipSpeeds.keepPinned`).
  - Seen unpinned later, its row stays pinned. Only a ship removed for good leaves (`forget`).
- **Saved data:** the row gains an optional `kept` (written only when true) in the existing level SavedData `void_reclaimer_ship_speeds`. An old save has none, so its rows behave as before. An older build ignores the key and drops it at its next save, so a world opened once in an older build loses its kept flags. `ships-and-stations.md` says so.
- **What counts as a ticket:** Sable's force-load ticket, `ShipTickets.hold`, from a lit Relay, or from an Uplink Seat while a player is linked from it or asks for a link (a refused link still pins, as the answer's letter has it). Our plain chunk tickets do not count. The flag goes by Sable's ship id: a ship rebuilt with a new id (across the portal, or by a reassembly) is not kept unless its ticket comes back. That choice is a row for the owner (`n1129k-kept-follows-ship`).
- **The answer's own note:** a row is now kept for every ship that ever had a ticket, until it is removed for good, as the owner chose. Rows are small, and the 4,096-row cap counts only the others.
- **Tests:**
  - `ShipSpeedsTest.aShipThatHadATicketStaysPinnedAfterItAndThroughASaveUntilRemovedForGood` (unit). It covers:
    - a ship given a ticket, before or after its first row;
    - seen again unpinned;
    - a save and load;
    - removed for good;
    - a save from before (not kept).
  - GameTest `RelayGameTests.aLitRelayHoldsItsShip` (main). Its ship is not pinned before its Relay lights, is pinned once it does, stays pinned after the Relay runs dark, and leaves pinned and remembered when the ship is removed for good.
  
  Results: `ShipSpeedsTest` 20 of 20; `RelayGameTests` 12 of 12.
- **Fault checks (`tools/fault.py`):** 5 of 5 caught, each by a readable failure:
  - a kept ship seen unpinned going back to the evictable rows;
  - `forget` leaving it kept;
  - `kept` not saved;
  - `keepPinned` not moving the row;
  - `ShipTickets.hold` not keeping it (the GameTest: "a ship its lit Relay holds does not have its speeds pinned").

- **Review (Opus reviewer, 2026-11-29, on a frozen commit):** no correctness bug. Checked sound:
  - old saves;
  - the level the ticket is held in;
  - the order on load;
  - threading;
  - the station pin combined with the kept flag;
  - memory.
  
  Taken:
  - the real removal path is now tested;
  - the javadocs and the design doc no longer say only stations are pinned;
  - the docs name what counts as a ticket, the id rule and the older-build drop.
  
  Its ideas:
  - a `debug speeds` readout of evictable, pinned and kept rows;
  - acting on pending removals when the level saves (row `n1129h-orphan-pins`, more pressing now: a ticketed ship removed after the last step before a save leaves a kept row);
  - keeping a kept ship kept across the portal and a reassembly (row `n1129k-kept-follows-ship`);
  - a warning that every `ShipTickets.hold` caller pins for good (said in the design doc);
  - `tools/ship.sh` refusing note placeholders.

## Decisions pending (for the owner)
- `n1129k-kept-follows-ship`: should a kept ship stay kept when it is rebuilt with a new id (across the Atmospheric Portal, or by a disassemble and reassemble)? Default taken: no, as built; it is kept again if its ticket comes back.
