## Tools, the mod installer says when an installed mod is not loaded (2026-12-05, install-mods-enabled)
- **The gap.** `tools/install-mods.sh` copied a new mod into `~/.claude/mods` and `--check` then said "ok", but Claude Code loads only the folders named in `CLAUDE_CODE_PLUGIN_DIRS` in `~/.claude/settings.json`, so answers-export stayed unloaded until `~/.claude/mods/enable-everywhere.sh` ran and Claude Code restarted (2026-12-05).
- **Now.** The installer reads that list. A mod it names is "ok"; one it does not is "OFF", with what to run (`~/.claude/mods/enable-everywhere.sh`, then a restart), and `--check` fails for it as for a mod that is behind, so the solo mod's stretch check catches it too. An install that copies a mod the list does not name says so. A settings file with no such list (another machine's setup) says nothing, and the check passes there. `VR_CLAUDE_SETTINGS` moves the file for the test.
- **Tests.** `tools/test_install_mods.sh`: every mod loaded passes; a mod left out of the list fails the check, named, with the hint; an install of such a mod says so; settings with no list pass. `tools/fault.py`: 2 faults, both caught, each failure read.
- **Not seen in a client:** a tool's output only.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205b-da-install-mods-enabled-1: `tools/install-mods.sh --check` fails for an installed mod that the settings do not load, so the solo mod refuses a stretch until it is enabled: a mod that is copied but never loaded is as missing as one that is behind.
