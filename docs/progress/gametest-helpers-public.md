## Tests, GameTest helpers used across classes become public (2026-12-04, gametest-helpers-public)
- Idea 3, step 2 of the GameTest split (lane C, stack 1). Visibility only: 277 declarations in 53 files gain `public`, and nothing else changes (each changed line differs from the old one by the word `public ` alone).
- The eight package-private harness classes (TestPlayers, Rigs, TestGrids, ChestRead, HeldDecks, KeptHandlerChecks, MenuFuzz, RestartTests) are public, with every member that was not private, nested types and their members included: they exist to be used by the tests, and a class moved into an area folder needs them across packages.
- In every other class under `gametest/`, a member another file there names (`Cls.name`, `Cls::name`, `Cls.Nested.name`, `Cls.CONSTANT.method()`, or an existing static import) is public, and so is a nested type another file names, with its members. Read from the sources by a script (comments and strings left out), not by hand; references from the unit tests and the mixins were not counted, as those classes stay where they are.
- No `import static` added anywhere (GameTestStaticsTest reads qualified calls). Later move PRs may widen more where the compiler asks, and say so in their notes.
- Tests: compileJava, compileTestJava and fastTest green. The GameTest suites run unchanged at stack 1's top (restart-batch and verify all there).
- Seen to fail: no fault applies (visibility only).
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204r-da-gametest-helpers-public-1: public helpers rather than one big rewrite of the harness; later moves may widen more, each saying so in its note.
- Decided alone, yours to undo: n1204r-da-gametest-helpers-public-2: plain class imports only, never `import static`, so the checks that read qualified calls keep seeing them.
- Decided alone, yours to undo: n1204r-da-gametest-helpers-public-3: the eight harness classes open every non-private member, not only the ones called today, because a test's next helper call should not need a visibility PR.
