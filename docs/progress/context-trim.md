## Lighter session starts, part 2: a smaller CLAUDE.md, a current HANDOFF.md, a PROGRESS.md warning
- **Why:** the owner ran `/fit suggest` on 2026-11-06 and asked for its points 6 to 10. Measured, the sections it named come to about 1,850 characters, not the 3k tokens it said, so the owner chose from three versions on 2026-11-06 (fixed sets out, one-line pointers, Branches dropped). Reading `HANDOFF.md` for the trim showed the bigger problem: its "Where things stand", the first thing every session reads, was dated 2026-11-02 and named the asteroid tug as next, and "Start here" (2026-10-31) pointed at `CLAUDE.md` sections that no longer exist.
- **Done:**
  - `CLAUDE.md`, 16,023 characters to 13,737 (about 900 tokens less at 2.55 characters a token):
    - the fixed sets list moved word for word to the end of `docs/design/extension-points.md`, as "Fixed sets (enums by design)". Extensibility rule 2 now points there, and the design docs index says every enum goes there;
    - Vision & lore keeps its first two sentences (no enemies, no combat, the danger is the environment and your own flying). The whole paragraph moved word for word to the top of `docs/design/plans.md`;
    - Toolchain and Performance-mod compatibility became one section. Where versions live, the generated `neoforge.mods.toml` and the Gradle commands moved to `docs/toolchain.md`; the performance mods' rule stays word for word;
    - Debug tools keeps the owner's read-first rule word for word. The fast-client line went, being already in the `client-test` skill, and so did the "How the tools work" pointer, which `docs/debug-commands.md` gives itself;
    - Branches went: it repeated workflow rule 7 and the standing rules, and its "(or pair of small phases)" was overtaken by the small-PR rule.
  - `HANDOFF.md`, 13,455 characters to 7,612:
    - "Where things stand" rewritten for 2026-11-06: the ship layer as the current track, what is on `main`, and the owner's order (the rest of the ship events, the Station Anchor with its power answers, debug readouts, the extras, then the build order in `docs/design/plans.md`);
    - the old "Where things stand" (2026-11-02) and "Start here" (2026-10-31) moved word for word to a new `docs/history.md`. Their still-current parts went to their homes: the machines line to `docs/machine.md`, the fault-check lesson to `docs/testing.md`, and "Waiting on the owner" and the Retro Diffusion key rule into the standing rules. The Sable facts were already in `docs/design/ships-and-stations.md` and `ship/motion/CLAUDE.md`;
    - **the owner's new rule (2026-11-06): more than 3 questions go on a decisions page**, and 3 or fewer through AskUserQuestion. It replaces the "interview with AskUserQuestion" line in the standing rules;
    - the intro no longer says to read `PROGRESS.md`, which contradicted `CLAUDE.md`'s "never whole", and the CC peripheral rule points at `docs/design/ships-and-stations.md` and the `new-block` skill instead of a `CLAUDE.md` section that moved.
  - Two hookify rules (the owner installed hookify the same day and chose a warning, not a block). They warn when `PROGRESS.md` is written outside `tools/progress_fold.py`:
    - `.claude/hookify.warn-progress-md-edit.local.md` for Edit and Write;
    - `.claude/hookify.warn-progress-md-shell.local.md` for `sed -i`, `perl -i`, `>`, `>>`, `tee`, and a Python `write_text` or `open(..., 'w')`.

    They are committed so every checkout has them. Hookify reads them from the session's working directory, so they take effect once the primary checkout is on this commit.
- **Checked:**
  - Every line of the old `CLAUDE.md` and `HANDOFF.md` is found word for word in the new set (both files, `docs/`, the skills and the area `CLAUDE.md` files), except the lines rewritten on purpose: the toolchain line, the debug tools' second paragraph, Branches, the extension-points index line, Extensibility rules 2 and 8 and the table line, `HANDOFF.md`'s intro, date and heading, the new-features rule and the CC peripheral pointer.
  - The hookify rules, run through hookify's own `pretooluse.py`: they warn on `sed -i`, `>>`, `tee -a`, a Python `write_text` and an Edit of `PROGRESS.md`, and stay quiet on `sed -n`, `grep ... > /tmp/x`, `git diff`, `git show`, `tools/progress_fold.py` (with a following `git add PROGRESS.md` too), an Edit of a `docs/progress/` file and of `PROGRESS.md.bak`.
- **Known:**
  - `HANDOFF.md`'s "Where things stand" points at `.claude/handoffs/` for the branch names. Those files are on this machine only and are not committed, so the T14 and the old PC don't see them.
  - The hooks only see the tools' input: a script that writes `PROGRESS.md` by a path it builds itself is not caught.
