## Docs: the last unlisted enums are fixed sets
- **Why:** the repository review of 2026-11-06 found enums missing from "Fixed sets" in `docs/design/extension-points.md` (`CLAUDE.md`, "Extensibility", rule 2). The outcome enums were listed earlier that day; this lists the rest.
- **Done:** four more outcomes on the outcomes line (`ShellRecovery.Result`, `BodyRules.Check`, `ReplicatorLogic.QueueResult`, `SpireBlockEntity.Start`), and lines for the screens' requests to the server (four payload enums), the helper drone jobs' steps (six), `SensorPulse.Strength` and `AsteroidBody.Size`, `SkyEra`, `HoloDisplay.Mode` (a decision pending) and the two Jade provider singletons.

## Ideas for the owner
- **A `/void_reclaimer debug stations` readout** (from the end of the 2026-11-06 stretch): each station heart (Core or Anchor), its name, blocks against its maximum, its Replicator speed and the distance to you. A2 and the "fastest station sets the speed" rule are checked by hand today.
- **Guard `ShipKeeper`'s event posts** (`ShipKeepMovingEvent`, line ~90; `ShipRestedEvent`, line ~105) the way `ShipSweeper.ask` guards the hit event: an addon listener that throws would stop the keeper's tick for every ship. Skipped on 2026-11-06 because `ship/motion` changes need the fuzz and a review.
- **A test that our own registries never use `byNameCodec()` in data codecs:** it reads a bare id as `minecraft:`, which is how the milestone criterion type broke. `ModCodecs.byName` (landed with `milestone-type-id`) reads a bare id as ours.
- **A unit test that every enum is listed under "Fixed sets"**, like `DebugCommandsListedTest` for debug tools: 30 enums were found unlisted on 2026-11-06 and listed by hand in `docs/design/extension-points.md`.
- **Test a neighbour rule by swapping in another block, not by breaking one:** the portal's `updateShape` fault was not caught at first, because breaking a frame block takes every pane whatever the check says. Worth a line in the `gametest` skill.

## Decisions pending (for the owner)
- **The Station Anchor has no chest. This differs from your answer of 2026-11-06** ("a 9-slot chest, plus the hold", under "The owner's answers for the repo review"): A1 landed without one, and the plan is for the Anchor's screen to show its charge in A2. Say if the 9-slot chest should come back; adding it later keeps saves loadable.
- **Every station bonus counts at a Station Anchor:** Helper Drones charge near it and an Uplink Seat gets its range and charge rate, as at a Core. Only the Replicator speed and the size differ ("Station Anchor A1, PR 2").
- **The fastest station in range sets the Replicator's speed** when an Anchor and a Core are both near.
- **An unnamed Anchor's station is called "Outpost"** (a Core's is "Station"), so the two read apart on the HUD.
- **A plain right-click on an Anchor shows a status line**; only sneak-use assembles, as at a Core.
- **`HoloDisplay.Mode` is listed as a fixed set** (text, readout, model, body, globe, ship, map). Each mode needs its own renderer, so a registry would need a client-side renderer hook too. The other choice is a registry so addons can add display modes.
