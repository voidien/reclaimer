## The Control tab's drone rows and relay grids, looked at with JEI off; a drone row's place reads "9, 90, 0" (look-nojei-cp60-61)

2026-12-10, client wording and the looks left from `control-tab-drones` (CP 60) and `grid-relays` (CP 61), whose looks ran with JEI on.

## What was done
- Client look: `tools/client-test/look.sh --nojei control:drones control:relay_grids`, GUI scale 2 and 3, JEI off. Drones: the deck's three blocks, HELPER DRONES with the ferry working, the collector blocked, Alex's drone not loaded (dim) and "1 more not shown", then REMOTE; relay grids: the not-aboard line, "VIA RELAY: ORE BARGE 3/64" with three rows and "41 more not shown", "VIA RELAY: 1840, 96, -1215 0/64" with "Vessel not loaded", then REMOTE. No overlaps (`quick.sh gui`), nothing cut, the tab strip in place at both scales.
- The second look at CP 60's place wording: a drone's route named a place with no block as "9 90 0", while a relay grid's header writes "1840, 96, -1215". `screen.void_reclaimer.control.drone.at` is now "%s, %s, %s", so both read the same.
- Seen, not changed: at GUI scale 2 the first-hour hint card ("...along my view. Space and Left...") shows faintly through the Control tab's list behind the "1 more not shown" line, as the HUD draws under a screen; it is the same under every tab.

## Decisions pending (for the owner)
- (Decided alone: wording.) A drone row's place reads "9, 90, 0", as a relay grid's header does.

Not seen in a client: the comma wording itself (a lang change after the look); the rest above was seen.
