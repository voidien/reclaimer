## Debug: `debug settings <pos>` lists a block's control settings (2026-12-06, debug-settings)
- The control-setting-api reviewer's idea, read-only half (a debug aid, so decided alone; the write half is a row for the owner, `n1206c-idea-debug-settings-write`): `/void_reclaimer debug settings <pos>` prints the block's settings as `Controls.settingsOf` lists them, in order, each with its id, its kind (toggle; choice and its options; slider and its step), what it shows and whether it is hidden or greyed for this block (`debug/SettingsReadout`). It never writes. For the coming Gravity Generator and Artificial Mass setting PRs, to check registration and greying in a client without the Control tab.
- Stacked on `control-setting-api` (PR 38), which it reads.
- Test: `ControlSettingGameTests.anAddonsSettingIsListedForItsBlockAndWrittenThroughApplyAlone` reads it on the test pack's barrel (the three stand-ins in order, the hidden and the greyed toggle said so). Faults: the hidden and the greyed word each left out, 2 of 2 caught.
- Docs: `docs/debug-commands.md`.
- Decided alone: `n1206c-da-debug-settings`: the read-only command, its line shape and its name.
- Decisions pending:
  - The read-only `debug settings <pos>` (n1206c-da-debug-settings, on the Running page).
