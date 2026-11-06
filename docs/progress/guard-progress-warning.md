## The PROGRESS.md warning moves into reclaimer-guard, and the project's plugins are committed
- **Why:** hookify's "warn" only sends a `systemMessage`, which the owner sees and Claude never does (`core/rule_engine.py`), so the hookify rules from `docs/progress/context-trim.md` couldn't stop Claude editing `PROGRESS.md`. The owner chose to move the warning into their `reclaimer-guard` mod, and to commit the plugins they enabled.
- **Done:**
  - The two `.claude/hookify.*.local.md` rules are gone. hookify stays enabled, with no rules.
  - `reclaimer-guard` (outside this repo: `~/.claude/mods/reclaimer-guard`, copied to `~/Projects/claude_mods/mods/reclaimer-guard`) lets the write run and then adds a note to the tool's result, the `context` a `tool.call` hook may give: the model reads it and the person doesn't. It fires on:
    - an Edit or Write of a worktree's own `PROGRESS.md`;
    - a shell `sed -i`, `perl -i`, `>`, `>>` or `tee` into it;
    - a Python `write_text` or `open(..., 'w')` of it.

    The note says where the text goes instead (`docs/progress/<slug>.md`, its two list headings) and to take the change back out unless this is the fold or the owner asked. `$.ui.log` leaves a dim line for the owner. `/guard off` pauses it, as it does the refusals, and `/guard` lists it.
  - `.claude/settings.json` gains `enabledPlugins`: jdtls-lsp, pyright-lsp and hookify, which the owner installed on 2026-11-06.
  - `docs/machine.md` gains a line on what the guard does.
- **Checked:**
  - The guard's tests (`claude plugin test`) pass 19 of 19, with three new ones: Edit and Write warn and still run; shell writes warn while reads, `git diff`, `git show`, the fold and a heredoc note do not; quiet outside the project and while paused.
  - Faults, each caught: the note dropped (3 tests fail); any project file counted as `PROGRESS.md` (1); the Python write rule removed (1).
  - A fourth fault, removing the fold's exemption, went uncaught. The fold writes `PROGRESS.md` from inside its script, so its command never matches a write pattern, and the exemption was removed as dead code.
- **Known:**
  - The note arrives after the write, not before it. A `tool.call` hook can only refuse before, and the owner asked for a warning, not a block.
  - The patterns read the command, not what it runs: a script that writes `PROGRESS.md` by a path it builds itself is not caught.
