## CC track, item 11: `roll-call` also calls the Uplink Seats and says "unshielded" outright (2026-11-15)
The CC track's `roll-call` (the mind kind's second log, "Handover") now lists what you asked it to list besides Relays (n1113v: "a `roll-call` that also lists links and the ion shield's state"). A Relay cannot name its links, but an Uplink Seat, where a link begins, already says all of it, so this is a change to the script alone: no new peripheral function.

- **The roll of Relays** is as before, but a Relay now always says its shield: `lit, reaches 512 blocks, shielded, 4000 of 10000 FE` or `..., unshielded, ...`, and a dark one `dark, unshielded, 0 of 10000 FE` (it said nothing about the shield when it was not there, and nothing at all when dark).
- **The seats** follow the count, when there are any: `2 Uplink Seats on the network:` and for each, `seat_a (cccccccc): free, reaches 512 blocks, shielded` or `linked to Ana`, with the start of its id. With no seat nothing more is printed, so the old output is the same save for the shield words.
- **A seat sends no events,** so the seats are read again after every change of a Relay (it going dark or coming back), and only a seat whose line changed is said again: a seat's reach follows the Relays, and a link taken since the last change is said then. A link taken between Relay changes is not noticed until the next one; a timer would, at the price of a poll.
- No Relay still ends it with `roll-call: no Relay on this network`, seats or not: events come from Relays, so a network of seats alone has nothing for it to follow.

Docs: `docs/CC_PERIPHERALS.md` (the found-scripts table), `docs/design/ships-and-stations.md` (item 11).

Tests: `LuaProgramsTest` (the dark Relay's new line; a lit unshielded Relay; two seats called, then said again only when a Relay's change finds one changed, and a change nobody saw said at the next; one seat in the singular), `FoundScriptsShippedTest` (a seat is found by its real type and the script calls only what a seat offers), and the GameTest `CCRealComputerGameTests.aRealComputerRunsRollCallBesideARealRelayAndARealSeat` (a real computer with a real Relay on one side and a real Uplink Seat on the other prints the roll, the Relay's dark line, the heading and the seat's free line).

## Decisions pending (for the owner)
- **Also list every Uplink Seat, and no new `getLinks()` on the Relay (Running page row `n1115g-rollcall-seats`, taken alone, the recommended option).** The other ways: give the Relay a `getLinks()` naming the players linked through it (a change to the Relay and to how links are kept), both, or leave `roll-call` as it was.
- **A shielded or unshielded word on every line,** where the old line said "shielded" only when it was and nothing when dark. The other way: keep the old lines and say "unshielded" only on the seats.
- **A seat's change is noticed at the next Relay change, not by a timer.** A timer would see a link taken or dropped at once, at the price of waking the script every few seconds.

## Ideas for the owner
- The same listing in `survey`-style for a base: a `vr seats` program (every seat on the network, who sits where), which `roll-call` could call; it needs no new Java.
