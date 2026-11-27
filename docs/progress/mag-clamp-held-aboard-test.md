## mag-clamp-held-aboard-test: a second clamp leaves a ship its own ship holds alone (2026-11-27)

Test code only. From the read-only sweep agent of 2026-11-27 (its candidate 2), on the known-issues line "Mag Clamp: no
GameTest flies a Helm ... or the held-aboard skip". No owner decision in it.

- `MagClampGameTests.aSecondClampLeavesAShipItsOwnShipHoldsAlone` (batch `mag_clamp`): a ship with two clamps facing east, and
  another ship against the first clamp's face that reaches round to one empty cell past the second's. The first locks; the
  second, turned on and charged, says "nothing there", does not pull and keeps all its energy (`MagClampPull.heldAboard`).
- The known-issues line keeps what is still untested (a Helm against a pull, an Anchor-held station's pull, two clamps on one
  pair) and names the new test.

Faults caught: 1 of 1 (the held-aboard branch of `MagClampBlockEntity.reachOut` switched off: "the second clamp did not leave the held ship alone: PULLING, pulling true, energy 3800 of 4000").

Not seen in a client: test code only.
