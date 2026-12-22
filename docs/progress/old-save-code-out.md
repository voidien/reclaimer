## 2026-12-22: The code for old body saves goes (body overhaul, step 9: `old-save-code-out`)
- **Gone:** a body saved as a frame with parts per kind no longer reads (`BodyMigration.fromFrame` and the `frame` and `parts` fields of `BodyData`), the items' old names `drone_frame` and `mech_frame` are no longer aliases, and a body is no longer saved with a `format` number, which nothing read. No old save is carried over (the owner, 2026-12-22).
- `BodyMigration` was then only the basic sections of each built-in chassis, so it is `body/BasicSections` now.
- **What still loads:** a saved body whose chassis has gone. Its pieces are handed back when the game knows them, and kept as saved with their sockets, and written back, when it does not. What is left is an empty Drone frame with no core and no thrust, so its player can't fly: the next branch, `gone-body-starter`, gives them a body to go on in. A part, a docked body or a Blueprint's part from a gone mod is kept as before.
- Old-save code of other things is not touched (a Replicator job's single result, the goggles, the Mass Driver): the brief is the bodies'.
- Tests: new `BodyGameTests.aBodyWhoseChassisIsGoneStillLoads`. `SectionCareGameTests.aBlueprintReadsARenamedPartUnderItsNewName` makes two old names of its own, since the mod has none; `AliasTargetsTest` holds its pattern with a written alias for the same reason. `BodyDockedTest.aBodySavedWithNothingDockedReadsSo` replaces the one of the older format.
- Test deleted, about the old saves themselves: `BodyGameTests.preSectionBodiesMigrate`.
- Run: `compileJava`, `compileTestJava` and `fastTest` on this branch; `runData` on it changed nothing. Both GameTest suites whole, once, on the top of the stack (`gone-body-starter`, with every branch below in it): main 2,768 passed, aero 371 passed. Not run yet: the restart tests, on any branch of the stack (`gone-body-starter`'s note lists them).
- Seen to fail: the login no longer fitting the body to its layout and unread sections dropped (`aBodyWhoseChassisIsGoneStillLoads`), the registry's aliases not followed (`aBlueprintReadsARenamedPartUnderItsNewName`), an alias to an item that is not there (`AliasTargetsTest`), a docked body not read (`BodyDockedTest`).
- Not seen in a client: nothing a player sees changed.
- Left: nothing.
- Known issues: none closed, none new.

## Decisions pending (for the owner)
- (n1222z-q-body-save) A body saved before sections (a frame and its parts) reads as an empty body and its frame item as unknown: no old save is carried over, as answered. The save also has no `format` number any more; one can come back when a change needs it, since a save without it is from now. The other way is to keep the number.
