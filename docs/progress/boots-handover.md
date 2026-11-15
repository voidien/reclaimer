## A field hands a body to its Mag Boots and takes it back; the boots run it into low power (2026-11-15, tests only)
- Closes the known issue of "Mag Boots 4.1b: the boots rule": "No test yet for the handover between a field and the boots, or for the drain itself running a body into low power."
- `MagBootsGameTests.aFieldHandsAMechToItsBootsAndTakesItBack` (main suite, batch `mag_boots`, at 338,200 / 3,000): a Mech with its thrusters off stands on a 5 x 5 iron wall under a Gravity Generator's plane field facing east. In the field its hold is the field's, in the world's frame with up east, on the ground, and one `Holds.decide` costs no energy. With the generator gone the field is empty and `decide` keeps the same hold, now the boots', up still east, and pays for it; twenty steps later it still stands on the wall. With the generator back `decide` keeps the same hold again as the field's, at no cost, and only one `BodyHoldEvent.Enter` and no `Leave` were posted in all of it.
- `MagBootsGameTests.bootsRunABodyIntoLowPowerAndLetItGo` (same batch, at 338,400 / 3,000): a Mech on an iron block with energy for three and a half ticks of the boots' cost. Eight `decide`s go held and powered three times, held as the energy runs out, then low power and let go four times; it ends with no energy, one `Enter` and one `Leave`.
- **Seen to fail:** 3 of 3 faults caught (`tools/fault.py`, cold): the boots asked even while a field holds the body (`Holds.decide`: "the field did not stand the Mech on the wall: held true, by its boots true"); the boots taking over only a hold that was already theirs (`Holds.bootsPull`: "the boots did not keep the field's hold", it fell to the world's up); and the drain never setting low power at zero (`Energy.consume`: held and powered all eight ticks).
- `HeldWorldGameTests.generator` is package-private now, with a javadoc, so the boots tests use the same lit generator.
- Docs: `docs/design/ships-and-stations.md`, the Mag Boots line, names both tests.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
