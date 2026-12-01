## Docs: the Aeronautics spike's results move to docs/history, and its AGPL branch leaves the forge (2026-11-30)
- **What changed:** the 11-30 audit flagged the parked branch `claude/aeronautics-spike`: its history holds the AGPL `libs/sable64bit-1.0.0.jar`, which carries a native library built from Sable's code. That jar is in 7 branch-only commits from 10-29 and never in main. The owner answered "bundle, then delete":
  - The whole branch is bundled on the Omen in `~/Projects/reclaimer-archive/aeronautics-spike-agpl-2026-11-30.bundle`.
  - It was deleted from the forge.
  - Its name and SHA (20e1b9fe4) are added to `~/Projects/reclaimer-audit/deleted-branches-2026-11-30.txt`.
- **The results:** its results file `AERONAUTICS_SPIKE.md` existed only on that branch. It moves word for word to `docs/history/aeronautics-spike-2026-10-29.md`, under a one-line comment saying where it came from.
- **The pointers:** `docs/machine.md` and `docs/design/ships-and-stations.md` now point at the history file. `docs/machine.md` also drops the branch from the parked list and records the 11-30 trim of the merged forge branches (281 heads to 12; the restore record is in the same file).
- **What is left on the forge** (11 heads):
  - `main` and `guard-trial`;
  - the parked `art-staging` and `spike-addon-compat`;
  - the unmerged `bh5-frame-lag-l154`, `bh5-held-body-pull`, `held-deck-coords`, `sable64-trial`, `holo-displays-wip` and `parked/mutation-specs`;
  - a stray branch named `HEAD`, an old PR #500 merge that is already in main.
- **Not changed:** the stale `github/claude/aeronautics-spike` tracking ref. The github remote stays untouched while GitHub calls are off.
- **Tests:** docs only. No file in `tools/rule-files.txt` is touched.

## Decisions pending (for the owner)
- None.
