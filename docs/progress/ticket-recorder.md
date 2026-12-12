## Tests: a recorder of short-lived chunk tickets for GameTests (2026-12-11, ticket-recorder)

- **What changed:** the owner's "Build it" on row n1211w-idea-ticket-recorder. `gametest/TestTickets.record(level, ticketType)` keeps every chunk ticket of that type the level gains, loses or lets time out, each with its game tick, chunk, ticket level and key, so a test can assert on a ticket that lives a tick or less: the GameTest server finishes chunk loads between ticks, which hid the Helm seat's login ticket in hold-login-load. A renewal (an add of a ticket already there) and the removal of one not there are not changes. It only watches: `mixin/GameTestTicketRecordMixin` hooks `DistanceManager.addTicket`/`removeTicket` (the private two that every ticket goes through) and, for a time-out, which leaves without `removeTicket`, the ticking tracker's removal inside `purgeStaleTickets`; with no recording open each hook reads one empty list.
- **Tests:** `TestTicketsGameTests.aTicketThatLivesATickIsRecordedComingAndGoing`: a ticket with a lifespan of one is seen added and timed out within three game ticks, and a held one added twice and removed twice in one tick is seen added once and removed once.
- The gametest skill lists it beside the other harness helpers.
- `TestHooksOffInANormalGameTest` now hands a hook's game and test objects as none (null), so it can ask `TestTickets.seen`, which must do nothing with no recording open; `TestTickets.Change` is listed under "Fixed sets".
- Not seen in a client: test-only change, no player text.
- Closes: n1211w-idea-ticket-recorder
- Closes: n1211w-idea-plot-ticks-harness (landed in adfe23a05, whose note left this line out)

## Decisions pending (for the owner)
- n1211w-da-ticket-recorder-mixin: a new test-only mixin on `DistanceManager` (an `@Inject` at the head of the private add and remove, and a `@WrapOperation` in `purgeStaleTickets`, which chains with other mods rather than replacing the call), loaded in every run like the other GameTest mixins and doing nothing while no recording is open. Decided alone (test tooling).
