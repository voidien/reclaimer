## GameTest spots: a level is known by what it holds, not its name (2026-11-14)
`GameTestSpotsTest` filed a spot by the level argument as written, so `space` (from `TestPlayers.deepSpace(helper)`) and a call naming no level (deep space) counted as two places, and a clash between them went unseen: print-rewind's two Swarm tests shared a spot that way. Now a call's level is read from the local it names (a `ServerLevel` or `var` set in the test before the call): one holding deep space (`deepSpace(`, `DEEP_SPACE`, a `space(` call) is deep space, as is the name `space`; one holding Ruined Earth (`RuinedEarth.DIMENSION`, an `earth(` call) or named `earth` is Earth; anything else keeps its name. Fixture test `aLevelNamedByItsValueIsThatPlace`.

It found one real clash: `DebugReadoutGameTests.theLogisticsOverlayListsAStoppedMachine` and `aShipsBlockIsReadWhereTheShipIs` both at (93_400, 300, 0) in the default batch, one placing a shaft where the other builds a deck. The logistics test moved to (93_400, 300, 600). Seen to fail with `tools/fault.py`: with the old level expression the fixture test fails, and with the old spot back the clash is reported.

## Decisions pending (for the owner)
- None.
