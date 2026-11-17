## 2026-11-17: the autopilot items built in the 2026-11-17 stretch are marked, and the progress notes are folded
A docs-only PR at the end of the T14's stretch (`n1116z-ap`).

- **`docs/approved-ideas.md`:** in the autopilot list, `ap-command-serial`, `ap-last-end`, `ap-self-flag` (`helm-command-log`), `ap-match-end-hud` (`helm-match-lost`), `ap-autopilot-match-vessel`, `ap-autopilot-phase` (`helm-phase-vessel`), `ap-face-velocity-matched` (`helm-face-matched`) and `ap-face-reached` (`helm-face-reached`) say **built 2026-11-17** and the PR that built them. Only this PR edits that line, so the PRs that built the items did not conflict over it (`helm-readings` marked its own).
- **`PROGRESS.md`:** `python3 tools/progress_fold.py` folded the 22 notes of the stretch (the T14's and the Omen's) in.
- **Not built, left in the list:** `ap-state-class`, `ap-match-owns-target`, `ap-scene-dock`, `ap-burn-test`, `ap-docked-*` and `ap-moved-handover`: each is larger or riskier than the facing items, and `ap-state-class` rewrites the Helm's script state and wants the reviewer.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
