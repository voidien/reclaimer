## Railguns: Cargo Relays wear out, and a crate on its way through a failed one drifts in deep space (2026-12-09, relay-wear)

The first half of `relay-wear-warning` (the Create plan; the owner's answers of 2026-12-07, about 20 hours of play): the wear and the failure. The warning an hour before, on the HUD and as a CC event, is the second half (`relay-wear-warning`).

- **Wear:** a relay's life left counts down once a minute of deep space's game time (`CargoRelays.wear`, `WEAR_CHECK_TICKS` 1,200; `CargoRelay.worn`), never below 0; one launched while `railgun.relayLifeTicks` was 0 never wears. The list is not written at once for wear: a crash gives a relay up to a minute back.
- **Failure:** at 0 a relay has failed and stays in the list (a computer can list it later, `relay-cc`); the card won't link through it and the railgun won't fire through it (`out_of_range`; both from `railgun-cross-dimension`).
- **A crate on its way** through a relay that has failed or gone comes out adrift in deep space a little above the link's end there (the railgun it left, or the Catcher it was going to), drifting slowly as a knocked crate does; its owner reads "A Cargo Relay failed with your crate on its way. It is adrift in deep space near X Y Z.", and addons get a `RailgunArrivedEvent`, not caught, in the Catcher's world (so a computer listening on that Catcher hears `vr_railgun_arrived` with false), its place the crate's in deep space. The crate is made once by the flight's id, and the flight ends and settles in its own list (Earth's for one going down), so a crash before that list is saved finds the crate already there.
- Tests: `RailgunRelayGameTests.aRelayWearsOutAndThenRefusesAShot`, `aCrateGoingDownToEarthWhenItsRelayFailsDriftsInDeepSpace`, `aCrateComingUpFromEarthWhenItsRelayFailsDriftsInDeepSpace`; restart pair `aCrateLostWithItsRelayIsNotDoubledByACrash` (CI's restart list); `CargoRelayTest.wearTakesLifeDownToNothingAndLeavesANeverWearingOneAlone`.
- Seen to fail: 5 of 6 faults caught (`tools/fault.py`): no loss on a failed relay, the deep space end taken from the wrong side, a never-wearing relay worn (GameTests), wear below 0 (unit), and the lost crate made under a new id (the restart pair: two crates after the crash). Not caught: dropping the wait for deep space's entities to load before the crate is made; the restart pair passed with it out twice, as entities loaded with the chunk's ticking in these runs. The wait stays, as `railgun/CLAUDE.md` asks of every crate made.
- Not tested: the once-a-minute tick that calls `wear` (the GameTests call `wear` directly; the hook is the swarm's own pattern).
- Docs: `docs/design/ships-and-stations.md` (Wear).
- Not seen in a client: one chat line; owed to the stretch's batch client look.
- Not done: the independent review the plan asks for on a save-order change; this lane can't spawn one.

## Decisions pending (for the owner)

- n1209m-relay-lost-where (open): a crate whose relay fails comes out by the link's end in deep space. Options: keep (recommended); halfway between, as a knocked crate on its line; near deep space's spawn.
- n1209m-da-relay-wear-minute (decided alone): a relay wears once a minute and a failed one stays in the list; why: the swarm's pattern, and a computer can list a failed relay.
