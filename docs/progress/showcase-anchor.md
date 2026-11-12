## Showcase: the Station Anchor exhibit (2026-11-12)
The owner asked for the showcase to be updated after Station Anchor A2. The ships wing has a new exhibit at slot 8, `station_anchor` (`debug/showcase/ships/StationAnchorExhibit`): a 5 x 5 iron deck with a Station Anchor, assembled through `StationAssembly` into a small station and left uncharged. The supplies are one Creative Energy block, goggles and 64 iron blocks; the label says what to try (push it, charge it, open its screen). Its check wants one Anchor aboard, on its station, with no charge and the "reserve empty" state. `ShowcaseAero` passes with it (6 tests). Row added to `docs/showcase/ships.md`.

## Known issues: the Anchor exhibit
- Building it sends the visitor the Anchor's "reserve empty" chat line once, because a freshly assembled Anchor with no charge counts as run out (part three's rule). That is true of any new Anchor in survival too; see the decision below.
- Not looked at in the client.

## Decisions pending (for the owner)
- **A new Anchor that was never charged says "reserve empty" once when it is assembled** (`n1112c-anchor-low` on the running decisions page, second half). Kept, since it tells a new player why the station drifts. The other choice: stay quiet until it has held at least once.
