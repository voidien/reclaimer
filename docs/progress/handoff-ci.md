## The full CI on 846e8833 is green in 841 s, and a built idea leaves the backlog (2026-11-12)
- The coloured lights PR (i008) added a block-state property to two existing blocks, which is a change to saved data: the owner's rule of 2026-11-12 runs the full CI straight after such a merge. It ran on `846e8833` on the Omen: the build and unit tests, the tool tests, datagen up to date, both GameTest suites with real chunk saves, and the restart tests in two lanes: green in 841 s. `HANDOFF.md` says so, and its merge counter is 0 again.
- The CI only makes fresh worlds, so no world saved before the change was loaded. What stands in for that is the lights GameTest that reads an old lamp's and strip's tags through `NbtUtils` and through the chunk codec (`BlockState.CODEC`). Not checked: how Sable stores a ship's blocks (the reviewer could not read it, nor may we).
- (i048), a readout of the Helm's steering, was already built as `debug helm` (`debug/HelmTrace`, commit `fff7e9af`): its line is gone from `docs/approved-ideas.md`.

## Decisions pending (for the owner)
- None.
