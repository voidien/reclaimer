## 2026-12-22: A Mech back in mid-air over Earth has its thrusters on (`earth-rejoin-thrusters`)
- A Mech that logs in off the ground over ruined Earth has its thrusters engaged, as its first arrival already does; one that left standing on the ground comes back walking (the owner's answer on row n1221j-earth-rejoin-thrusters). Before, it came back walking wherever it was, and one left hovering fell to its death.
- `EngageHint.onLoggedIn` sends the client `EngageThrustersPayload`, the last of the login's listeners, after the body is synced. Whether the body stands on the ground is what its player file says. A body with its thrusters switched off, one with a Landing Module and one that always flies are left alone, as on arrival. No line is shown.
- Fixes the known issue `earth-rejoin-falls`; its file is gone.
- Tests: `EngageHintTest.aBodyThatRejoinsOffTheGroundOverEarthIsEngaged`, `PortalGameTests.aMechBackInMidAirOverEarthIsEngagedAndOneOnTheGroundWalks`. Seen to fail: four faults with `tools/fault.py`, run in the ship before its verify, which stops on one not caught.
- Client look: a Mech closed out of the game while it fell from 420 over ruined Earth came back at 413 with its thrusters engaged (`debug flight`), sank 7 blocks as they took up the speed it was falling at, and hung at 406 with no key held. One closed out while standing came back on the same block, walking.
- Looks changed: fabricator, fabricator:full, fabricator:idle, fabricator_far:body_pay
- Those four are not this branch's: the only client file it touches gains a comment. Each picture now has the White Wool row that `filter-materials` added to the Fabricator's list, and nothing else differs; that merge touched no client file, so its ship did not shoot them.
- Known issues: none.

## Decisions pending (for the owner)
- (n1221r-q-rejoin-lander) A Mech with a Landing Module that rejoins in mid-air over Earth falls and is landed by the module, as on its first arrival, rather than starting with its thrusters on. Default taken: as on arrival.
- (n1221q-da-rejoin-no-line) Decided alone: a Mech that rejoins with its thrusters on is shown no line about it; the first arrival's line says "Next time, hold Space", which would be wrong here.
