## 2026-11-18: a player who joins after a Monolith rose gets the "Standing" log
A known issue from i068 (2026-11-12, `docs/known-issues.md`): the first Data Monolith to rise gave its log, "Standing", only to the players online at that moment, and its milestone's criterion is `never`, so a player offline then, or a world whose Monolith rose before the log was added, never got it.

- `monolith/MonolithMilestone`: on joining, a player gets the log when any level's list of Monoliths (`Monoliths.of`) has one marked raised (`anyRaised`, which reads each list with `getExistingDataOrNull`, so a level with none is not given an empty one). A raised Monolith notes itself on that list as it ticks, so an older world has the mark once its Monolith has ticked.
- GameTest `MonolithGameTests.aPlayerWhoJoinsAfterAMonolithRoseGetsItsLog` (batch `monolith_standing_late`): a raised Monolith's row on Earth's list, off the planet in no sector, and a player who joins then has the log. Seen to fail without the join check. `aMonolithRisingGivesEveryPlayerItsLog` now takes the log away from its new player first, since a Monolith another test raised in the world gives it on joining.
- `docs/design/earth.md` (PR 2, raising it) says so; the known-issues line is gone.

Not seen in a client: no screen or text changed; the log's toast shows on joining as it does when the Monolith rises.
