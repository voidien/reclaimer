## Debug tools: orbit-shell-take, `scene orbit shell take` links you into the scene's shell on the moving deck in one command (2026-12-18, orbit-shell-take)

- `/void_reclaimer scene orbit shell [30|60|120] take` (backlog n1201s-scene-orbit-shell-take): builds the orbit scene, sets the Mech shell down on the deck as `scene orbit shell` does, then takes it over at once through the real link (`Links.requestLink(player, shell, ...)`, the queue `link force` uses, run at the end of the tick with every check `Links.link` makes); chat says the result. No gameplay code changed: `debug/OrbitScene` (`Ride.take`, `parkAndTake`, `park`) and the scene branch of `command/ModCommands` only.
- Docs: `docs/debug-commands.md` (the scene row and "Test scenes"); the item left `docs/debug-tools-backlog.md`.
- Tests: `OrbitSceneRideGameTests.theOrbitSceneShellTakeLinksThePlayerIntoItsShellOnTheMovingDeck` (aero): linked into the scene's shell (its row on the list, no scene shell left standing), held standing where the shell stood on the 30 deck, off the view, still after 100 ticks of orbit, placed where its hold has it.
- Not seen in a client: a debug command; the chat lines are debug text.
- Old wording: none.
- Left: `scene orbit hole shell take` (round a real hole) is not built.

## Decisions pending (for the owner)
- (n1218h-da-oshell-path) The take goes through `Links.requestLink(player, shell, ...)` (the queued link `link force` uses, ending in `Links.link`) rather than `link reach` (`ShellReach`): the shell stands loaded beside the deck, so the reach lookup would add nothing, and the link's checks all run. Debug tool, decided alone.
- (n1218h-da-oshell-scope) Only the test hole's orbit scene gets `take`; `scene orbit hole shell` does not yet, to keep the PR to the backlog item. Debug tool, decided alone.
