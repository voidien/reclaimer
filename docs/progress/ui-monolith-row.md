## UI 4.6d: the Monolith's Raise the Shield button in a row of its own (2026-11-07)
- Plan step 4.6, JEI follows the Replicator, part d. Audit finding A4: the button sat beside the panel, past the kit's frame, so JEI's list covered it and a narrow window cut it off.
- **The owner's answer of 2026-11-07: a new row, with every slot moved down.** `MonolithMenu.SHIELD_ROW_Y` (65) is the button's row, under the four lines of text. The tributes move from y 78 to 98, the inventory from 108 to 128 and the hotbar from 166 to 186. The archive slot stays beside the text, and the screen grows from 190 to 210.
- The button sits at the row's left, as wide as its label and 16 tall. It shows from the start, greyed until the Climate Shield can go up (`SHIELD_READY`), with "Charge all four Shield Pylons first." over it. Once the Shield is up (`ClimateShield.isUp`, which the client knows), the button goes and the row reads "The Climate Shield is up." A click still sends `RAISE_SHIELD`.
- Replaces the title-row version (branch `ui-monolith-button`, never landed).
- No unit test: a screen's layout, checked in the client.
- **In-game checklist:** open a raised Monolith's screen. The button shows greyed under the text with its tooltip, the tributes and the inventory sit a row lower, and taking a tribute and shift-clicking still work. With every sector healed and the pylons charged (or `showcase` it), the button lights and a click raises the Shield; open the screen again and the row says the Shield is up.

## Decisions pending (for the owner)
- **The button shows greyed from the start** (made without the owner), so the goal is in sight before the pylons are charged; the old button showed only when it could act. Its tooltip names the last step only (the pylons), not the healed sectors before them.
- **Once the Shield is up, the row says so** (made without the owner) instead of standing empty.
