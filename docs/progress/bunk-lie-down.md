## 2026-12-25: a Bunk to lie in, which charges your body (`bunk-lie-down`)
The owner's Build it of 2026-12-25. A click on a Bunk lies down in it; a click, sneaking or a movement key gets up. It works in the world and aboard a vessel under way, on the Helm's own seat.
- Aboard a vessel with power (a cable, a Hull Battery or a Wired Hull Plate touching either half) the body in it charges by the Helm's rule and config; elsewhere it does not, and the goggles say why.
- One to a bed. A body over 2 blocks tall (a Colossus) is refused with a line. It is no bed: no sleep, no skipped night, no respawn point. A Bunk that becomes another's foot lets its occupant up.
- Peripheral `void_reclaimer:bunk`: `getOccupant()`, `isCharging()`.
- Tests: `BunkPlaceTest`, `BunkGameTests` (four), `CrewStationGameTests.aSleeperStaysInTheBunkThroughADock`.
- A key held through the click gets nobody up: keys count only once the client's first rider input has come (`ServerPlayerRiderKeysMixin`), and all were let go since.
- Known issues: `bunk-flight-keys-no-helm`, `bunk-login-counts-as-helm`, `bunk-old-goggles`, `bunk-free-readout`, `bunk-charging-stale`.
- Client look: 2026-12-25, a Mech lies on its back, head on the pillow, off a vessel; aboard one turning at 12 degrees a second its view lies too, the goggles say "Charging the body in it", and its energy rose from 100 to 134. Seen since: a Drone and a Diver lying, and a Mech from outside aboard a still vessel, head on the pillow each time. Not seen in a client: the two refusal lines ("This Bunk is taken by ...", "This body is too big for a Bunk.").
- The first of the look's two short taps of W (0.09 s) did not get the body up, the second did. Cause not found; one possible: the server looks at the keys once a tick, so a tap between two looks is lost.
- The owner's answers of 2026-12-25, all as built: bodies up to 2 blocks tall (`n1225q-bunk-big`); a click with a block in hand places it (`n1225q-bunk-block`); no charge off a vessel (`n1225q-bunk-offship`); the buffer's little power is not saved (`n1225q-bunk-buffer`).
