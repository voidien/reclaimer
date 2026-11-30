## Black holes Phase 5: the orbit catch-up is on (2026-11-30)
- **What changed:** `ships.catchUpOrbits` is now on by default, as the owner's briefing of 2026-11-29 said once the edge, tides and crash PRs had merged and the full CI was green: a vessel back after time away in a black hole's reach is moved on along its orbit by the time it was away, as if it had flown on loaded (on round its orbit, out of the reach in a straight line, taken by the edge, torn by its passes through the inner band, or handed back short of what it would land against to meet it as a crash). Its config comment, and so its tooltip in the mod's config screen, says what it does now rather than what it did not do yet. An old config file keeps `catchUpOrbits=false` (NeoForge leaves a value already in the file), so `ConfigStale` warns of it in the log, as it does `crash.wearsFirst`. The catch-up GameTests' batch ends put the three catch-up options back to their defaults, whatever those are, and the switch-off test turns the switch off itself. `HANDOFF.md`'s Phase 5 line and the design doc say it is built and on.
- **Tests:** the catch-up GameTests run with the switch as they did (each turns it on, or off, itself); `ConfigStaleTest` reads the new default and its entry; `ConfigNamesTest` the new tooltip.
- **Fault checks (`tools/fault.py`):** 1 of 1 caught, the baseline green: the default flipped back to `false` fails `ConfigStaleTest` twice ("ships.catchUpOrbits was true in config_defaults.txt and is false now", and its old value on the list no longer differs from today's).
- Not seen in a client: the config screen's tooltip of `ships.catchUpOrbits`, the only text changed (its wording is held by `ConfigNamesTest`); it goes in the stretch's batch look at the end.

## Known issues
- A player carried by a catch-up keeps the speed they had: `Jumps.carryLoose` gives the loose things it carries the change of the hull's speed (the kick), but not a player, whose flight is their client's (a motion packet would set the client to the server's stale speed plus the kick). It matters only for an armed guest on a LAN world standing in a hull as it is caught up, who then drifts off the hull at the difference; in singleplayer no one can be aboard during a catch-up, the world being shut while the time passed. It needs a payload that adds a speed on the client (idea n1129o-catchup-player-kick).

## Ideas for the owner
- (n1129o-catchup-player-kick) **A catch-up gives a carried player the hull's change of speed**, by a payload that adds it on the client, so an armed LAN guest carried with a vessel stays with it rather than drift off at the difference. Why: the catch-up's last case left open; small, but networking, so not built alone.

## Decisions pending (for the owner)
- None.
