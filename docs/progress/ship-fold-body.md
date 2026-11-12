## Tools: a folding ship may use a note as its body (2026-11-12)

`SHIP_FOLD=1 tools/ship.sh "subject" "title" docs/progress/<slug>.md` used to pass the whole verify and then stop in `tools/land.sh` with "no file docs/progress/<slug>.md": the fold had removed the body (the T14's report). `tools/ship.sh` now copies the body outside the tree before the fold and hands `tools/land.sh` the copy. `tools/test_ship.sh` has the case (it fails with "no file" on the old script).
