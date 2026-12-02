## Held bodies: the client's half of a hold word is tested on a stand-in for its own body (2026-12-02, `applysync-gametest`)
- From row(s): n1201g-applysync-gametest (the owner's Build it on the Running page, 2026-12-02).
- Closes: n1201g-applysync-gametest
- **The gap.** `held-server-bit` (row n1201f-held-server-bit) tested only the server's side and the pure `ServerPlaced.ownPlace`: no GameTest runs a client, so removing `Holds.applySync`'s use of the word's `placed` bit, or of `ThrusterFlight.movedByServer`, still passed every check.
- **The harness.** A new GameTest class, `gametest/HeldClientSyncGameTests`, hands `Holds.applySync` a stub `Player` that answers `isLocalPlayer` (and one that doesn't, for another body the client sees), in no level's list, with the hold word and the teleport (`ThrusterFlight.serverMoved`, the call `mixin/ClientServerMovedMixin` makes) in a chosen order, and client ticks (`tickCount`) and flight ticks (the real `ThrusterFlight.travel`) between. The frame is the world's own (`Holds.WORLD`), whose pose is no turn and no shift, so the body's own place is where it stands and the word's feet are 3 blocks off it; the choice in `applySync` is the same for a ship's frame. Each case reads the new hold's feet and speed, then lets the stub go with a let-go word and checks it left `Holds.held`.
- **The one production change, a seam that changes no behaviour:** `Holds.applySync(level, payload)` now looks the body up by id and calls a new public `Holds.applySync(level, entity, payload)` with the old body unchanged (it returned when the lookup found nothing; it still does nothing then). The stub is in no level's entity list, so the test calls the second form.
- **Docs:** `docs/design/ships-and-stations.md`, the held-bodies client line, says how the client half is checked.
- **Tests** (GameTests, `HeldClientSyncGameTests`, all three green, then again after merging `main`):
  - `aClientsOwnBodyThatLandedByItselfKeepsItsOwnPlace`: the client's own body keeps its own place and speed for an unmarked word with nothing heard, a teleport heard and then a flight tick, or a teleport heard two client ticks before; another body this client sees takes the word's feet and speed.
  - `aMarkedWordPlacesTheClientsOwnBody`: a marked word places it with nothing heard, and after a teleport and two flight ticks (the mark holds however many flight ticks fall between).
  - `aTeleportHeardBeforeTheWordPlacesTheClientsOwnBody`: an unmarked word heard in the teleport's client tick, or the next with no flight between, places it.
- `fastTest` passed after merging `main`.

Faults caught (`tools/fault.py --full`, one chain, 6 of 6, baseline green):
- `applySync` ignoring the bit (`ownPlace(false, movedByServer(entity))`): `aMarkedWordPlacesTheClientsOwnBody` failed ("a marked word, nothing heard: the hold took feet ... speed (0.1, 0.0, -0.05), not the word's ...").
- `applySync` ignoring `movedByServer` (`ownPlace(payload.placed(), false)`): `aTeleportHeardBeforeTheWordPlacesTheClientsOwnBody` failed ("an unmarked word in the teleport's client tick: the hold took feet ... not the word's").
- The payloads in the other order (the test's word handed over before the teleport is heard): the same test failed with the same line, so the order is what the test checks.
- The client never keeping its own place (`own && pose != null && false && ...`): `aClientsOwnBodyThatLandedByItselfKeepsItsOwnPlace` failed ("an unmarked word, nothing heard: the hold took ... speed (-0.2, 0.0, 0.0), not its own").
- `own &&` dropped, so a body the client only sees keeps the client's view of its place: the same test failed ("an unmarked word on a body that is not this client's own: ... not the word's").
- A flight tick no longer clearing the teleport (`ThrusterFlight.travel`'s `MOVED.remove(player)` removed): the same test failed ("an unmarked word a flight tick after a teleport: ... speed (-0.2, 0.0, 0.0), not its own").
- Not covered still: `ClientServerMovedMixin`'s own call (a stub cannot reach `ClientPacketListener.handleMovePlayer`), and the bit kept through `PendingHold`'s retry, whose lookup by id the seam skips (idea below).
- Not seen in a client: a test-only change apart from the seam, which changes nothing a player sees.

## Ideas for the owner
- (n1202d-pending-hold-stub-test) **The same stub could test a marked word kept by `PendingHold` for a ship the client has not got yet**, if `retryPending` took its body through the same kind of seam. Why: the note of `held-server-bit` says the mark rides through `PendingHold`, and nothing checks that either.
- (n1202d-applysync-ship-frame) **A ship-frame twin of these tests, on a real turned and moving test ship**, would also check that the own place is read through the ship's pose (`transformPositionInverse`, `relativeSpeed` taking the ship's speed off). Why: the world's frame makes those identities, so a fault there passes.

## Decisions pending (for the owner)
- Decided alone (tests): the harness is a GameTest with a stub `Player` that answers `isLocalPlayer`, in the world's own frame, through a new public seam `Holds.applySync(level, entity, payload)` that only skips the lookup by id (no behaviour changes), rather than pulling a pure core out of `applySync` (a unit test of a pulled-out core would still pass with `applySync`'s use of the bit or of `movedByServer` removed, the gap the row named). Running page row n1202d-da-applysync-stub-seam.
