## 2026-11-17: the autopilot items built this stretch are marked built, and the notes are folded
A docs-only PR at the end of the T14's stretch (`n1116z-ap`), after `closing-1117b`.

- **`docs/approved-ideas.md`:** in the autopilot list, `ap-docked-ship-events` and `ap-moved-handover` (`docked-ship-events`; a moved block keeps its listeners by the ten-second hold, so nothing more was built for the second), `ap-scene-dock` (`scene-dock`), `ap-docked-here` (`docked-here`), `ap-match-owns-target` (`match-owns-target`) and `ap-burn-test` (`burn-test`) say **built 2026-11-17** and the PR that built them.
- **`PROGRESS.md`:** `python3 tools/progress_fold.py` folded the 15 notes written since `closing-1117b` in (the T14's `docked-ship-events`, `scene-dock`, `docked-here`, `match-owns-target`, `burn-test`, `closing-1117b` and `ci-record-*`, and the Omen's drone and held-steps notes).
- **Left in the list, unbuilt:** `ap-state-class` (the script and match state of `HelmBlockEntity` as one tested class). Skipped this stretch on purpose: it rewrites about 150 lines of the Helm's hottest file (`script` 118, `lossHold` 15, `matched` 12, `scriptRenewed` 4), needs the reviewer on a committed ref and a full CI after it, and there was not time for all three. It stays approved; the Running page row `t1117c-state-class-later` recommends building it first thing next stretch, in its own worktree.

### Decisions pending (for the owner)
- None.

### Ideas for the owner
- None.
