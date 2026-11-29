## crew-crosses-with-ship: a body standing on a ship crosses the Atmospheric Portal with it (2026-11-29)
Fixes known issue `crew-ahead-crosses-alone`, found by `scene-portal`'s looks in the test client. The design says the people standing on a ship come along when it crosses (`docs/design/earth.md`, "Getting there"), but two ways left one out, and either way it came out over the far side of Earth, about 500 blocks from its ship:

- **A held body was no crew.** `ShipPortalTravel.crewOf` counted the players seated at the ship's Helm and those Sable tracks on it, and Sable never tracks a held body (Mag Boots, a Gravity Generator's field: `space/hold`, "mode A"). A Mech held at the deck's stern rode it to the portal; the ship crossed without it and it drifted into the pane after. `crewOf` now also counts a player whose hold is in the ship's frame.
- **The pane sent a body ahead of its ship.** One standing ahead of the ship's middle reaches the pane before the ship crosses, and `AtmosphericPortalBlock.entityInside` set it on its way alone. `ShipPortalTravel.aboardAVessel` (new): a player seated at a Helm, tracked on a vessel or held in a vessel's frame (`BlackHoleShips.vesselOf`, which already counted the held ones for black holes) is aboard, and the pane leaves it to its vessel, which takes it across as crew when it crosses. A body held to the world's own blocks is aboard nothing and still goes through by itself, as does one floating free. Players only: a mob or an item aboard goes through the pane as before.
- `docs/design/earth.md`'s crossing line says so.
- **Test.** `ShipPortalGameTests.aBodyHeldAboardIsItsShipsCrewAndThePaneLeavesItToTheShip` (aero, batch `ship_portal_crew`, at 122_000 200 3_000): beside a lit portal, a ship with a test player held on its bow corner, one held to the world and one free; only the held one aboard is crew and aboard a vessel, and the pane (its own `entityInside`, called for each) sets the other two on their way and not it. Faults: held bodies left out of `crewOf`, the pane's check gone, and any hold counted as aboard (a world one too): 3 of 3 caught. The class's six other crossings pass beside it.
- LOOK_LINE

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- (t1129a-mobs-cross-with-ship) **Mobs and items aboard cross with their ship too.** A cow held on a deck, or one standing on it, still goes through the pane alone (or is left floating where the ship was), as players did before this fix; the black hole code already counts a held cow as aboard (`BlackHoleShips`). Counting them as crew would teleport them with the ship as it does players.
