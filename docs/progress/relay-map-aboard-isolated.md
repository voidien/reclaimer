## Tests: the relay map aboard a turned deck keeps other tests' Relays off its map (2026-12-10, relay-map-aboard-isolated)

- Main's full CI went red on 51cd8cb77 (GitHub run 48670811810, seed 1372425399): `theRelayMapAboardATurnedDeckIsInTheDecksAxes` found the projector's own mark (34) where its relay should be, at a map radius of 406,861. The test emptied the level's relay list, then waited 20 ticks for the deck before it noted its relay and drew the map; a Relay block another test had left loaded notes itself again every second (`RelayBlockEntity.serverTick`, `NOTE_TICKS`), and one far away, noted in that wait, zoomed the map out until the test's relay 4,000 blocks off fell in the middle pixel. The list is now emptied in the tick the relay is noted and the map drawn, as the plain relay map's test already did. A test fix only; the map's rule (zoom out to every relay in the list) is unchanged.
- Tests: the red order run again here (`tools/gametest.sh --chunk-saves --shuffle 1372425399 main`): on main (79810c1ad) the same failure at the same radius; with the fix, all 2361 required tests passed. The fix is a test change, so the red run itself is the fault check.

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: a test change only.
