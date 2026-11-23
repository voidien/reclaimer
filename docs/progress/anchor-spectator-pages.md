## The Station Anchor's chest draws a spectator's page buttons as off (2026-11-23, `anchor-spectator-pages`)
From the idea `t1123b-anchor-spectator-pages` (known-issues-recheck4), built on the owner's answer of 2026-11-23 to its row, "Build it: reuse the Core's check on the Anchor's screen". A spectator can open the Anchor's chest but the server drops its button presses, so the chest stays on page 1 while the `<` and `>` buttons drew as live. `StationAnchorScreen.render` now asks `StationCoreScreen.canTurn`, as the Core's screen has since `84c630671`; a player in any other mode pages as before. A one-line change in the screen, and the check it uses is the one `StationCoreScreenTest` already covers (the buttons at the first and last page; a spectator's both off).

Seen to fail: nothing to fail here; the screen's `render` needs a client, and the shared check is the one the Core's unit test pins.

Not seen in a client: a spectator at an Anchor's chest with more than one page was not looked at in the client (the test client has no spectator at a station); the Core's screen has drawn the same way since 84c630671.

## Known issues
- A spectator still sees only page 1 of a big Anchor chest, as of the Core's (the paging would have to move to the client); the known-issues line is updated and a "Fixed since" line added.
