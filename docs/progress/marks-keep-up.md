## Fix: marks under a bottom plate go up over it, not off the screen (2026-12-11, marks-keep-up)

- The vessel cluster's note (2026-12-11) named it: the marks kept off every claimed box by moving down past it (`KeepOut.below`), which suits the top pieces that hang from the screen's top but sent a mark under the body's or the vessel's cluster plate, at the screen's foot, down below the screen's edge, and its label with it. Now a claimed box whose middle lies in the screen's lower half counts as standing on the foot (`KeepOut.onFoot`): a mark moves down past the top pieces, then up over the foot plates (`KeepOut.clear`, `KeepOut.above`, from `HudKeepOut.clear`), and a label that touches a foot plate steps up over it and goes on upwards (`KeepOut.label` with the screen's height, which `KeepOut.labels` passes). The top pieces behave as before.
- Tests (faults 3 of 3 caught: the foot plates moved down past, the label not raised, no plate on the foot): `KeepOutTest.aMarkUnderAFootPlateGoesUpOverItAndStaysOnTheScreen` (2,000 seeded screens, plates and marks: over the plate, on the screen, and a mark under the meter still goes down past it), `aLabelOnAFootPlateStepsUpOverIt`.
- Client look: not seen in a client: a fix of placement math, no text; the seeded test covers it (owner's look list: a mark behind the vessel's cluster now sits just over its plate).
- Known issues: none.

## Decisions pending (for the owner)
- None.
