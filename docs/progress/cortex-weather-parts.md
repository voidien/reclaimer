## 2026-11-16: CC track, item 9: the Cortex also reads the weather and the body's parts
The owner answered the Running page's row `n1115p-cortex-readings` ("What the cortex reads, and what it leaves out") with "Add both the weather and the parts", over my recommendation of keeping the five readings. Built as the answer.

- **`getWeather()`:** the Sky Sensor's own weather table (`SkyReadings.weather`: `state` of `calm`, `warning` or `active`, then `id`, `strength` and `secondsLeft`), for the dimension the body is in. A body in a vessel's plot reads its dimension's weather, which is the world's. No new table to keep in step.
- **`getParts()`:** `{ coreSocket, sections, modules, activeTool }`, by item id. `sections` maps each socket to its section's item; `modules` is a list of `{ socket, kind, index, item }`, one for each mount with a module in it, sorted by socket, kind and index so two readings of one body are equal. An empty mount and an empty socket are left out. It names the parts; it does not say what they do (that is the stats `getBody` already has). Entries a gone mod's items made unreadable are not shown, as nothing in the game sees them (`BodyData.Unread`).
- **Where:** `compat/cc/CortexReadings.parts` (pure, no CC class), `CortexPocketUpgrade.Peripheral.getWeather` and `getParts`. `docs/CC_PERIPHERALS.md`, the CC track in `docs/design/ships-and-stations.md` and `docs/design/extension-points.md` list them. The `status` program is unchanged: it keeps to what it printed, and the new readings are for a program of the player's own.
- **Tests:** `CortexReadingsTest` (the parts are sorted and named by id, an empty body has the keys with nothing in them); `CCRealPocketGameTests`: a real pocket computer's program reads a storm that is still 3000 seconds off and the body's core socket, core item and counts, and the two new functions give the "not held by a body" error to a computer no body holds. Faults (`tools/fault.py`, 4 of 4 caught): `getWeather` reading a calm sky fails the two pocket tests; a `getParts` that leaves every section out fails the readings test; unsorted sections and kinds out of order each fail `CortexReadingsTest`.

## Known issues
- None new.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- A program that draws the body: `getParts()` has the sockets and the items, so a pocket computer could list a ship's fit as a table. Not built, nothing asks for it.
