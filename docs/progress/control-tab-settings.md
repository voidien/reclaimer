# control-tab-settings

Control Panel plan PR 43, on `control-setting-rows` (72524b15c). Client only: the Control tab's picked row shows its block's settings and writes them.

- `client/screen/ControlLayout`: the settings column on the detail pane's right, under the title line: 11 px lines, the name (`settingName`, the setting's lang key `control_setting.<ns>.<path>`, `/` as `.`; an addon's with none shows its path's last part) and the control at the right (a toggle's or a choice's thin button holding the value, a number's - and + with the value between). Eight fit (the generator as a box in plane mode shows eight: switch, mode, shape, radius, strength, three sides); more scroll under the mouse wheel over the column, with a scroll bar where the list's stands. The place and state lines keep the pane's left, cut at `STATE_ROOM` on a row with settings. `press`: what one click asks for (a toggle the other of what it is, a choice the next option or a Shift-click the one before, a number a step or a Shift-click's big step; a setting not active nothing). `Item` carries the row's settings.
- `client/screen/ControlScreen`: a pool of setting lines made in `init`; one click, one `ControlSettingPayload`. Nothing changes on the click: the server's answer (`answer`, installed in `VoidReclaimerClient` as `ControlSettingAnswerPayload.clientHandler`) sets the value's words until the next rows; a refusal's words stand in the setting's name's place, in caution, until then. A toggle takes no second click until rows read after its answer come (its answer asks for them at once; a toggle whose answer never comes is let go after two asks), so it never sends a value read before its own write. Steps need no wait: the server takes them from the block's value then.
- Narration: a value button reads "Mode: Plane" (vanilla's `options.generic_value`); - and + reuse `narrator.void_reclaimer.gravity_generator.less`/`.more` ("Radius: less").
- New words: `screen.void_reclaimer.control.step` ("Shift-click: a bigger step", the - and + tooltip) and `screen.void_reclaimer.control.cycle` ("Click: the next one. Shift-click: the one before", a choice's tooltip); each rule is tested (`aClickAsksForOneWriteByTheSettingsKind`).
- `/vrphoto screen control`: the generator row carries its eight settings; new states `point` (five, the shape greyed) and `anchor` (the Hold toggle); `docs/debug-commands.md` says so.
- Docs: `docs/design/ui.md` (the setting-rows bullet: the tab shows them).

Where the plan differed from the code: the plan said seven generator settings; a box shows eight (the radius is shown in every shape), so the column fits eight. The plan's "hidden when not shown" is the server's already (a setting not shown is not sent).

Tests: `ControlLayoutTest` `theGeneratorsSettingsFitTheColumnInsideTheDetailPane`, `moreSettingsThanFitScrollTheColumn`, `aClickAsksForOneWriteByTheSettingsKind`, `aSettingIsNamedByItsLangKey`, `aRowsSettingsComeWithItsLine`.

## Decisions pending (for the owner)
- Decided alone (screen layout): the settings stand in a column on the detail pane's right, beside the place and state lines (cut shorter), not under them, so the generator's eight fit with no scroll and the list keeps its four rows.
- Decided alone (screen layout): a choice's button cycles forward, a Shift-click back; a number's - and + take the big step with Shift, as the machine screens'.
- Decided alone (wording): "Shift-click: a bigger step" and "Click: the next one. Shift-click: the one before" as the tooltips; a refusal's words show in caution in place of the setting's name until the next rows (about 2 s).
- Decided alone (implementation, no effect a save or API keeps): a toggle waits for fresh rows after its answer before it takes another click; steps never wait. The settings column scrolls by the mouse wheel only (its bar is not dragged).
