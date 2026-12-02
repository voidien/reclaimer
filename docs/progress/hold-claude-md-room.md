## Docs: room in the hold area's CLAUDE.md, and the `Holds.serverMoved` invariant in it (2026-12-02)
- From row(s): n1201g-hold-claude-md-full (the owner's Build it on the Running page, 2026-12-02)
- Closes: n1201g-hold-claude-md-full
- **What changed:** `space/hold/CLAUDE.md` was at 2,997 of its 3,000 characters, so the invariant held-server-bit's review found ("a new way the server moves a body without telling a player its position calls `Holds.serverMoved`") lived only in `docs/design/ships-and-stations.md`. It is now a bullet of its own, after the server's sweep of a move claim. The file is at 2,991.
- **Where the room came from:** no line was in a design doc word for word any more (held-client-tick-cost had reworded the file to fit its own invariant), so the row's plan of cutting only such lines gave no room. Two changes keep every fact:
  - "Physics runs before entities tick: placing by the pose in a body's own tick is exact" went: the design doc's held-bodies notes say it ("Found: physics runs before entities tick, so placing by the pose in the body's own tick is exact", `docs/design/ships-and-stations.md`, "Held bodies, spike 2").
  - "Lift a standing body clear before letting go: else its upright box is in the deck and is kicked out" joined the let-go bullet, which already named `liftClear`: "`liftClear` lifts a standing one clear first, else its upright box is in the deck and is kicked out".
- **Tests:** `ContextSizeTest` (the area cap of 3,000) through `fastTest`; docs only, no code.
- Not seen in a client: docs only.

## Decisions pending (for the owner)
- (n1202c-da-hold-claude-md-room) **Decided alone (docs layout): the room came from dropping the "physics runs before entities tick" bullet, which the design doc's held-bodies notes hold, and folding "lift a standing body clear" into the let-go bullet.** The row's plan (cut only lines a design doc holds word for word) found none left; both changes keep every fact, and the invariant needed a bullet of its own because a review caught it.
