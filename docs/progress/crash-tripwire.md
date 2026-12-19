## Tools: crash-tripwire, the crash code's errors caught, counted and told to operators (2026-12-19, crash-tripwire)

The owner's Build it on `n1218k-idea-crash-tripwire`.
- Closes: n1218k-idea-crash-tripwire
- `ship/CrashTripwire.guard(server, where, body)` wraps every event handler of `ShipCrash`, `CrashFx`, `CrashReport` and `ClosingWarning`, and each ship's `ShipCrash.look` on its own. An error is counted by place (first and last error, each with its tick), its stack logged the first time at each place, and the first since the server started told in one chat line to the operators online. The tick goes on; one ship's error skips that ship only.
- On the GameTest server the error is still thrown after it is counted, so a test fails on it as before.
- `/void_reclaimer debug crasherrors` lists the places; `clear` forgets them. Listed in `docs/debug-commands.md`; a line in `docs/design/ships-and-stations.md`.
- The idea said an error there "is logged once and easy to miss"; in fact it stopped the server's tick (NeoForge's bus throws a listener's error on). So catching it is also a change in what a player meets, hence the row below.

Tests: `CrashTripwireTest` (counting, the readout, clearing); GameTest `CrashTripwireGameTests.anErrorInCrashCodeIsCountedAndToldToOperatorsOnce` (counted, thrown on in the GameTest server, an operator told once, a player who is no operator never). Faults: 3 in `~/Projects/reclaimer-audit/solo-1219b/crash-tripwire/faults.txt`.

Not seen in a client: the operator's chat line is plain English, like the debug readouts.

Known issues: none.

## Decisions pending (for the owner)
- (n1219b-da-tripwire-goes-on) Decided alone: an error in crash code is caught and the game goes on (before, it stopped the server's tick), since the trip-wire must catch to count. Undo: throw it on after counting, as the GameTest server does.
