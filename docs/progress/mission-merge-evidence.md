## Tools, Mission Control knows every merge, the last green full test run and each merge's test and client-look evidence (2026-12-04, mission-merge-evidence)

Round 3, shared evidence (reading side of `ci-post-result`), in `tools/mission/collect.py` and `glance.py`; no page change:

- **`merge_log(repo)`.** `git log TIP --first-parent --merges` over all history, kept in memory until origin/main moves (one `git log` for any number of collects on one sha). Each merge carries `sha, time, subject, slug` and its plain `title` (`sections.title_of`, with every slug the log names known to `title_plain`); `by_slug` maps a slug to its newest merge. `main_history` is unchanged and still feeds the timeline.
- **`last_green_ci`.** Three sources, each a candidate only when its commit is an ancestor of origin/main: the run log (`tool ci`, `suite all`, `ok`; a run that skipped the restart tests is `all-no-restart` and never counts), `HANDOFF.md` at origin/main read with `ci_due.LAST_RUN` (imported), and inbox events of kind `full-ci` that passed and carry a hash (`ci-partial` never counts). The newest by ancestry wins (commit time when neither holds the other). A newer failed full run is `last_red`. The winner is recorded as `sources.last_full_ci` with a plain line, "The last full test run passed on 4 December (from the run log)".
- **CI sets.** `ci_sets` gives the first-parent merges up to the green run and the ones waiting after it, cached by the pair of shas. The pipeline carries `green` with `waiting` as a count and a list; `glance.ci_health` gets `green.text_waiting` ("3 merges waiting for the next full test run"), and with no run-log record the green run stands as the last result.
- **Evidence for each shown merge** (the pipeline's 15, cached by sha): `ci` green, waiting or unknown; `player_text` by ship.sh's file rules (lang file, lang provider, `client/hud`, `client/hold`, `client/screen`); `look` seen, not seen, missing or n/a. The line is searched in the note at the branch tip, else the note's last version on the branch (a fold deletes it), else the lines the merge adds to PROGRESS.md under the slug's heading; a merge before 2026-11-13 is n/a, and so is one with no player text and no line.
- `docs/debug-commands.md`: the collector's row names the new fields.

Tests (`tools/test_mission_collect.py`, class `MergeEvidence`, in a temp repo): a merge before the green run is green and one after is waiting; the bold HANDOFF line is read; a newer HANDOFF hash beats the run log and the other way round; a newer posted green wins, a red post never does and is `last_red`; a hash off main never counts; `all-no-restart`, a partial post and a failed run never count; a note with "Client look:" is seen, "Not seen in a client:" is not seen, a silent one with player text is missing; a deleted note is read from the branch; a fold's PROGRESS.md lines are seen and another slug's heading is not; before 11-13 is n/a; ship's file rules; two collects make one `git log`; plain titles; the snapshot's green run and `ci_health`. Faults (`tools/fault.py`, each failure read, all 8 caught): any result counted as green; the ancestor check dropped; the fold fallback dropped; the suite check loosened to `all*`; the 11-13 cut dropped; the log cache dropped; the HANDOFF source dropped; a red post counted green.

Not seen in a client: no page change; the fields reach the page in later steps.

## Decisions pending
- n1204p-da-mission-merge-evidence-1: the full merge log is read once for each sha of origin/main and kept in memory, so a collect costs no extra `git log`.
- n1204p-da-mission-merge-evidence-2: HANDOFF.md is read with `ci_due.LAST_RUN`, imported, so the one pattern that `tools/ci_reset.py` writes is the one read.
- n1204p-da-mission-merge-evidence-3: only a full-scope green run that is an ancestor of origin/main counts, so a partial run or a commit that never landed cannot stand for a passed run.
- n1204p-da-mission-merge-evidence-4: player text is decided by ship.sh's file rules, so the page and the ship warning agree.
- n1204p-da-mission-merge-evidence-5: client-look evidence falls back to the branch's last note and then the fold's PROGRESS.md lines, so a folded merge still shows what it said.
- n1204p-da-mission-merge-evidence-6: the evidence is added to the pipeline's 15 newest merges only, so the page pays git calls for what it shows.

## Known issues
- None.
