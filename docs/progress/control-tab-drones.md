## Control Panel PR 60: the Control tab's helper drones (2026-12-10, `control-tab-drones`)
The drones CP 59 sends (`network/GridDronesPayload`, after each rows answer) now show in the Control tab: a HELPER DRONES header after the grid's sections and before REMOTE, counted against the payload's cap (256), one row a drone in the server's order (loaded ones first), and the usual cut line ("N more not shown") when the cap cut some. Each row is the Helper Drone icon and one line: who, route and mark, "Helper Drone, Ore In to Barrel: Working". Who: "Helper Drone" for the player's own (or an unowned one), "Alex's drone" for a LAN guest's. Route: its start (source, else mine point, collect point, repair or watch pad) "to" its destination, or the one end it has, each named as the grid's row there names it (the player's name for it, else the block's), else the block the client sees there, else its coordinates. Mark: the word its mark says over it (`hud.void_reclaimer.helper.mark.*`), the far list's "not loaded" for one not loaded (dim), an unknown word spaced out. Under the mouse: the words whole when cut, and its place ("At x, y, z in Deep Space", for one not loaded its last). Drone rows are shown, not picked: a click does nothing, and the pick and the scroll keep following block rows only. Off a grid, or on one with no drone linked, there is no section. The client handler (`VoidReclaimerClient`) hands the payload to an open tab only, as the rows' does; `ControlScreen.drones`. `/vrphoto screen control drones` shows a made-up deck with three drones and one cut.

The status words (the grid-drones review's N2) are read as a contract in `ControlLayout.droneStatus`: `not_loaded`, else a `HelperStatus` name in lower case.

**Where the plan differed from the code:** the plan put the drones in `ControlScreen` alone; the lines are built in `ControlLayout` (pure, tested) and the client handler in `VoidReclaimerClient`. The plan's three keys are used, plus two: `screen.void_reclaimer.control.drone.line` ("%s, %s: %s", who, route, mark) and `screen.void_reclaimer.control.drone.at` ("%s, %s, %s", a link's block not known to the client). The drone's "owner" from the payload is a name, so "your own" is told by the player's name.

Tests: `ControlLayoutTest` (unit): `theDronesStandBetweenTheGridAndRemoteInTheServersOrderWithTheirCutLine` (place, order, header count, cut line; no section with no drones or off a grid; a drone line never picked), `aDronesRowSaysWhoseItIsItsRouteAndItsMark` (own, unowned and guest's; route both ends, one end, none; marks, not loaded, an unknown word).

Fault checks (`tools/fault.py`, 6 of 6 caught): drones after REMOTE; a guest's drone named as one's own; the route's ends swapped; `not_loaded` read as a mark; the cut line dropped; the section listed with no drones.

CLIENT_LOOK_LINE

## Decisions pending (for the owner)
- The drone row's wording: "Helper Drone, Ore In to Barrel: Working" (who, route, mark), "Alex's drone" for a guest's, a link's block named as its grid row names it (kind: wording, decided alone).
- Drone rows are shown and not picked: no detail pane, the place under the mouse (kind: screen layout, decided alone; a pickable drone row with its links and signal could follow).
- No HELPER DRONES header on a grid with no drone linked (kind: screen layout, decided alone).
- A route's start is the first of source, mine point, collect point, repair pad, watch pad (kind: wording, decided alone).
- Not in the row: the drone's next stop's reach, its signal and its distance, which the payload carries (kind: screen layout, decided alone; room in a 20 px row).
