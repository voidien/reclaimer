## UI: the jump list and the shell picker on Kit 3's thin panel (2026-12-12, ui-jump-list-thin-panel)
- The owner's ask in chat (2026-12-12): machines on the old UI, "clean them up". After `ui-machine-buttons-thin` put every button in the thin look, the jump list (`JumpListScreen`) and the Uplink Seat's shell picker (`ShellPickerScreen`) were the last screens drawn on the old framed picture (`Kit.frame`); both now draw Kit 3's thin panel (`Kit.panel` with `Kit.thinMargin`), as the Backup Core does. No layout numbers changed. `Kit.frame` stays for the side preview's stage and the probe chart.
- `docs/design/ui.md`'s jump list line says so.
- Tests: none new (a panel picture, no rule or text); `KitLookLintTest` still passes.
- Client look: `look.sh --nojei --image 260x240 jump_list shell_picker` at GUI scales 2 and 3: both screens draw on the thin panel, rows, the mark box and More/Done in place, no overlaps (quick.sh facts); the sheet is in `build/client-shots/ui-jump-list-thin-panel-sheet.png`.

## Decisions pending (for the owner)
- None.
