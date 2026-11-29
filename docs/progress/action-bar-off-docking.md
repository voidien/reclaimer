## action-bar-off-docking: the action bar's line keeps off the docking block on a short screen (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L190. On a screen under 272 GUI px tall (320 x 240 at its smallest), vanilla's action bar line, 68 px over the bottom, stood over the last two rows of docking mode's block under the crosshair (the alignment and the verdict), and `HudSlotsTest` allowed that one meeting. The block cannot rise: its first row is 4 px clear of the crosshair.

- **`ActionBarClearance`:** while the docking block shows and vanilla's place would meet it (`meetsDocking`), the line, short or long, is drawn by us over the crosshair instead: its last row's backdrop ends 12 px over the middle, as the block starts 12 px under it (`overCentreLastY`), up to three rows going up, between what stands beside it at that height (at 320 x 240 a tall stack right of the hotbar reaches it) or else the screen's edges less 4 px (`overCentreRoom`). Elsewhere it is drawn as before.
- `docs/design/ui.md`, "HUD slots": the new place.
- Known issues: L190 deleted.
- **Tests.** `HudSlotsTest.theActionBarGoesOverTheCrosshairWhereItWouldMeetTheDockingBlock`: at 320 x 240 the line meets the block, its new place ends as far over the middle as the block starts under it, clear of the crosshair, three rows on the screen, and at 360 tall it stays in vanilla's place. The layout sweep places the line where the code does, adds the crosshair, and no longer lets the line's one row meet the block; its first run caught the line over the crosshair running into a tall stack right of the hotbar, so what stands beside the line is measured at its new height too.

Faults caught: 3 of 3 (`tools/fault.py`, `HudSlotsTest`): `meetsDocking` always false (the new test, and the sweep: "docking block overlaps action bar's one row at 320x240"); the line placed a text height lower (`+ TEXT`: 126 not 108, and the sweep: it meets the crosshair); and the room over the crosshair between the screen's edges only (the sweep: "right of the hotbar 12 overlaps action bar's one row at 320x240").

Client look: `scene dock`, its computer shut down, seated at the Helm (`debug sit`), docking mode's block showing ("READY: TOUCH THE CLAMP"), and `/title @s actionbar` lines short and long. At 320 x 240 and 427 x 240 the line stands over the crosshair and all five rows of the block are clear: at 427 x 240 the short line wraps into two rows beside the stack right of the hotbar, and a line too long for three rows is cut on one, as before; at 320 x 240 that run's tall chat ran behind it (the chat may cross the middle).

Decided alone (screen layout, the trial to 2026-12-04): row `n1128o-da-action-bar-over-crosshair` on the Running page.
