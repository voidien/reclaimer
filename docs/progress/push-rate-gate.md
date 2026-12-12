## Ships: one push and one crash report per player a tick (2026-12-12, push-rate-gate)

- A client's impact reports pass one per-tick gate before the server reads them (`network/ImpactReports`, written once for both): at most one push (`BodyPushPayload`, to `ShipPush.heard`) and one crash (`BodyCrashPayload`, to `BodyCrash.heard`) per player in one server tick; a later report of the same kind that tick is dropped unread. Each payload gets a `receive(player, payload)` that its handler calls. Before, a modified client could send many in one tick, each a whole impulse to a ship or a whole crash to the body (and, for a big body, blocks broken again). Ours sends at most one of each a client tick, so play does not change (two client ticks' reports landing in one server tick under lag would now keep the first; see the row).
- Fixes the known issue `push-rate` (its file deleted, the list rebuilt), the Running row n1201a-g-push-rate ("Fix it later").
- Tests: the GameTest `CrashGameTests.aSecondImpactReportInOneTickIsDropped` (a crash that wears the frame is read and a second that tick wears nothing more; a push after them that tick is read, a second push dropped). Seen to fail with `tools/fault.py`, both faults caught: the crash gate taken away ("a second crash report in the same tick was read: health 37.712666 to 35.42533"), the push gate taken away ("the first read, the second read").
- Not seen in a client: no text a player reads changed.
- Ref: `push-rate-gate`.

## Decisions pending (for the owner)
- (n1212b-q-push-rate-gate) Taken alone (a gameplay and networking rule): one push and one crash report per player per tick, later ones that tick dropped. Options: "Keep: one push and one crash report per player per tick, later ones that tick dropped (recommended)", "Keep the strongest of the tick instead", "Undo it".
