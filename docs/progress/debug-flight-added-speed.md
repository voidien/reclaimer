## Debug: `debug flight` says the last catch-up kick sent, and the photo facts when the client took it (2026-11-30)
- **What changed:** the owner's "Build it" on row `n1130w-debug-flight-added-speed` (the briefing of 2026-11-30). `debug flight`'s last line is the last speed the server sent the player to add to their own (`AddSpeedPayload`, an orbit catch-up's kick): its b/s, its axes, the server tick it was sent at and how long ago, or "none sent since login" (`flight/AddedSpeed`, a `PlayerCache` forgotten at logout, recorded in `Jumps.carry` where the payload goes). The client keeps the last one it took (`ClientFlightController.onAddedSpeed`, reset on leaving a world through `ClientResets`), and the photo facts print it as `Client: added speed (a catch-up's kick): ... taken N ticks ago`, or none taken in this world. Read-only: nothing else reads either. It makes the LAN look the kick owes (known issue bh5-catchup-on) a matter of reading two lines.
- **Tests:** `AddedSpeedTest` (the line with no kick, and with one: speed, axes, tick, ticks ago); `BlackHoleCatchUpGameTests.anArmedGuestInADecksHullIsCaughtUpWithIt` also checks that `debug flight`'s line says the kick of the speed it sent. `FlightReportGameTests.theFlightReportNamesTheKeysHeardTheTopSpeedAndWhyABodyDoesNotFly` finds the push line by its start, as the added speed's line now comes after it (it read the last line, and failed in this branch's first verify).
- **Debug list:** `debug flight`'s row in `docs/debug-commands.md` names the new line and the photo facts' half.

Not seen in a client: debug readouts only (`debug flight` and the photo facts), no text a player reads in play; the photo facts' half is read in the first client look of a catch-up (the LAN look owed by known issue bh5-catchup-on).

- Closes: n1130w-debug-flight-added-speed

## Decisions pending (for the owner)
- None.
