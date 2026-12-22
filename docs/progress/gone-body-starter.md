## 2026-12-22: A player whose own body can't be read goes on in a new Drone (body overhaul, step 9: `gone-body-starter`)
- **What was wrong:** a body whose core section names a chassis that has gone, or is an item that has gone, loaded as an empty Drone frame: no core, no thrust, no part it would take. Its modules came off and were let go in space. The review of the old bodies' branches found it.
- **Now** (`link/GoneBodies`, `Bodies.coreGone`): as the player logs in, wakes or undocks, such a main body is left parked beside them, on their list of shells, whole and as it was saved, modules included, and they go on in a new starter Drone, fully charged. It is itself again when its mod or datapack comes back. The hotbar, armor and offhand stay with the player, and the rows a Drone does not open stay with the old body, as at an undock. One chat line says so.
- The leaving is an undock's: in the outbox and on the list first, then in the world, then the save. That took a few lines, so nothing is handed over as waiting items.
- **No loop:** the rule asks only whether the body worn can be read. After it the player wears a Drone, so a second login leaves no second body; and if the starter Drone itself could not be read it does nothing.
- A body of which nothing was read or kept (one saved before there were sections) is not parked: there is nothing in it.
- **A frame that has gone with a body docked in it** is undocked from: the player goes on in the docked body, and the frame stays parked whole.
- **A shell that has gone** takes no link and no hop (`Links.Result.BODY_UNREADABLE`), so nobody ends up in one. A player who was flying one as it went wakes at their next login, and it stays where it was.
- `BodySnapshot.fitted` and the login no longer fit such a body to the Drone's layout, which is what took it apart.
- Tests: new `GoneBodyGameTests` (6); `aBodyWhoseChassisIsGoneStillLoads` moved there from `BodyGameTests` and now asks that the player can fly and that every piece and module is in the parked body and nowhere else.
- Run: `compileJava`, `compileTestJava`, `fastTest`; `runData` (five lines of `en_us.json`). Both GameTest suites whole: main 2,768 passed, aero 371 passed.
@RESTART@
- Seen to fail: the login fitting such a body to the Drone's layout, unread sections dropped, nothing done for the player, a snapshot fitting it, the wake not asking, a link and a hop let through, a login in a gone shell taken for one in the main body, the docked body left in its gone frame, the undock not asking, the far rows copied instead of moved, no chat line. 12 of 12 caught.
- Not seen in a client: the four chat lines and the refusal's words, read only in the tests and the language file.
- Not tested: the line for a body with nothing in it, a starter Drone that can't be read (it would take the game's own Drone Hull away), and a crash between the leaving and the save (the undock's own order, which `aDockAndAnUndockOutliveACrash` holds).
- Left: nothing.
- Known issues: none closed, none new.

## Decisions pending (for the owner)
- (n1222z-q-gone-body-drone) A player whose own body can't be read any more (its mod or datapack is gone) goes on in a new starter Drone, and the old body stays parked beside them, whole, until it can be read. A shell that can't be read refuses a link. Before, they stood in an empty frame that could not fly, and its modules drifted off. The other ways: the pieces are kept with the player instead of parked, or nothing is given and the player waits for the mod.
