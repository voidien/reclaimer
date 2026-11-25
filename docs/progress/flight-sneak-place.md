## flight-sneak-place: a flying body holding Shift sets a block against a Fabricator (2026-11-25)

The owner's answer of 2026-11-24 evening to `n1124f-fabricator-sneak-place`: "Build it".

- **The cause.** In flight Shift is the down thruster: the client's flight controller takes the key and clears vanilla's sneak, so the server never saw a flying player sneak, and a use with a block in hand on a Fabricator opened it, Shift held or not.
- **The change (`flight/FlightSneakUse`).** A use with a block item in hand while the thrust-down key is held (the flight input the server already has) skips the clicked block's own use, as a sneaking use does in the plain game, so the block is set against it. It runs on both sides. It holds for every block with a use of its own, not the Fabricator alone: the cause is the same for all of them. Any other item in hand keeps the block's use.
- `FlightInput.down()` is new. Design line in `docs/design/ui.md` ("Nanite Range", where Shift's meaning is written).
- Test: `FabricatorScreenCountsGameTests.aFlyingBodyHoldingThrustDownSetsABlockAgainstAFabricator`.

Not seen in a client: the key held with a block in hand is looked at in the replay's next sitting.

## Decisions pending (for the owner)

- (n1125a-sneak-place-every-block) **Shift held with a block in hand sets it against every block, not the Fabricator alone.** The answer named the Fabricator; the cause (flight clears sneaking) is the same for every machine with a use of its own, so the fix is general, for a block in hand only. Default taken: keep it general. The other way: the Fabricator alone.
