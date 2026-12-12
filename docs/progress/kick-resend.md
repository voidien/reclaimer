## Black holes: an orbit catch-up waits for its armed guest's client to confirm where it is (2026-12-12, kick-resend)

- An orbit catch-up carries an armed guest (one back from a logout aboard) with a relative teleport and sends them a kick to add on their client. A client still loading the world after its login confirms no teleport until it is through, and the server sends a teleport left unconfirmed 20 ticks again, as an absolute one (vanilla's `ServerGamePacketListenerImpl.updateAwaitingTeleport`), which zeroes the client's speed (`ClientPacketListener.handleMovePlayer`): the kick taken before it was lost. Now a catch-up with an armed guest whose client has a teleport unconfirmed waits (`ShipCatchUp.crewUnsettled`), within its usual wait (config `catchUpWaitTicks`, 100 ticks), and goes on with them as they are past it.
- Found in solo 12-12b's LAN look after rejoin-kick: the guest's client stalled 2.2 s at the login, took the login teleport, the carry, the right kick (15.7 b/s along the orbit) and the resend in one batch (the client record's `correction` with gap 0 at tick 2320, 20 ticks after the carry), sat at rest a second and fell straight into the hole.
- Tests: GameTest `BlackHoleCatchUpGameTests.aCatchUpWaitsForAnArmedGuestsClientToConfirmWhereItIs` (a teleport left unconfirmed holds the catch-up and its kick; confirmed, the catch-up carries the guest with one kick). The other armed-guest tests confirm their test players' teleports, as a client would, so their catch-ups do not wait.
- Closes known issue `bh5-kick-resend`.
- Ref: `kick-resend`.

## Decisions pending (for the owner)
- (n1212b-da-catchup-waits-guest) Decided alone (an implementation detail; a catch-up comes at most 100 ticks later): an orbit catch-up with an armed guest whose client has not confirmed its teleport waits for it, within its usual wait. Keep / Undo it.
