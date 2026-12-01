## Tests: the addon mass GameTest checks its own block is listed, not the count of every loaded one (2026-11-30)
- **What changed:** `MassPullGameTests.anAddonsPulledMassPullsItsVesselHeldToOneBlock` failed once in w21's verify on top of 40fce9a9d: "add and remove do not list and unlist it: ... 2 mass blocks loaded, 3 with it, 4 after". It counted every mass block deep space has loaded (`MassPull.blocks`) before `PulledMass.add`, after it and after `PulledMass.remove`. The other tests of batch `mass_pull` load and unload their own mass blocks in those same ticks, so the count moved on its own: two more were loaded between its add and its remove. The test now asks whether its own block is in `MassPull.loaded` after the add and gone after the remove. The counts stay in the failure text.
- **Tests:** test-only. `tools/fault.py`: with `MassPull.remove` leaving the block listed, the test fails on its list check (1 of 1 caught; the baseline run before it was green).

## Decisions pending (for the owner)
- None.
