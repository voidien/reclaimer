## Debug: `debug spin` (2026-11-10)
The owner's yes on the page "Stretch Calls 11-10c" (read and set). `debug spin` reads the spin of the vessel you are in, or the nearest within 64 blocks, and the spin gravity where you stand; `debug spin <rate> [x|y|z]` sets it turning about one of its own axes (its up when none is named), replacing whatever spin it had and leaving its drift.

- `debug/SpinReadout` (`pick`, `lines`, `set`), the command in `ModCommands`, the row in `docs/debug-commands.md`.
- Test: `SpinGravityGameTests.debugSpinSetsAndReadsAShipsSpin` (X 336_000): a deck at rest reads "not turning"; set to 0.6 over a spin of 0.3 it turns at 0.6 about its own up; the readout's pull is `SpinFields.pull`'s; set about x it turns about x; the nearest vessel is taken from 30 blocks and none from 200. Faults caught, two of two (a set that adds to the old spin; a nearest with no limit).
- No saved data, no packet, no extension point.
