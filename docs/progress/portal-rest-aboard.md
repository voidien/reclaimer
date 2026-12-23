## 2026-12-22: Wrecks, crates, items and animals cross the Atmospheric Portal with their ship (`portal-rest-aboard`)
- The owner's answer to row n1221r-q-portal-rest-aboard: what is loose on deck goes through the portal with the ship, both ways, as a jump takes it (`earth/PortalRiders`): wrecks, crates, items, animals, carts and boats with what they hold and who rides them. An animal on a lead stays on it if it is tied to a fence of the ship's or its holder came too.
- Each is there exactly once whatever crashes. A wreck whose owner is in the game goes by its owner's file, as a parked body does (`link/Crossings`), and its death marker follows. The rest are nobody's, so a list saved with the overworld keeps each one's crossing number, place and whole tag (`earth/PortalLoads`, `PortalLedger`), written to the disk in the tick of the crossing: an old copy in an old save is dropped as it loads, and one that never reached the disk is made again.
- Stays behind, now counted in the chat line: a wreck whose owner is not in the game, an animal in a seat of the ship's, and what may not change dimension. The line says "things aboard" instead of "parked bodies or Helper Drones".
- The portal's panes leave a loose thing to the ship it goes with, as they do a drone.
- A crate that came by railgun is not brought again after a crash: its flight leaves both levels' lists, on the disk too, as the crate goes. The flight is saved as still on its way on purpose, so writing the levels alone would not do.
- A row goes at the second save of both levels, as an outbox's; a thing the far side refuses is on the disk all the same and tried again.
- A thing that ended on the far side is off the list at once, with no settling time: kept, a picked-up item would come back beside the one in the player's saved file. So one taken into a chest by a hopper is lost if a crash comes after a player's save and before the chest's.
- A crate that goes leaves deep space's crate list at once and is on Earth's from its first tick.
- Tests: `PortalLedgerTest`, `PortalRiderGameTests` (`looseThingsAboardCrossOnceWithAllTheyHold`, `aThingTheFarSideRefusesIsNotLost`, `aLeadTiedToTheShipsFenceHoldsThroughThePortal`, and who stays), and a crash pair in CI's aeronautics job, `looseThingsThroughThePortalOutliveACrash`.
- Seen to fail: every fault on purpose was caught. One got through at first, as a boat takes up an animal beside it by itself; a chicken on the chest cart proves the ride now. The crash pair passes.
- Not seen in a client: the crossing itself; no screen changed, only two chat lines.
- Known issues: `portal-leaves-wrecks-items` fixed. `portal-crossing-crash-ship-back` now holds for these things too: after a crash the ship may be back in the level it left while they are on the far side.
- Left: a crossing with loose things waits for the overworld's saved data to be written (a short pause); not measured.

Decisions pending (for the owner):
- (n1222k-q-portal-loads-file) **A new list in the save.** Default taken: `void_reclaimer_portal_loads.dat`, saved with the overworld, and one number in the data of each thing that crossed. An older version ignores both.
- (n1222k-q-portal-animals-near) **Animals near a landed ship.** Default taken: the jump's rule, so an animal or item within 1 block of the ship's box goes along, a wild one on Earth too.
- (n1222k-q-portal-wreck-owner-away) **A wreck whose owner is not in the game.** Default taken: it stays, and the crew is told, as for a parked body.
- (n1222k-da-portal-stayed-words) the chat line for what stayed says "things aboard" and names all three reasons.
