## 2026-11-18: the Replicator's detail box ends a cut text with an ellipsis
A known issue from the Mag Clamp recipe's look (2026-11-16, `docs/known-issues.md`): the detail box under the recipe list showed as many lines of a description as it had room for and dropped the rest without a sign, so a long description (the Helper Drone's is 400 characters; 43 of 249 are over 150) stopped mid-sentence, and a two-price recipe's Shift line took one more of its lines. The UI rule says cut text ends in "…" and shows in full on hover (`docs/design/ui.md`).

- `client/screen/ReplicatorScreen.renderDetail`: the "why not" reason (two lines at most), the description (the lines left) and a locked design's hint (five lines) each end their last line shown in an ellipsis when cut, and the mouse over a cut text's lines shows it whole in a tooltip. The row's own tooltip in the list still shows the description too.
- `client/screen/CutLines` (new, pure): how many lines show and whether the text was cut. `CutLinesTest`, seen to fail.
- `docs/design/ui.md` ("Why not") says so; the known-issues line is gone.

Client look: 2026-11-18 in the test client at GUI 3, `/vrphoto screen replicator`: the Mechanical Drill (two-price line, "Needs 5 more Carbon", inputs) had room for one line of its description, which read "A tool module that breaks asteroi...", and the mouse over that line showed the whole description in a tooltip; the Matter Harvester read the same way; the Body Blueprint's three lines fit whole with no ellipsis, and a locked design's long hint showed whole in its five lines.
