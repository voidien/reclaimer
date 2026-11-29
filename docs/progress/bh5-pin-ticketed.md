## Black holes Phase 5: a ship that has had a chunk ticket keeps its remembered speeds pinned (2026-11-29)
- **What changed:** the owner's answer `n1129h-pin-ticketed` ("Also pin any ship once it had a ticket"). Until now only a station's remembered speeds were pinned, never evicted for room (n1129d-bh5-pin-speeds). A ship a lit Relay keeps loaded was safe while lit. But once the Relay went dark and the ship unloaded, its row could be evicted, and it then woke at Sable's 90% of its speed, which can sink an orbit.
  - Now `ShipTickets.hold` (a lit Relay, an Uplink Seat) marks the ship kept pinned for good (`ShipResume.keepPinned`, `ShipSpeeds.keepPinned`).
  - Seen unpinned later, its row stays pinned. Only a ship removed for good leaves (`forget`).
- **Saved data:** the row gains an optional `kept` (written only when true) in the existing level SavedData `void_reclaimer_ship_speeds`. An old save has none, so its rows behave as before; an older build ignores the key. `ships-and-stations.md` says so.
- **The answer's own note:** a row is now kept for every ship that ever had a ticket, until it is removed for good, as the owner chose. Rows are small, and the 4,096-row cap counts only the others.
- **Tests:**
  - `ShipSpeedsTest.aShipThatHadATicketStaysPinnedAfterItAndThroughASaveUntilRemovedForGood` (unit). It covers:
    - a ship given a ticket, before or after its first row;
    - seen again unpinned;
    - a save and load;
    - removed for good;
    - a save from before (not kept).
  - GameTest `RelayGameTests.aLitRelayHoldsItsShip` (main). Its ship is not pinned before its Relay lights, is pinned once it does, and stays pinned after the Relay runs dark.
  
  RESULTS_LINE
- **Fault checks (`tools/fault.py`):** FAULTS_LINE

## Decisions pending (for the owner)
- None. The rule is the owner's answer.
