## 2026-11-17: held bodies 6.2, the first steps written down
Big bodies aboard, step 6.2 (`docs/design/hit-boxes.md`, item 12), comes after drone takeover in the owner's order. Its two PRs are now written down, docs only. First the Frigate: `.parking()` on the `ship` size class, the 6.1b test's "a Ship is never taken" check moved to the Titan, and a new parking GameTest on a deck big enough for the Frigate. Then the Titan and its drive half, which shares its size class, with a split and a join while parked to try first.
Not seen in a client: docs only, nothing in the game changes.
