## bh5-cc-orbit-events: a vessel's computer hears its orbit begin and end (2026-11-29)
Black holes Phase 5, the CC half of the orbit events (the T14's CC lane, on the Omen's `bh5-orbit-events`, e67e2f0c9; the second half of `bh5-cc-orbit-events`, after `bh5-cc-orbit-standing`).

- **`CCEventBridge`**: `vr_orbit_entered` (the black hole's kind, its middle as x, y, z, then the orbit's closest pass, farthest pass and lap) and `vr_orbit_left` (why first: `"unbound"`, `"inner_band"`, `"leaves_reach"`, `"held"`, `"crossed"` or `"removed"`, `ShipLeftOrbitEvent.Reason` in lower case, then the same), told to the computers listening to the vessel's own Helm from the server's `ShipEnteredOrbitEvent` and `ShipLeftOrbitEvent`, heard last. A farthest pass and lap that are infinite (an orbit that is not bound) are told as nil.
- `docs/CC_PERIPHERALS.md`'s events table names both, what each reason means, and that an unload, a restart or a stop tells `"removed"` and the orbit is told again once the vessel is back, so a script that counts orbits counts a vessel's first (the Omen's review of `bh5-orbit-events`).
- **Test.** `CCBlackHoleGameTests.aVesselsComputerHearsItsOrbitBeginAndEnd`: the server's two events, posted for a vessel, reach the computer listening to its Helm in order and in full, the end with its reason and its infinite numbers as nothing; a computer listening to a Helm aboard no vessel hears neither. Faults: the reason left out of the end, and the infinite numbers told as they are: 2 of 2 caught.

## Decided alone, yours to undo
- `t1129a-da-cc-orbit-event-values`: what the two events carry and in what order (kind, middle, closest pass, farthest pass, lap; the reason first on the way out), the reason's words being the server's own.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
