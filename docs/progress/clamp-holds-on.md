## 2026-12-22: a docked ship's own Docking Clamp keeps its hold (`clamp-holds-on`)
- Found while reading the clamp: a freighter with a shuttle on its own Docking Clamp docks to a station. From then on the shuttle could not be let go any more, by the station or by the freighter after it left. It stayed welded on for good.
- Why: a clamp knows its ship by where that ship's blocks lie. As the freighter's blocks moved into the station, its clamp still named the old places. Now every clamp aboard is told where its ship's blocks went, on docking and on letting go.
- The other order was broken too, found by the tests of `links-through-dock`: a shuttle that docks to the freighter's clamp while the freighter is docked itself stayed behind on the station when the freighter was let go, welded to it. It leaves with the freighter now, held by the freighter's clamp as before.
- A clamp of an older save can still name cells that were given to another ship since, and letting go would have torn blocks out of that ship. It takes only blocks of the ship it is part of now, and forgets the other cells at its next look, or before its ship moves (review).
- The shuttle let go by the freighter while that is docked: the station's clamp forgets the shuttle's cells at once. Before, a block built there within the next second left with the freighter (review).
- Tests: `DockChainGameTests`, five (new rig `DockRig`: station, freighter and shuttle in a row).
- Tests pass, and 7 of 7 faults on purpose were caught.
- Not seen in a client: nothing new to look at.
- Known issues: `dock-chain-piston-load` (new). A ship saved in this state before stays welded: its clamp no longer says which blocks were the shuttle's.
