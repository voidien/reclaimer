## Tests: every test hook stays off in a normal game (2026-12-01)
- **What changed:** answers n1201a-r-tests-in-jar, the owner's second pick ("add a small test now that every test hook stays off in a normal game"). The first pick, moving the tests out of the mod's jar into their own source set, is left for before the first public release, as the owner chose; nothing of it is done here.
- **The new unit test** `TestHooksOffInANormalGameTest` (in `fastTest`) finds the hooks by a rule, not a list. A hook is any mixin in the mod's mixin configs that reaches the GameTest code (`com.voidreclaimer.gametest`) or the GameTest framework; today that is the 16 `GameTest*` mixins. It checks:
  - every mixin named `GameTest*` is a hook by the rule, and every hook is named so (both ways);
  - no other game code uses the GameTest code: only the hooks may;
  - a hook on a framework class (`GameTestServer`, the batch factory, the registry and so on) acts only where tests run. A hook on a class every game runs (today `ChunkMap.save`, `ServerChunkCache.pollTask`, `LevelChunk.isTicking` and `MinecraftServer.stopServer`) has a gate in each handler: it checks for the GameTest server, or asks the GameTest code. Every method of the GameTest code a handler asks is called here, in a JVM with no test property, with each input tried (both values of a flag, ticks 0 to 239), and must answer off (false, 0, empty or null). A gate it can't call, or a handler with no gate, fails the test;
  - no test property (`void_reclaimer.gametest*`, found in the source) is set in the unit tests' JVM, so that JVM stands in for a player's game, and `build.gradle` sets one only in a run of type `gameTestServer`;
  - the chunk save hook answers "save it" for a whole chunk and for one still being generated.
- **The chunk save hook's condition** (the one the audit found without a test of all its cases) moves from `GameTestChunkSaveMixin` into `GameTestFilter.skipsChunkSave(whole)`, unchanged: every chunk on a run that skips saves, and a chunk still being generated on any GameTest run. `GameTestFilterTest.aChunkIsLeftUnsavedOnlyOnATestRun` covers every case of it.
- **Tests:** `TestHooksOffInANormalGameTest` (6 tests), `GameTestFilterTest` (21) and `TestHooksStayInTestsTest` (2) pass; the whole `fastTest` passes. No GameTest changed: the mixin calls the same condition from its new place.
- **Faults (`tools/fault.py`, 5 of 5 caught):**
  - the chunk save gate made true on any run (`skipsSaves || !whole`): "theChunkSaveHookIsOffForEveryChunk: a chunk still being generated ==> expected false but was true", and "GameTestChunkSaveMixin: GameTestFilter.skipsChunkSave[false] is true";
  - the chunk delay gate made to wait without a delay (`tick % 20 != 0`): "GameTestChunkDelayMixin: GameTestFilter.chunkTasksWait[1] is true";
  - a chunk delay fixed at 20 with no property: the same line for `chunkTasksWait[1]`;
  - `GameTestStopMixin`'s GameTest server check taken out of one handler: "GameTestStopMixin: a handler on [net.minecraft.server.MinecraftServer] that neither checks for the GameTest server nor asks the GameTest code";
  - `GameTestChunkSaveMixin` cancelling a save without asking the GameTest code: the same line for `ChunkMap`.

## Decisions pending (for the owner)
- None.
