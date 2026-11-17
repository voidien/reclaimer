## Decision pages: ids carry the machine and the batch, and answered lines their id (p1116-answered-ids, p1116-row-letters)
- `tools/decision-page/build.py` refuses a row id that is not the machine's mark (`n` the Omen, `t` the T14), the month and day, a batch letter and a slug (`n1116z-batch-readouts`, `t1116a-cable-price`), so two machines' rows never share an answer. A page made before the rule, whose rows are `p1116-line-width` or `b1116-tools`, builds with `"legacy_ids": true` in its JSON. The live Running page (v181) builds as it is: its 4 open rows already have the form.
- `build.py answer` starts the answered line with the row's id in `<code>`: `<code>n1116a-box</code> A miner's reach is a box: <b>Keep: a box</b> Kept as built.`, so a grep for an id the notes cite finds the answer. Lines answered before keep their words.
- The `decision-page` skill says both.
- Tests: `tools/decision-page/test_build.py`, one new (two good ids, five bad ones, each also accepted with `legacy_ids`) and the answered line's id; the fixture's ids take the new form; all 8 pass. Seen to fail, by hand: without the id check the new test failed; without the id in the answered line the answer test failed.
- Tools and the skill only.

## Decisions pending (for the owner)
- **A page made before the id rule builds with `"legacy_ids": true`** (mine, 2026-11-16, Running page row `n1116z-page-old-ids`): the other choice was to check only rows added from now on, which `build.py` cannot tell apart. Default: as built.
