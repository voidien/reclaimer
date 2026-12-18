## Tools: gametest-generated-match, a filter term naming a test generator's class no longer reads as matching nothing (2026-12-18, gametest-generated-match)

- The aero-leftover-ships lane found it: `tools/gametest.sh aero ShowcaseAero` ran all seven exhibit tests, every one passing, and still ended with status 3, as `VR_FILTER_NO_MATCH ShowcaseAero` said the term picked nothing. A generated test is named by its generator (`showcase_<id>`, `factory_run_<id>`), not by a method, so `WarmRuns.classOf` knew no class for it and the no-match check (`GameTestFilterCheckMixin`, `GameTestFilter.unmatched`) read only its name. Now `GameTestRegistryMixin` notes, as a `@GameTestGenerator` method registers, every test it added to the registry as its class's (`WarmRuns.noteGenerated`), so the term counts as matched; a warm server's requests (`WarmRuns.pick`) pick a generator's tests by its class the same way.
- Docs: `docs/debug-commands.md` (the `tools/gametest.sh` row).
- Tests: `GameTestFilterTest.aTermNamingAGeneratorsClassPicksItsTests` (a generator's tests take its class; the tests before it keep theirs); `tools/gametest.sh main FactoryRunGameTests` exits 0 with the fix and 3 with the mixin's noting taken out. Faults 3 of 3 caught (two unit, one tool run).
- Restart batches: `tools/restart-batch.sh main` (24) and `aero` (8) passed with it (a harness change).
- Not seen in a client: test harness only.
- Left: nothing.

## Decisions pending (for the owner)
- None.
