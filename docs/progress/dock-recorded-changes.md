## dock-recorded-changes: docking a vessel no longer leaves block changes for the next placing to tell (2026-11-28)

The first item of `HANDOFF.md`'s Next list (the owner, 2026-11-27): find which use leaves a stale block change behind. It was not a use at all, so the list's "a use that did not succeed" was wrong. NeoForge records the block changes an item use makes (`Level.capturedBlockSnapshots`, recording while `captureBlockSnapshots` is on) and tells them with that use's placing event; `CommonHooks.onPlaceItemIntoWorld` empties the record at the end of every use. Create Aeronautics' disassembly (`SimAssemblyHelper.disassembleSubLevel`, whose block move turns the recording on while it runs) leaves what it recorded there when it is called outside a use. Our Docking Clamp calls it from its block entity's tick (`DockingClampBlockEntity.dock`, here through the ring-scene GameTests), and the Helm's top, set to air at the vessel's old plot, was then told as part of the next block anyone placed in the level: the multi-block event that misled the far screens list (`far-screens-multi-place`). Found with a throwaway probe (a stack trace at every change recorded while no use was under way, never merged); no Sable source was read, only the names in the trace.

- **`ship/RecordedChanges`** (new). `isolated(level, work)` runs `work` and takes away the changes it left recorded, unless a use was already recording, in which case they stay for that use to tell, as NeoForge would have them. And at the end of every server tick (lowest priority), a level that is not recording but still holds recorded changes has them dropped, whoever left them, with a debug line (`[ships] N block changes left recorded with no item use in DIM, first POS, dropped in game tick T`).
- **Both our calls into the disassembly run isolated:** `DockingClampBlockEntity.dock` and `StationAssembly`'s disassembly.
- **Tests.** `RecordedChangesGameTests` (main suite, batch `recorded_changes`): work run isolated with no use under way leaves nothing recorded, and inside a use the change is kept and the recording stays on; a change left recorded with no use is gone a tick later. `StationGameTests.aPilotStaysInTheChairThroughDockingAndRelease` (aero suite) now also checks that docking leaves no change recorded.

Faults caught: 4 of 4 (the clamp's call not isolated: the aero docking test failed, "docking left 1 block changes recorded"; the tick's drop turned off; `isolated` not taking the changes away; `isolated` dropping a use's own changes: the main tests failed each time).

Not seen in a client: nothing a player sees changed.

## Decisions pending (for the owner)
- None.

Known issues: what code we do not call leaves recorded (another mod's disassembly outside a use) still reaches a placing later in the same tick, a Deployer's say, until the tick's end; the line in `docs/known-issues.md` ("Tests and tools") that said the source was not found now says that instead.
