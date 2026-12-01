## Docs: kept saves get their own folder, the github remote goes, and machine.md catches up (2026-12-01)
Answers n1201a-k-saves-home, n1201a-k-vrfirst6-baks, n1201a-k-github-remote and n1201a-d-machine-md.
- **Kept saves (outside git, done by hand):** everything kept from the replay moved from `reclaimer-w21/run` to `~/Projects/reclaimer-saves/` on the Omen, so a worktree cleanup can never take it:
  - the replay world `vrfirst6` (from `run/saves/`);
  - the death save `vrfirst6-death-1127` the owner said to keep (n1127c);
  - all ten replay backups, under `backups/` (the owner chose to keep them all);
  - copies of the playtest logs `p11-notes.md` to `p19-notes.md`, under `playtest-notes/`.
  - A `README.md` there says what each one is and how to play one again (copy it into a client run's `run/saves/`).
- **Playtest logs in git:** the same nine logs are copied word for word to `docs/history/playtest-notes/`, so the forge keeps them. PROGRESS.md cites them by name 20 times.
- **The github remote (outside git, done by hand):** `git remote remove github` dropped the old GitHub remote and its 161 stale tracking refs. Their names, SHAs and the URL are listed in `~/Projects/reclaimer-audit/github-remote-refs-2026-12-01.txt`, so `git remote add` and a fetch can bring them back. The owner deletes the GitHub branches themselves.
- **docs/machine.md:**
  - The guard's source is now named as `tools/claude-mods/` (rule 11). The old 0.1.0 copy in `~/Projects/claude_mods/mods/` is marked obsolete; deleting it is the owner's.
  - Every kept forge branch is listed with one line on why it is kept, and the stale "old merged branches are there too" is gone.
  - A new line covers the pool worktrees and where kept saves live.
  - The github remote line says it was removed and where its refs are listed.
- **Tests:** docs only. No file in `tools/rule-files.txt` is touched.

## Decisions pending (for the owner)
- None.
