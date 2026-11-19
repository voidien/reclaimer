## 2026-11-19: the silicate start rechecked from the code
One more `docs/known-issues.md` line marked "not rechecked" was read against the code on main on 2026-11-19: the silicate start (Phases list). Both of its points are still true. Docs only.

- **The starter nebula is still off by default:** `StarterNebula.RULE` registers the game rule `voidReclaimerStarterNebula` with `BooleanValue.create(false)`, and `DustFieldSeed` reads it only when a world is first made.
- **Scaffold still needs silicate:** the generated recipe `recipe/replicator/scaffold.json` costs 8 `void_reclaimer:silicate` for 8 Scaffold, at the Awakening milestone.

The line keeps its "Revisit after play-testing": how long the flight really is needs a playtest, not the code.

This PR also folds the notes left after the 2026-11-18 stretch's last fold (`known-issues-recheck-5`).

Not seen in a client: docs only, nothing in the game changes.
