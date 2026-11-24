## Docs: twelve built ideas struck from the approved list (2026-11-23, approved-ideas-struck)

**Why:** `docs/approved-ideas.md` says "Strike or remove a line when it lands". Twelve lines under "Build it" were still open though each was built on 2026-11-22 and its entry here carries a `Closes:` line. A session looking for work at the end of the stretch of 2026-11-23 read them as unbuilt. Docs only.

- **Struck, each with "Built 2026-11-22" and its entry's slug:** `n1116z-debug-sweep-why` (`debug-sweep-why`), `n1116z-debug-anchor-look` (`debug-anchor-look`), `t1119e-ledger-debug` (`ledger-debug`), `n1120n-debug-jumpmark-at` (`debug-jumpmark-at`), `n1120w-debug-jumpcheck` (`debug-jumpcheck`), `n1116z-scene-spin-ring` (`scene-spin-ring`), `t1121a-block-item-tooltips` (`block-item-tooltips`), `t1121a-seed-vault-line` (`seed-vault-line`), `t1121a-late-machine-goggles` (`late-machine-goggles`), `t1121a-siphon-status-elsewhere` (`cc-siphon-status`), `n1121c-crash-hint` (`crash-hint`), `t1120e-pseudo-locale` (`pseudo-locale`).
- **How they were found:** every open line of the list with an id, set against the `Closes:` lines of `PROGRESS.md`'s build entries (the entries that only record the owner's answers do not count). A line marked "Partly done" was left alone, and so was `n1117a-turn-chain-fuzz`, which only an answers entry names.
- **Not checked:** the open lines with no id, or with an old `i` number; those are closed by hand in their own PRs.

## Ideas for the owner
- (n1123n-fold-strikes-approved) **The fold could strike an approved idea when its build lands**: `tools/progress_fold.py` already reads each note's `Closes:` ids to take an idea off "Ideas for the owner". The same pass could strike the line with that id in `docs/approved-ideas.md` and add "Built <date> (`slug`)", so the list of what is left to build cannot go stale. Twelve lines had.
