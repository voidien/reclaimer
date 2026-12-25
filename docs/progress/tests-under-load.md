## Tests: vessels named in a test, and the comet Intake (2026-12-25)
- **Vessels' names in tests:** `aVesselKeepsItsNumberThroughADock` named its vessel "Homespun", one of the names a new vessel gets by itself. A few more tests in the suite moved the numbers along, another test's vessel was "Homespun", and the dock test found that one and removed it: both failed, every full run and never alone. The four classes that named one so say "Test ..." now.
- **The comet Intake:** `CometTailGameTests.anIntakeScoopsCometDustInTheTail` guessed the tail's density and the ship's way; it now adds up what the Intake flew through, tick by tick, and holds the tank to that. Under a full run its ship also set off late and flew out of the tail's end: it is built where the comet's own path brings the tail ten seconds on, and flies as the tail comes by.
- Tests: `GameTestVesselNamesTest` (no test gives a vessel or a station a name a new one may get), the comet test.
- Seen to fail: a list name put back in `RegistryPlateGameTests`; the comet test by 2 of 2 faults. The comet test passed three runs out of three.
- Not seen in a client: tests only.
- Ref: the first landing run of `usable-answers`.
