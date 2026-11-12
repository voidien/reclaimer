## A throwing addon handler no longer breaks a crash or a push (i153)

- **What changed.** `ShipCrashEvent` (`ship/ShipCrash.breakBlock`) and `ShipPushedEvent` (both posts in `ship/ShipPush`) now
  go through `ShipEvents.ask`, as the ship layer's own events do: a handler that throws is logged once for each place it
  throws, and the block breaks, or the push goes on, as if no addon had answered. Before, the throw ended the server tick
  or the entity's tick it ran in.
- **`ShipEvents` stays in `ship/motion`.** The idea said to move it to `ship/` and make it public; it is public already and
  `station/` uses it from there, so nothing moved (the owner, 2026-11-12, the running page: keep it where it is).
- **Tests:** `ExtensionGameTests.aThrowingCrashListenerCostsOnlyItself` (a block whose listener throws breaks; one whose
  listener cancels stays; fault caught); `HeldPlayerGameTests.aMobsHardLandingPushesTheDeckByItsSize`, whose last cow's listener now
  throws and still pushes (fault caught). `ShipCrash.breakBlock` is public for the first.
- `docs/design/extension-points.md`: the two events' rows say it.
- **i061 (`debug shipspeed` reads as a crash) is off the list, unbuilt.** The "real stop only" rule answers it since
  2026-11-06: a ship whose speed is set breaks something only if it closes on it
  (`ShipCrashGameTests.aShipSpeedingAwayFromABlockBreaksNothing`), and a ship set flying into a block beside it really
  does hit it.

## Decisions pending (for the owner)

- **i061 dropped as already answered.** Default taken: no "a set speed is no crash" switch for `debug shipspeed`; a ship
  set flying into a block that touches it still breaks blocks, as a real hit. Say so if the command should never break
  anything.
