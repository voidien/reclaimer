## Debug: `debug lookups` says which thread asked (2026-12-03, lookups-thread)
- From row(s): n1201d-lookups-thread (answered Later; built under the standing yes for read-only debug aids when a stretch runs out of approved work, owner 2026-11-16: the UI redo's next step, the Control Panel, waits on its calls `n1203d-cp-*`)
- Closes: n1201d-lookups-thread
- **Why:** a lookup of a Sable plot chunk made off the server's main thread (a CC computer's, a mod's worker, the client's) is the kind most likely to race a plot's change, and the trap's list named only the method.
- **What changed:** `debug/LookupTrap.asked(caller, main)` marks each caller with the thread that asked, read on that thread: " (main)" for the server's main thread, " (other thread)" for any other. A lookup through the chunk's future that another thread asked is marked when it asks, not when the main thread answers. The same caller asking from both threads is two lines. Its row in `docs/debug-commands.md` says so.
- **Tests:** `LookupTrapTest.aCallerIsMarkedWithTheThreadThatAsked` (the two marks, and after "the game alone"); `LookupTrapGameTests.aLookupThroughTheChunksFutureIsCaughtFromEitherThread` now checks the main thread's lookup is marked (main) and the other thread's (other thread), once.
- **Seen to fail:** 3 of 3 faults caught, each failure read (`tools/fault.py`): every caller marked (main) (the unit test), the future's other-thread asker marked as the main thread (the GameTest: "the other thread's lookup was not marked (other thread)"), and a direct lookup left unmarked (the GameTest: "the main thread's lookup was not marked (main)").
- Not seen in a client: a server command's text, read through the GameTest.

## Decisions pending (for the owner)
- (n1203e-da-lookups-thread) Decided alone (a debug aid): `debug lookups` marks each caller "(main)" or "(other thread)", built from an idea answered Later under the standing yes for read-only debug aids. Why: read-only, touches no save; the same caller from two threads shows as two lines, so a worker's lookup is never folded into the tick's count.
