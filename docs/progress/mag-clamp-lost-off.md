## 2026-12-21: A Mag Clamp turned off says it is off after a loss (`mag-clamp-lost-off`)

Found by reading the code in the known-issues sweep.

- A Mag Clamp whose vessel was removed for good says "The clamp lost what it held." until it finds something or is turned off, by its own comment. Turned off, it went on saying it. It now reads off (a computer's `getStatus`: `idle`), as after any other trouble.
- Test: `MagClampGameTests.aMagClampLetsAShipRemovedForGoodGoAsLost` turns the clamp off after the loss.

Not seen in a client: the test reads the status, whose lines are as before.
