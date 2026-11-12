## Tests: a recipe gives a shell of a datapack chassis (idea i122, 2026-11-12)

The owner's yes to idea i122. A Replicator recipe could already give a Remote Shell with a `shell_body` component, but nothing
documented or tested it. The test pack now has `replicator/tripod_shell` (a Drone Shell item with `shell_body` set to the pack's
tripod), and `docs/design/extension-points.md` says how to write one beside the component's row. No game code changed.

Tests: `RemoteShellGameTests.aRecipeGivesAShellOfADatapackChassis` (main suite, at 149,800 / z 1,200): the recipe is queued, the job
ends, the delivered item still carries the component, and it unfolds into the tripod. Fault check, caught: the recipe naming another chassis ("the delivered shell is of void_reclaimer:mech").

Riding along (idea i128, docs only): the `gametest` skill now says to fault a neighbour rule by swapping in another block, not by
breaking one.

Idea i081 struck as already done: `aSignalMapperShowsTheSeatAndTheRelays` now sets the level's other relays aside before it reads
the map, and `tools/gametest.sh main Relay` passes (18 tests, 2026-11-12), the run that used to fail.
