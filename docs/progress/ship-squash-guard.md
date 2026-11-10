## Tools: ship.sh stops a squash that undoes main (2026-11-10)
The owner's answer on the page "Stretch Calls 11-10b" (guard: yes, first). Merge `035bb364` once took the mined-rock gravity back out of main: its single commit held an older tree after a `git reset --soft` onto the wrong commit, and every check passed.

- `tools/ship.sh`: after the fetch and before merging main, it counts the lines under `src/main` that the branch removes and that main's last 20 first-parent commits before the branch point added to the same file (lines shorter than four characters are not counted). Over 50, it stops, names the files with the most, and merges and pushes nothing. `SHIP_DELETIONS_MEANT=1 tools/ship.sh ...` says the removals are meant.
- `tools/test_ship.sh`: three new cases (40 landed lines removed lands; 60 stops and names the file; 60 with the variable lands).
- Checked on real history: the incident's branch counts 260; of main's last 40 merges no other counts above 12.
- `docs/debug-commands.md`: both rows updated.

Known limit: it reads only `src/main`, so an older tree that differs only in tests, docs or tools still passes; the squash habit (reset only to `git merge-base origin/main HEAD`, then read `git diff --cached --stat origin/main`) stays.
