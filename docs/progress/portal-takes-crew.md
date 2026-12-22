## 2026-12-22: Parked bodies and Helper Drones cross the Atmospheric Portal with their ship (`portal-takes-crew`)
- The owner's answer to row n1221k-q-portal-shells-drones ("Take them along"): a shell or a Helper Drone aboard a ship that goes through the Atmospheric Portal goes with it, both ways, to its spot on the deck, turned with the hull (`earth/PortalRiders`, `earth/Relaid`). Who is aboard is a jump's rule, but a drone counts up to 2.5 blocks off the hull, as far as it hovers from the chest it works on: by a jump's 1 block a drone at the hull's highest chest was left behind.
- Each is there exactly once whatever crashes (`link/Crossings`): its owner's crash-safe copy first, with the next link number, then the old one ends, then the new one is made. A put-back shell's crash-safe copy now follows it as a drone's does (`Links.moved`).
- A drone's links to the ship's chests name the new ship's. With a link left in the other dimension it does no work, keeps its spot over the deck wherever the ship flies (saved with it, `HelperDrone.Ride`), is marked "Its links are elsewhere" (`HelperStatus.LINKS_AWAY`, CC status word `links_away`), and works again once its ship has brought it back. A Station Core aboard does not count it as working. Before this a drone sent through the portal alone looked for its links at the same numbers in the wrong dimension.
- The portal's panes leave a drone to the ship it goes with; a main body left aboard through its own Uplink crosses with the ship too.
- Stays behind, with one chat line for the crew and the owners: a body too big for the way down, and one whose owner is not in the game.
- Tests: `PortalRiderGameTests` (there and back, who stays, a loose hull, the pane, the Uplink body, the copy that follows, a crash pair in CI's aeronautics job), `RelaidTest`, `HelperLinksTest`, `ShipLinkTest`; each but the crash pair seen to fail with `tools/fault.py`.
- Not run yet: the crash pair `ridersThroughThePortalOutliveACrash` on the final code (it passed once, before the drone's saved spot was added) and its two faults.
- A rider feels no G-force as its hull is turned to its true lie after a crossing: far out on a big ship lying askew, on a server busy enough to turn it late, that one-tick move read as a crash and could break a drone or kill a shell (`GForceMeter.carried`).
- Not seen in a client: the crossing itself; no screen changed, only a mark's words and a chat line.
- Known issues: `portal-leaves-shells-drones` fixed; new `portal-leaves-wrecks-items`, `portal-crossing-crash-ship-back`, `portal-drone-away-loses-ship` and `guest-outbox-two-copies` (LAN only).

## Decisions pending (for the owner)
- (n1221r-q-portal-rest-aboard) wrecks, crates, loose items and mobs on the deck still stay behind; a jump takes them. Taken: leave them, as your answer named parked bodies and drones.
- (n1221r-q-portal-owner-away) a parked body or drone whose owner is not in the game stays behind, as its record can't be moved safely. Taken: it stays, and the crew is told.
- (n1221r-q-portal-links-away) a drone with a link left in the other dimension crosses with the ship and stays at its spot over the deck, doing no work, until the ship has brought it back. Taken over leaving it behind, because everything aboard goes along.
- (n1221r-q-portal-cc-word) the CC `getDrones` status has a new word, `links_away`, for that drone.
- (n1222z-q-drone-ride-saved) that drone's save has a new optional tag, `ride` (the ship and the spot over its deck), so it is still aboard after a reload. An older version ignores it.
- (n1222z-q-drone-aboard-reach) a drone is aboard for the portal within 2.5 blocks of the hull (its hover height plus `helper.reach`); a jump still takes one within 1 block only.
- (n1222z-q-drone-ride-no-charge) while its links are away it does not fly off to charge, or its ship could leave without it. Sunlight and a Charging Pad or Station Core in reach still charge it.
