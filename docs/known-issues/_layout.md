# Known issues

The open known issues of Void Reclaimer, by area. One line per issue.

<!-- count -->

- **Built, never edited (the owner, 2026-11-28):** `python3 tools/known_issues.py` writes this list from `docs/known-issues/`, one file per issue, so two branches that each fix or add one never edit the same lines; `tools/verify.sh` fails a list the files don't make, and `tools/ship.sh` builds it again after merging main. The build puts a link to its file at the end of each line, after where it came from.
- **A PR that fixes one** deletes its file in `docs/known-issues/` and says so in its `docs/progress/<slug>.md` note; one that narrows it edits the file.
- **A new known issue** goes in the PR's progress note as before, and also as a file `docs/known-issues/<slug>.md` (a second in one PR: `<slug>-2.md`): its first line `area: ` and its area's heading as `docs/known-issues/_layout.md` has it, a blank line, then the issue as one paragraph, ending as every line does with `(<slug>, <date>)`.
- **Optional fields (n1130y-ki-waits-line):** right under an issue file's `area:` line, before the blank line, it may carry `status: ` and one of `open` (the default), `narrowing` (part fixed or being cut down), `blocked` (it waits on something outside the code) or `answered` (the owner answered it, Later or Keep); `waits: ` and what it waits on (an owner's row id, a mod update, another issue); `checked: ` and the day it was last checked, `YYYY-MM-DD`; and `reachable: ` and `yes`, `no` or `unchecked`, whether a player can reach it in play (the owner's Build it on n1213a-idea-known-issue-reachable): an issue a test found by calling the code directly, past the game's own rules, says so, so it is not built on as if a player met it. The build shows them at the end of the issue's text, as "(blocked; waits: X; checked DAY)", and refuses a bad status word or day with the file named. `python3 tools/known_issues.py --sweep` lists the open issues never-checked first, then oldest-checked, skipping `blocked` and `answered`.
- Each line ends with where it came from: the entry's title or slug and its date. "(not rechecked)" means it was not checked against the code or git in the triage below and may already be gone (none is left since 2026-11-23: each was read against the code and now says what it showed). "(accepted)" means the source says it was left as built on purpose; it stays listed so nobody takes it for a new bug.

**How this file was made.** Triaged on 2026-11-18 (`b1116-known-issues`) from `PROGRESS.md`: its 209 `## Known issues` sections, its 13 `### Known issues` sections, the `**Known issues:**` bullets inside entries from 2026-11-06 on, its closing "Known issues" list after "Phases", and the unfolded notes in `docs/progress/` (block wear, 2026-11-18). About 560 source bullets were read. Each was checked against the code, git and later entries where a couple of greps could settle it. Result that day (the count at the top is today's): 189 open (168 issues by area, and 21 things still to look at in a running game), 119 fixed since (listed at the end), and about 250 dropped as noise: "None", a record that something was checked or fixed, a duplicate, a note on how a test was written, or behaviour as designed. The archive (`docs/history/progress-*.md`, entries to 2026-11-06) is not in this pass; that is a later pass.

## Can strand a player or lose items (any area)

The few issues that can leave a player stuck with no way out, or lose items, kept at the top on the owner's answer of 2026-12-01 (n1201a-p-ki-tidy). Each starts with its own area. Every one already has an answer on a page (a hint, a HUD line, Later or Keep), so this group keeps them in view; it is not a to-do list.

<!-- issues -->

## World, flight and dust

<!-- issues -->

## Held bodies, gravity and Mag Boots (`space/hold`, gravity fields)

<!-- issues -->

## Body (`body/`, rendering, G-force, wear)

<!-- issues -->

## Ships and stations (Sable, Aeronautics, the ship layer)

<!-- issues -->

## Remote control and helper drones (`link/`, `helper/`)

<!-- issues -->

## Replicator, nanites and tools (`replicator/`, `nanite/`, `core/`, `salvage/`)

<!-- issues -->

## Machines and materials

<!-- issues -->

## Black holes

<!-- issues -->

## Block wear

<!-- issues -->

## CC: Tweaked

<!-- issues -->

## Earth (`earth/`, `terraform/`)
<!-- issues -->

## UI and HUD

<!-- issues -->

## Extension points and API

<!-- issues -->

## Tests and tools (GameTest harness, CI, scripts)

<!-- issues -->

## Still to look at in a running game

Not bugs: things built and tested but never seen, felt or heard in a client. Each closes with a look (`tools/client-test/quick.sh`, the `client-test` skill, `docs/debug-commands.md`).

<!-- issues -->

## Fixed since (for the record)

Each line: the issue, then what fixed it.

### World, flight, HUD and screens
<!-- issues -->

### Body, flight and held bodies
<!-- issues -->

### Gravity blocks and stations
<!-- issues -->

### Ships, tugs, blueprints and black holes
<!-- issues -->

### Remote control, CC and Earth
<!-- issues -->

### Tests and tools
<!-- issues -->
