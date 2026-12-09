## Progression: the Cargo Relay opens at Dyson tier 2 once a player has been to Ruined Earth (2026-12-09, relay-unlock)

From the ideas-file plan (`create-plan.json`, `relay-unlock`; the owner's row `n1207b-relay-unlock`).
- New milestone `void_reclaimer:cargo_relay` (`Milestones.CARGO_RELAY`, order 63): `all_of` `milestone_reached` `dyson_tier_2` and `earthfall`. A recipe names one milestone, so the two-part gate is a milestone of its own; 63 is the first free order after both parts, so one check reaches it in the same pass as the later of the two.
- `replicator/cargo_relay` now waits on it (it waited on `dyson_tier_2` alone since `cargo-relay-payload`). Its advancement follows Earthfall, with the Cargo Relay as its icon.
- Its words: title "Two Worlds", hint "Reach Dense Swarm, and set foot on ruined Earth", and a short log ("Dyson Sphere: Two worlds"). A milestone must have a log (`MilestoneTextTest`), so these are drafts: row `n1209m-relay-unlock-words`.
- `docs/progression.md`, the Cargo Relay row.
- Tests: GameTest `DysonGameTests.theCargoRelayOpensAtTierTwoOnceEarthIsVisited` (the recipe names the milestone; tier 2 alone does not reach it; Earth then does). Seen to fail (`tools/fault.py`, 2 of 2 caught, in the generated JSON): the milestone's Earth part swapped for `dyson_tier_1` ("the Cargo Relay opened at tier 2 before Earth"), and the recipe back on `dyson_tier_2` ("the Cargo Relay's recipe waits on void_reclaimer:dyson_tier_2").
- Not seen in a client: the milestone's words show in the Replicator's log and the advancement screen, checked by `MilestoneTextTest` only.

## Decisions pending (for the owner)
- `n1209m-relay-unlock-words`: the new milestone's name "Two Worlds" and its log text are my drafts (story text and names are yours). Default kept until you change them.
