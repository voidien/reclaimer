## Every `ShellLinkEvent` says whether its body is a drone (2026-11-19)

The approved ideas `n1117e-link-event-drone` and the reviewer's twin `n1117h-hop-event-drone` (the owner, 2026-11-19, the ideas page), one change. An addon could tell a drone link from a shell link only by reading the player's link state.

- `ShellLinkEvent.isDrone()` (`api/event`): whether the body is one of the player's helper drones (drone takeover), not a shell; for a `Hopped`, the body hopped to. `Hopped.isLeftDrone()`: whether the body left is a drone.
- New constructors `Pre(player, shell, drone)`, `Started(player, shell, drone)`, `Hopped(player, shell, drone, left, leftDrone)` and `Ended(player, shell, reason, gone, drone)`; the old ones are kept and say false, so an addon that makes these events still builds.
- `Links` passes the flag at each post: false for a link to a shell, true for a link to a drone, the target's kind for a hop's `Pre` and `Hopped`, and the link's own (`flyingADrone`) for the body left and for `Ended`.
- Tests: GameTest `DroneHopGameTests.eachLinkEventSaysWhetherItsBodyIsADrone`: a link from a seat to a shell, a hop on to a drone and back to the shell, a wake, a link straight to the drone and a wake, heard by `TestEventListeners.LINK_DRONES` (a map of its own; the `LINK_EVENTS` lines other tests read are unchanged) as `pre shell, started shell, pre drone, hopped drone from shell, pre shell, hopped shell from drone, ended shell, pre drone, started drone, ended drone`.
- Seen to fail: 5 of 5 faults caught (`tools/fault.py`): a link to a drone's `Started` saying shell, a hop's `isLeftDrone` always false, a hop's `isDrone` always false, `Ended` always saying shell, a hop's `Pre` always saying shell.
- Not seen in a client: event fields only, with nothing on screen.
- Docs: `docs/design/extension-points.md` (the `ShellLinkEvent` rows); `docs/approved-ideas.md` drops the row (it held the twin too).
