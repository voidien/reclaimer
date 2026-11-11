## Natural gravity: under a tenth of a rock left, its field ends (2026-11-11)
The owner's answer on the running decisions page (`g-hollow-rock`): "Under a tenth left, the field ends". Before, a rock mined down to its core still counted as a field at 1/128 of its pull.

- `NaturalGravity.left`: a share under `END_SHARE` (0.1) is 0, so the field ends and a body walking on the rock floats free. Blocks put back past a tenth start it again. A rock seen less than half keeps what it had, an ended one too (it used to come back at 1/128).
- Unit tests in `NaturalGravityTest` (a bare core, 12 and 13 of 128 samples, an ended rock on half a look); fault-checked.

## Decisions pending (for the owner)
- **The tenth is a constant** (`NaturalGravity.END_SHARE`), not config (taken alone): the answer gave the number.
