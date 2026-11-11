## Debug: the `scene ship` ship can roll (2026-11-11)
A bug from the 2026-11-06 review: holding roll at the scene ship's Helm did nothing, with roll authority 0 in `debug helm`.
- **Cause:** the scene, not the Helm. Its eight RCS jets sat round the keel's own line and pushed straight away from it, so none had a lever to roll with. The authority was right to say 0.
- **Fix:** a stub wing each side of the keel with a jet over and under it (`debug/TestScenes.ship`). A world that already has a "Test Ship" keeps its old one: `/sable remove @e`, then `scene ship`, builds the new one.
- **Test:** `StationGameTests.theShipSceneIsReadyToFly` (aero suite) now also sits a pilot and fails unless the Helm has pitch, yaw and roll authority, read through the new `HelmTrace.authority()`. Fault-checked: without the wing jets it reads roll 0.0 and fails.
- **Seen in the test client:** holding E at the Helm, `debug helm` read roll 89.9 degrees a second, authority pitch 83, yaw 77, roll 140.
- Docs, riding along: the owner's second Colossus answer (one box, plus boxes for the arms only) in `docs/design/body.md` and `docs/design/hit-boxes.md`.
- `HANDOFF.md`: the bug is off the review list; code merges since full CI: 4.
