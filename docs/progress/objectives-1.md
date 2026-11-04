## Objectives, part 1: what's next, and its numbers
- `replicator/MilestoneProgress` and `replicator/Objectives` (pure, unit-tested in `ObjectivesTest`): the next three milestones (not reached, prerequisites reached, no discoveries), each with a share from 0 to 1 and a line with the real numbers, an "all of" averaged with its first unfinished part shown. Lines for every built-in criterion type; others read "Keep going".
- The server sends them (`ObjectivesPayload`) after each milestone check when they change, and afresh after a login (`ObjectivesSync`); the client keeps them in `ClientObjectives`. The Logs tab's panel comes in part 2.
- Dimension names: Deep Space, Ruined Earth.
- Tests: `ObjectivesTest`; `ReplicatorGameTests.theObjectivesAreTheNextMilestones` (First Dust first, then First Structure; the payload survives the wire). Fault-checked.
