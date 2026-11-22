## Ideas from the ThinkPad T14's 2026-11-22 stretch (2026-11-22, `ideas-1122`)
Three ideas that came up while building `block-item-tooltips`, `pseudo-locale` and the fault runs of the same stretch. Nothing is built here; they go to the owner's list at the next fold.

Seen to fail: not applicable, a docs-only note (no code, no test).

Not seen in a client: docs only.

## Ideas for the owner
- (t1122b-fault-baseline) **`tools/fault.py` could run the test once unmodified first** (2026-11-22, the T14): it reports "caught" for every fault when the test was red to begin with, so each fault script of a GameTest has to run the baseline by hand first (the `fault-bt.sh` pattern). A baseline run that stops with "the test fails before any fault" would make that part of the tool, for the cost of one run a test.
- (t1122b-replicator-what-it-is) **A Replicator description could say what one block is, apart from what a craft makes** (2026-11-22, the T14, `block-item-tooltips`): about a dozen of the 60 same-named descriptions open with a count ("Eight plates", "Four windows"), which reads wrong under one placed block, so the block tooltips are written by hand, one line each, and drift from the Replicator text. Two fields (`description` and a short `what_it_is`) would let both come from the recipe.
- (t1122b-pseudo-lang-check) **The pseudo-locale could check the lang file** (2026-11-22, the T14, `pseudo-locale`): a unit test that stretches every lang line by the tool's rule and lists the lines whose width is pinned (goggles lines at 60, block tooltips at 170, holo lines at 48) would show a line that has no room before a player's language does. `GoggleLineWidthTest` reads only the English.
