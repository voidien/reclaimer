## UI 4.6b answers: JEI shows every recipe in creative and refreshes at once (2026-11-07)
- Plan step 4.6b, the owner's answers of 2026-11-07 on the decisions page ("Locked recipes hidden, in creative too" and "Checked once a second").
- **Creative shows everything:** in creative, JEI shows every Replicator recipe, locked or not; back in survival the locked ones hide again. The Replicator itself still shows a locked design as "???" in creative. The rule is `LockedRecipes.hides(creative, unlocked)`.
- **At once:** a recipe shows on the tick its milestone reaches the client, no longer up to a second later. Each client tick the plugin compares the player's milestones (from the Replicator's synced data) and the game mode with the ones JEI's hidden set was last brought up to date for (`LockedRecipes.changed`/`seen`), and asks JEI only when one changed. A sync brings a new list, so an unchanged one is skipped by reference, and a job's sync with the same milestones costs one list comparison.
- `docs/design/replicator-and-tools.md` also drops the stale "There is no JEI recipe transfer" sentence, since 4.6e wired "+".
- **Tests:** `LockedRecipesTest` gains `anUpdateIsDueOnlyWhenTheMilestonesOrTheGameModeChange` and `creativeShowsEveryRecipe`. Fault-checked: ignoring creative in `hides` and ignoring the game mode in `changed` each fail a test.
- **In-game checklist:** in survival with Structural Lattice revoked (`milestone revoke @s void_reclaimer:dyson_tier_3`), R over a Core Mk IV shows nothing. `/gamemode creative`, and R shows its Replicator recipe ("Unlocked by: Structural Lattice"). Back in survival it is gone again. `milestone grant` it, then straight away R over the Core shows the recipe while the milestone's toast is still up.
- Seen in the client: all four, as above.

## Decisions pending (for the owner)
- **No new packet** (made without the owner; the answer said "at once, with a new packet on unlock"): a milestone already reaches the client in the Replicator's synced data on the tick it is reached, so JEI now checks that data every tick instead of once a second. A packet of its own would carry the same news a second time. It refreshes as soon as a packet would.
- **Creative shows everything in JEI only** (made without the owner): the Replicator's own list still shows locked designs as "???" in creative.
