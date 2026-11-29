## bh5-cc-orbit-standing: the Helm's `getOrbit()` tells where the server says the vessel stands (2026-11-29)
Black holes Phase 5, the first half of `bh5-cc-orbit-events` (the T14's CC lane, on the Omen's `bh5-orbit-state`, 00f643727; the events `vr_orbit_entered` and `vr_orbit_left` come in their own PR once the Omen's `ShipEnteredOrbitEvent` and `ShipLeftOrbitEvent` land).

- **`HelmPeripheral.getOrbit`** adds `standing` to its table: `"orbit"`, `"held"` (held still by a Station Anchor aboard) or `"none"`, read from `api.blackhole.VesselStanding.of` for the Helm's vessel, in the lower-case words the Helm's goggles will use (the Omen's `bh5-helm-goggles-standing`). The server judges it once a second with a few seconds' patience, so it can lag the orbit's own numbers; it is left out until the server has judged the vessel (its first look only notes a new vessel) and for a Helm on no vessel.
- `docs/CC_PERIPHERALS.md`'s `getOrbit()` row says so.
- **Test.** `CCBlackHoleGameTests.aHelmReadsItsVesselsStandingOnceTheServerHasJudgedIt` (batch `cc_orbit_standing`): a still vessel half a found black hole's reach out reads no standing two ticks after it is built, and `"none"` three seconds later, as the server's own standing says. The class's six tests pass beside it. Faults: no standing told at all, and the standing's name in capitals: 2 of 2 caught.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
