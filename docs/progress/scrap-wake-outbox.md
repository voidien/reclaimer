## A shell scrapped before any save keeps its issued parts after a crash (2026-11-15, tests only)
- Closes the "read from the code, no test of its own" line of "Fix: a scrapped or killed shell stays a wreck after a crash" (2026-11-11): "a shell scrapped while its wake's outbox was still there used to be rebuilt through `Wrecks.make(host, true)`, which leaves out issued parts; it is now rebuilt as the wreck it was".
- The restart pair `RestartGameTests.aShellScrappedBeforeAnySaveKeepsItsIssuedPartsAfterACrash` (X 82,800, in the CI `restart:` matrix). Before: a shell built as a starter body (`Bodies.starter()`, every part issued) is linked and woken for real, so the wake leaves its copy in the outbox, not yet made; the owner scraps it with no save between, its wreck holds all its issued parts, then the server crashes. After: the chunk is seen to hold no copy (it was never saved with the shell, so only the outbox can bring it back); the owner joins, and 60 ticks later there is one copy, a wreck, with every issued part its starter body was given, and the list still says wreck.
- **Measured** (cold run): the After half's chunk held no copy; once the owner joined, the log said "Shell ... was missing and has been rebuilt from the outbox", and the wreck had all 9 issued parts (the starter Drone's sections, its Mk I core and its Mk I thruster). The After half ran 68 ticks.
- **Seen to fail** (`tools/fault.py`): `Wrecks.scrap` without its `Links.salvaged(shell)` line (the scrap as it was before 2026-11-11) failed with "the wreck came back from the outbox (link number 1, not made) with 0 issued parts, not the 9 its starter body was given". The Before half passed under the fault, so the crash came after a good scrap.
- No game code changed.

## Known issues
- None new.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
