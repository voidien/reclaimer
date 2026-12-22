## 2026-12-22: The portal's words name no body that goes (`portal-words`)
- A body too big for the portal reads "This body is too big for the portal. Go down in a smaller one, or in a ship." (it said to take a Shuttle down).
- The Portal Frame's text no longer sizes the gate by the Frigate: "at least 3 wide and 5 high inside, bigger for a vessel". The least return gate (12 by 6) is unchanged; its comment now names the block ship.
- Old wording: "send a Shuttle down"; "take a Shuttle down"
- Tests: `PortalWordsTest` (the words, that every smaller built-in body goes down, and that the frame's numbers are `PortalShape`'s), and `bigBodiesStayInOrbitAndAShuttleGoesDown` now reads what the player is told.
- Seen to fail: FAULTS_RESULT
- Known issues: none.
- CLIENT_LINE
- Left: the showcase's Frigate shell sign still says it sends a Shuttle down; it goes with the Frigate.

## Decisions pending (for the owner)
- (n1222y-da-portal-frame-words) The Portal Frame's text gives the least ring and says "bigger for a vessel", with no example size. The other choice is an example ("a small ship needs about 12 by 6").
- (n1222y-q-portal-ship-word) The message says "in a ship" where every other text calls a block ship a vessel (`ShipWordsTest`, `docs/design/ui.md`, "Names"). Default taken: the message exactly as asked, let through by name in that test. The other choice is "or in a vessel".
