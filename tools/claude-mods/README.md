# The Claude Code mods this project's rules lean on

- `reclaimer-guard`: refuses the commands the rules forbid (a push to main, a change in the primary checkout, an HTTP call that writes to the forge, whose settings are the owner's, a second heavy job, git under a running build, GitHub, a kill by pattern) and runs the full CI's timer.
- `solo`: the unattended stretch, the away-work opt-in ("go on tonight"), and no stretch on a machine whose mods are behind.

Install with `tools/install-mods.sh` (it copies what is newer than the installed copy into `~/.claude/mods`); restart Claude Code after.

**Changing one** (`CLAUDE.md`, workflow rule 11): edit it in `~/.claude/mods/NAME`, run `claude plugin test` there, copy it back here (not its `.claude-plugin/types`), raise its version, and ship. The ship needs a row on the Running Decisions page ("Decided alone, yours to undo"), named in the note as `Mods row: ID`. A change that takes out or loosens anything in `NAME/tests/refusals.ts`, or the test that holds that list, is not shipped: it goes on the decisions page and waits for the owner's Keep, and `tools/mods_refusals.py` fails the verify until `approved-weakenings.md` names the row. A new rule adds its entries to `refusals.ts` in the same change.
