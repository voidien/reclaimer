## The eight new machine tooltips, hovered; three late looks from the playtest (2026-11-23, tooltips-hovered)

**Why:** `block-tooltips-rest` shipped with "Not seen in a client: ... the 8 lines were not hovered in the headless client". This is that look, with three looks from the end of the playtest's tenth leg (`playtest-first-green`) that were made after its note was written. Docs only: nothing in the game changes.

**Client look, the eight lines hovered (2026-11-23, `vrtest`, survival, a 1280 x 720 window, the Inventory tab, each block in a hotbar slot, the pointer on it):**
- Every tooltip shows the name in white, the line in gray under it, "Hold [W] to Ponder" in dark gray and "Void Reclaimer" in blue. Every line is whole, breaks between words, and nothing is cut off.
- **Two rows:** RCS Thruster, Reaction Wheel Gyroscope, Solar Panel, Solar Tracker Mk II, Steam Turbine.
- **Three rows:** Solar Tracker, Jump Drive, Sub-Light Quantum Receiver. The last word of the Solar Tracker's line ("doubles it.") stands alone on the third row.
- **The Jump Drive has no "Hold [W] to Ponder" row** (it has no Ponder scene): its tooltip is the name, three rows and the mod's name.
- **How wide:** the box starts beside the pointer and runs to the window's right edge, over JEI's item list (about 850 pixels wide from the first hotbar slot, about 650 from the eighth). The width is whatever room is left, so the same line takes two rows from a slot on the left and three from one further right (the Solar Panel's 165 characters fit two rows from the third slot; the Jump Drive's 152 take three from the seventh).
- Before the hover the same eight tooltips were read as text with `/vrphoto tooltip <id>` (2026-11-23, 18:01): four lines each, three for the Jump Drive, each line as written in `ModLangProvider.addBlockTooltips`.

**Client looks from the end of the tenth leg (2026-11-23, `vrstar1`, after `playtest-first-green`'s note):**
- **17:57, a reload keeps First Green.** The world loaded again with "Restoration: 1 / 16 sectors restored" on the HUD and the grass in place; the sky a shade greyer than before the pulse.
- **17:57, the new design is there.** Replicator, Parts tab, "bio" in the Search box: "Bio Engine. New design, 160 / 120 / 80 / 120, 120 s". The Search box filters the open tab only: on the Tools tab the same search showed no row.
- **17:59, a finished job goes straight to the pockets.** One Scaffold job queued with the screen open: 8 seconds later the 8 Scaffold were in the pockets with no click on "Collect output" (a pocket slot went from 1 to 9) and the Output grid was empty. The grid holds only what does not fit. That is why the Output looked empty at 17:47 with the Spire's job done. No bug.

## Ideas for the owner
- (n1123n-tooltip-width) **A widest width for our tooltip lines** (from the hover above): a line of 110 to 165 characters now runs to the window's edge, 850 pixels from a slot on the left, and covers JEI's list. Wrapping our gray line at a fixed width (Create wraps its own descriptions so) would give every block the same box wherever its slot is. Client only.
- (n1123n-search-all-tabs) **The Replicator's Search box could look in every tab** (from the 17:57 look): "bio" typed on the Tools tab shows nothing, though the Bio Engine is one tab away. A row "1 more in Parts" under an empty list, or a search across all tabs, would save a new player the hunt.
