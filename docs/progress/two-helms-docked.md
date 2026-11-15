## A clamp that takes a vessel with two Helms ends each command once (2026-11-15, tests only)
- Closes one more item of the reviewer's list under "n1112l: every end is told" (2026-11-12, "Known issues"): "a ship with two Helms taken by a clamp". `ship/DockingAutopilots` knows a Helm by its vessel and its place for this, but nothing tested it.
- `AeronauticsGameTests.aClampThatTakesAVesselWithTwoHelmsEndsEachCommandOnce` (aero suite, X 384,000): a vessel of a stone and two Helms, each flown by a script of its own under `faceDirection`, is slid up to a clamp with no signal and docked by hand five ticks on. The game bus is told `faceDirection docked` twice, once at each Helm, each with a Helm at the place it says it went (`getMovedTo`, two places), and nothing more ten ticks on.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`): every Helm of a vessel under one key in `DockingAutopilots.flying` (one end told, at a block that is neither Helm's), and only the first Helm aboard told ("[faceDirection docked at the first, moved to a Helm]").
- Docs: `docs/design/ships-and-stations.md`, CC item 2 PR I's `docked` sentence, names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
