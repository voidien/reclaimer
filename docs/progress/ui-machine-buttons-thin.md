## UI: every machine screen's buttons and text boxes in kit 3's thin look (2026-12-12, ui-machine-buttons-thin)
The owner: "gravity generators and maybe other machines are on the old UI, especially the buttons". The machine screens had kit 3's thin panel, but their `KitButton`s never called `.thin()`, so they drew the kit 2 bar picture, and four screens still had vanilla's black text box.

- `KitButton` now draws only kit 3's thin look (`ThinLook`): the kit 2 bar path, `thin()` and `isThin()` are gone, so every screen built from KitButtons is on kit 3 with nothing to remember. The screens already thin (HUD settings, Control, the AI tabs, the Replicator, the lectern's and book's buttons) look as before; their `.thin()` calls and the Replicator's loop go. Moved: the Gravity Generator, Artificial Mass, Backup Core, Fabricator, Station Anchor, Station Core, Probe Launcher, Monolith, Assembly, jump list, shell picker and body inventory.
- Text boxes on `KitTextBox`: the Backup Core's rename box, the jump list's mark name, the Probe Launcher's three aim boxes, the Fabricator's search and Keep count.
- No layout constant changed: the thin look reads at the screens' 12 to 20 px button heights.
- Ref: `ui-machine-buttons-thin`, n1212c-da-ui-machine-buttons-thin.
- Tests: `KitLookLintTest` reads `client/` and `mixin/` and refuses vanilla's `Button.builder` not handed to `KitButton`, `new Button(`, `new EditBox(`, `Checkbox`/`CycleButton` builders and a blit of the kit 2 bar (`Kit.BUTTON`); its own cases check each form, a builder whose lambda has a body included. `AiTabsTest.everyTabTheBarAddsIsThin` goes (every KitButton is thin now).
- Seen to fail: two faults with `tools/fault.py`, both caught on the line meant: the Backup Core's box back on `EditBox` ("new EditBox(") and an Artificial Mass button built as vanilla's ("vanilla Button.builder").
- Client look: `tools/client-test/look.sh` over the Gravity Generator, Artificial Mass, Backup Core, Fabricator, Station Anchor, Station Core, Probe Launcher, jump list, shell picker and Monolith at GUI scale 2 and 3 (2026-12-12): every button and text box in the thin face and edge, labels inside, no overlap; nothing moved.
- Left: the jump list's panel is still kit 2's framed picture, buttons thin on it; the kit 2 bar picture `kit/button` (`Kit.BUTTON`) is drawn by nothing now; the texture stays until an art PR removes it.

## Decisions pending (for the owner)
- (n1212c-da-ui-machine-buttons-thin) Decided alone, yours to undo: screen look. Every KitButton draws kit 3's thin look (no opt-out back to the kit 2 bar), and every text box of ours is a KitTextBox; a lint test keeps vanilla's button and text box off our screens.
