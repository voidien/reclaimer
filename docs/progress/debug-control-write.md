## Debug: write a Control setting from a command, near or as a row from afar (2026-12-10, `debug-control-write`)
- `/void_reclaimer debug settings set <pos> <setting> <value>` (the owner's "Build it" on `n1209n-idea-debug-settings-set`) writes a setting through `Controls.apply`, as the block's own screen does, and says what was set or the refusal's name; `/void_reclaimer debug control write <pos> <setting> <value>` (`n1209n-idea-debug-control-write`) runs the write a Control Panel row sends, as you: `ControlReach.check`'s gates, naming the one that stopped it by its place and words, then `ControlSettingPayload.write` and its answer. Both in `debug/ControlWriteDebug`; the value is read by the setting's kind (on/off, true/false or 1/0; a number; an option id). Listed in `docs/debug-commands.md`.
- One PR for the two Build-it rows (decided alone: they share the value reading and the class, about 120 lines).
- Tests: `ControlWriteDebugTest` (a value read by each kind and refused when not of it, each kind's wire value, the gate line).
- Fault checks (`tools/fault.py`): see the PR body.
- Not seen in a client: chat lines from a debug command.

## Decisions pending (for the owner)
- None.
