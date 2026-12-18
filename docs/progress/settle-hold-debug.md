## Debug tools: settle-hold-debug, `debug portal settlehold` holds a portal crossing's settle, and the photo facts show the waiting hold word (2026-12-18, settle-hold-debug)

From the debug-tools backlog (`n1202d-settle-hold-debug` with `n1202d-debug-hold-lookfrom`, the owner's Later; under the standing yes): known issue tilted-crew-view's leftover needs the crossing's settle task held up, which happens only when a busy server is late, and nothing showed the client's waiting hold word.
- **`debug portal settlehold [ticks]`** (`earth/SettleHold`): holds an arrived ship's settle task (its exact turn, its crew's turn and the crossing record's "settled") that many ticks past its usual `SETTLE_TICKS` (2), 0 to 200; with no number it says how long a settle is held and how many wait. A `TickTask`'s tick is no delay (the server runs one as soon as it has spare time, or once three ticks late), so a held settle waits in a small tick-counted queue (`HeldTasks`) drained at the end of each server tick. Off (0) by default; the settle is then the same `TickTask` as before. A server stop clears the queue and the switch; kept nowhere.
- **Photo facts**: a `Client: hold word waiting N of 600 ticks for ship <id>, lookFrom (x, y, z, w)` line (`Holds.pendingLine`, `PendingHold.line`), or `no hold word waiting`. Read on the client thread, where the word lives.
- `PortalCrewRecord.Crossing.settle()`: the settle's state, for the test.
- Docs: `docs/debug-commands.md` (its row); the backlog line is gone; known issue tilted-crew-view names the switch as the way to make its case.
- Tests: `ShipPortalGameTests.aHeldSettleWaitsItsTicksBeforeTheShipIsTurned` (aero, batch `ship_portal_settlehold`, whose `@AfterBatch` turns the switch off after a failure too: a ship crosses with the settle held 30 ticks; 20 ticks after it arrives its crossing still waits for the settle; it settles 30 to 40 ticks after), `HeldTasksTest` (due at its tick and not before, in order added, one added while they run waits, clear drops them), `PendingHoldTest.theReadoutLineGivesTheWaitingWordsShipWaitAndLookFrom`.
- Faults caught: see the ship log (the switch read but the settle not held; a held settle never due; a task due at its tick waits one more; the line without the wait).
- Not seen in a client: the switch is read on the server by its GameTest; the client line is a photo-facts line, read by its unit test. A look of tilted-crew-view's case with it is the next client look of that known issue.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-shold-queue) A held settle waits in its own tick-counted queue drained at the end of a server tick, not a later `TickTask` (whose tick is no delay); with the switch off the settle is the same `TickTask` as before. Debug tool implementation, decided alone.
- (n1218h-da-shold-word) The command is `debug portal settlehold [ticks]`, beside `debug portal why` and `crew`, 0 to 200 ticks, not kept over a restart. Debug tool wording, decided alone.
- (n1218h-da-shold-facts) The waiting hold word shows as a photo-facts line (the backlog's "a client readout (photo facts)"), not a chat command: it is the client thread's own state. Debug tool layout, decided alone.
