## 2026-12-22: Climbing out of the main body into a parked one, on the server (`climb-in`, the overhaul's new bodies)
- A player can climb out of their main body into another of their own that stands parked. That one is the main body from then on, and the one they leave is an ordinary shell where they stood. Nothing is linked. No click does it yet: `link climb <player> [shell]` does, and the right-click is the next PR (`climb-in-hand`).
- `link/Climbs`: every refusal comes first and changes nothing (linked, seated, not a shell, not yours, an old copy or one off your list, a body docked in either, too far, too fast), then `BodySwapEvent.Pre`, then the rules once more. The body left goes into the outbox under a new id and the one entered leaves the list in one write of the player file; the shell entered goes from the world before that write, and a crash before it finds everything as it was.
- Items, charge, health, tether, effects, parts, issued marks, paint and a name tag's name stay with their body. Before this a named shell lost its name whenever its owner linked into it: `BodySnapshot` carries the name now, so a link, a hop and a crash keep it too.
- Dust: the reserve comes along up to what the new body stores, and the rest waits in the body left (`link/LeftDust`). A shell could not hold dust, so there is a new attachment, `left_dust`, on a shell, a wreck or the player's worn body, and an optional key in the saved body. An older save has neither and reads as it did, and a body with none saves as it did. It comes back at a climb back in, at a salvage as there is room (the wreck stays while dust is in it), and at a dock or a join, where it pours into the reserve as room opens.
- The view and the hotbar slot stay as they were, except in a body that turns with weight (its player looks the way it points, as after a link).
- `debug record` writes a `climb` line. `Links.Result` has five more outcomes, and climbing uses a dock's reach and most speed (`link.dockReach`, `link.dockMostSpeed`), no new config.
- Tests: `LeftDustTest`; `ClimbGameTests` (both ways round to the unit, each refusal, dust, a dock with dust, an old save, a moving deck); the restart pairs `aClimbOutlivesACrash` and `aClimbCutOffBeforeItsSaveNeverHappened`, in CI's matrix.
- Seen to fail: FAULTS_RESULT
- Not seen in a client: no click or screen yet; `climb-in-hand` looks at both ways round.

## Decisions pending (for the owner)
- (n1222y-q-climb-unlisted) A shell that is yours but not on your shell list can't be climbed into ("that is not a shell"). It can't be told from a copy a crash left behind. Default taken: refused; a link into it puts it on the list.
- (n1222y-q-climb-reach) Climbing asks what docking asks: within 2 blocks, box to box, and at most 1 block a second apart. Default taken: the dock's two config values, none new.
- (n1222y-q-left-dust-dock) Dust left in a frame, when a body docks into it or a half joins: what fits goes to the reserve at once and the rest keeps pouring in as room opens. Default taken: that, so none is ever lost or over the limit.
- (n1222y-q-left-dust-salvage) A wreck with dust left in it hands out what there is room for and stays until the dust is out too; whoever salvages it gets the dust, as with its items. Default taken: that.
- (n1222y-da-climb-hand) Climbing keeps the hotbar slot you had picked, not the one the parked body was left with. Default taken: keep yours.
- (n1222y-da-climb-name) A name tag's name stays with its body while you wear it, and through a link. Default taken: kept.
