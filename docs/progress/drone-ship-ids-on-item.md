## Helper drones: a drone's item carries its links' ships (2026-12-10, drone-ship-ids-on-item)

The owner's answer to `n1210n-q-drone-ship-ids-on-item`, "Follow-up on the item (recommended)".

- Closes: n1210n-q-drone-ship-ids-on-item
- Fixes known issue `drone-ship-item-reused-plot` (its file deleted, `docs/known-issues.md` rebuilt).

## What was built
- `helper/HelperLinks` (the `helper_links` item component, also in the drone-list payload's links) gained `ships`: the id of the ship at each link in a ship's plot. Optional: saved as a list of `{pos, ship}` sorted by place, left out when empty, so links saved before it, and links with none, save and load as before; a list that can't be read loads as none (`lenientOptionalFieldOf`) rather than losing the links. Only places the links name keep a ship (`withShips`); a `with...` drops the ship of the place it sets and of every place it drops; `madeIn` keeps them. The stream codec is the old seven fields followed by the map (NeoForge's `composite` stops at seven).
- `helper/HelperDrone`: `toItem()` (pickup, a hit, and the wreck `link/DroneBodies` keeps) writes its `linkShips` onto the item's links; `setLinks` (a placed item through `spawn`, and `assign`) takes the links' ships into `linkShips` and keeps its own `links` without them, so `links()`, the synced links, `DroneIndex` rows and the grid payload are as before.
- Old data: **the drone entity's save is unchanged**: it still writes and reads `link_ships`, and its saved `links` carry no ships, so a drone saved before this loads as before and one saved after loads in an older build. Only the item (and the wreck, which holds items) carries the new field.
- `docs/design/extension-points.md` (the component's row) and `docs/design/plans.md` (chests on ships) say so.
- Old wording: none.

## Tests
- Unit, `HelperLinksTest`: `theShipsOfTheLinksAreSavedAndTravelAndASaveWithoutThemStillLoads` (codec and stream round trip with ships; a save without the field loads with none; none saves no field), `aShipListThatCantBeReadLoadsAsNoneAndKeepsTheLinks`, `onlyThePlacesTheLinksNameKeepAShipAndANewLinkDropsItsOld`.
- GameTest (main), `HelperShipGameTests.aDronePickedUpAndPlacedAgainKeepsItsLinksShip` (batch `helper_reused_plot_item`): a drone linked to a ship's chest is taken as its item, the item saved and read back, its ship removed and a new ship given the plot, the item placed again: the drone keeps the old ship's id, marks `SHIP_GONE`, holds still and takes nothing from the new ship.
- Faults: run by `tools/ship.sh --faults` (see the ship's output).

## Decisions pending (for the owner)
- `n1210n-q-drone-ships-field` (saved data, so a question on the Running page): the item's field is named `ships`, a list of `{pos, ship}`; the drone entity keeps its own `link_ships` list in its save rather than moving it onto its saved links, so no save is migrated and an older build still reads a newer drone.

Not seen in a client: no text or visuals change.
