## 2026-11-18: the open known issues, by area (b1116-known-issues)
The owner's item b1116-known-issues (2026-11-16, the Next Stretch Calls page): one triage of the "Known issues" sections in `PROGRESS.md` into a file of open issues, each closed by the PR that fixes it. `PROGRESS.md` only grows, so its sections kept reading as open long after a fix: about a third of today's bullets had been fixed.

- `docs/known-issues.md` (new): about 560 source bullets read, from 2026-11-06 on (the 209 `## Known issues` sections, the 13 `### Known issues` sections, the `**Known issues:**` bullets inside entries, the old closing list after "Phases", and the unfolded block wear notes in `docs/progress/`):
  - **Open: 189**, one line each: 168 issues in 15 areas, from "World, flight and dust" to "Tests and tools", and 21 things built and tested but never seen, felt or heard in a client, in their own section "Still to look at in a running game". Each line ends with where it came from (the entry's title or slug and its date); "(not rechecked)" marks one not checked against the code or git, "(accepted)" one the source says was left as built on purpose.
  - **Fixed since: 119**, one line each naming the fix's slug and commit, under "Fixed since (for the record)".
  - **Noise: about 250** left out: "None" lines, records that something was checked or fixed, duplicates, notes on how a test was written, behaviour as designed.
  - The areas with the most open issues: ships and stations 39, held bodies, gravity and Mag Boots 34, tests and tools 16, UI and HUD 12, black holes 12.
- From now on a note's known issue also gets a line in `docs/known-issues.md`, and the PR that fixes one deletes its line (`CLAUDE.md` rule 6 and its "New session?" line, `docs/progress/README.md`).
- `docs/history/` (entries before 2026-11-06) was left for a later pass.
- Docs: `docs/approved-ideas.md` (b1116-known-issues built).
- The triage was done by a helper agent and read here before it shipped: its areas and a sample of its lines.

Not seen in a client: docs only.

## Decisions pending (for the owner)
- **What the triage read** (Running row `n1118c-ki-scope`): besides the `## Known issues` sections, the `### Known issues` sections, the inline `**Known issues:**` bullets, the old closing list after "Phases" (older than 2026-11-06, still in `PROGRESS.md`) and the unfolded block wear notes. The other way: the `## Known issues` sections only.
- **Limits left on purpose stay listed, marked "(accepted)"** (Running row `n1118c-ki-accepted`), so nobody takes them for bugs to fix or forgets them. The other way: move them into the design doc of their area.
- **Gaps in what the tests cover count as open issues**, each in its area (Running row `n1118c-ki-untested`). The other way: a section of their own, or left out.
- **The 21 never-seen-in-a-client items are one section**, "Still to look at in a running game", not spread by area (Running row `n1118c-ki-looks`), so a look batch can take them in one go.
- **Smaller calls, noted only:** the Aeronautics JVM crashes are under "Fixed since", as `docs/machine.md` blames the old PC's faulty RAM; "death card bypassing the signal" (2026-11-11) was not carried, as it may be `death-card-range` (5e858f5e5); only the related 2026-11-07 issue, the death screen offering a shell out of range, is listed, marked not rechecked.

## Ideas for the owner
- (n1118c-ki-fold-feeds) **The fold feeds `docs/known-issues.md`**: `tools/progress_fold.py` copies each note's Known issues into an "Untriaged" list there, or a test fails when a note's known issue has no line there. Today it is by hand (rule 6), which is easy to forget. (The triage agent's idea.)
- (n1118c-config-stale) **Warn about config values left over from an old default**: three times a config file kept an old value after its default changed (the spin numbers, `coreChestSlots`, `veinRicherMost`). A startup log line, or a `debug config` listing the values that differ from today's defaults, would catch it on any install, yours included. (The triage agent's idea.)
- (n1118c-vrphoto-state) **`/vrphoto screen NAME STATE`**: a state argument would cover the many "the picture shows one state" gaps (the Backup Core's dark line, the Probe Launcher's Blind state, the Fabricator's idle and "Output full", the Monolith's archive lines). (The triage agent's idea.)
- (n1118c-look-script) **One look script for the owed checks**: a `quick.sh` script that walks the 21 "Still to look at" items, so a stretch's end clears most of them at once instead of one at a time. (The triage agent's idea.)
- (n1118c-split-test) **One GameTest that measures what Sable's split keeps**: the ship's id, its user data, its ghosts. The block wear drone test saw a vessel split when an inner block broke, and three open lines turn on it: the black hole's inner band could cut a necked hull in two, ghosts may move to the piece that broke away, and an Anchor on a split-off piece may stop holding. (The triage agent's idea.)
