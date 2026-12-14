## Mods: the guard reads a `git worktree add` path past -q (2026-12-14, guard-worktree-q)
- The owner's "Build it" on `n1213c-idea-guard-worktree-q`. `reclaimer-guard`'s check of git commands that change the primary checkout read `git worktree add -q -b NAME /abs/path` as an add at `NAME` (its regex let a flag take the next word as a value), so it refused a worktree add outside the primary as one inside it; builders were told to drop `-q`. It now reads the add word by word (`worktreeAddPath`): an option is skipped, only `-b`, `-B` and `--reason` take the next word, `--` ends the options, and the first other word is the path.
- Tests (`claude plugin test tools/claude-mods/reclaimer-guard`, 41 pass): an add inside the primary is still refused with `-q` before or after `-b`; adds outside it with `-q` either side of `-b`, and with `--reason why -f`, pass. Seen to fail: with the old regex back, the test of git commands that change the primary fails on `git worktree add -q -b next <primary>-w30 origin/main` (refused as inside it).
- `tools/mods_refusals.py`: 89 refusals and 1,592 hidden forms held; no refusal named, so `approved-weakenings.md` gets a paragraph, not a line, naming the owner's row.
- Mods row: n1214a-da-guard-worktree-q
- Not seen in a client: no player text.

## Decisions pending (for the owner)
- (n1214a-da-guard-worktree-q) The guard reads a worktree add word by word, so `-q` no longer hides its path. Keep or Undo it.
