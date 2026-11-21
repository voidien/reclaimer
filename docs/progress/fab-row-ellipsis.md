## The Fabricator's list cuts a long name with "..." (2026-11-21, `fab-row-ellipsis`)
Found in the first-hour pass, part 4 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). The Fabricator's recipe list cut a name too long for its row at the last letter that fitted, with no mark: "Heavy Weighted Pressure Plate" showed as "Heavy Weighted Pressur". The Replicator's rows end a cut name in "...". Now the Fabricator's do too.
- **`FabricatorScreen`:** a row's name goes through `CutLines.fit` (pure, tested in `CutLinesTest`), in the same room as before: the row less its icon and its star, or its order count. The row's tooltip still has the whole name.
- `docs/design/ui.md`, "The Fabricator's views and patterns", says so.

Tests: none new. What no test sees: that the row calls `CutLines.fit` (one line, read in review, and seen in a client).

Client look: (`debug screen fabricator`, 1280 x 720 at GUI scale 3, search "heavy") the row reads "Heavy Weighted Pressu..." beside "Heavy Cable Hub" and "Heavy-Duty Fuse (10 kW)", which fit whole.
