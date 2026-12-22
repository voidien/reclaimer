## 2026-12-22: The portal's words name no body that goes (`portal-words`)
- A body too big for the portal reads "This body is too big for the portal. Go down in a smaller one, or in a ship." (it said to take a Shuttle down).
- A body too big for the portal whose vessel crosses without it, at the Helm or on the deck, reads in the chat "The vessel went through the portal without you. This body is too big for it." It got the pane's line, which would now tell it to go down in the ship that just left it. The rule is unchanged (the owner's, 2026-12-06).
- The Portal Frame's text no longer sizes the gate by the Frigate: "at least 3 wide and 5 high inside, bigger for a vessel". The least return gate (12 by 6) is unchanged; its comment now names the block ship.
- Old wording: "send a Shuttle down"; "take a Shuttle down"
- Tests: `PortalWordsTest` (the words, that every smaller built-in body goes down, and that the frame's numbers are `PortalShape`'s), and `bigBodiesStayInOrbitAndAShuttleGoesDown` now reads what the player is told; `aBodyHeldOnAShipIsItsCrewAndThePaneLeavesItToTheShipPassingThrough` reads what the body left behind is told, and that the crew is told nothing by it.
- Seen to fail: six faults, all caught: the pane's words given to the body left behind, its line on the action bar (both the vessel GameTest), its line sending it down in a ship (`PortalWordsTest`), the body told nothing (the GameTest), the old words, and a least ring of another height than the text says (`PortalWordsTest`).
- Known issues: none.
- Client look: a Colossus in lit panes at GUI scale 2 and 3: the line fits the 1280 x 720 window on one row at both (the open chat overlaps its first words until it fades). The Portal Frame's tooltip was read as text, not looked at. The chat line of a body left behind was not seen in a client.
- Left: the showcase's Frigate shell sign still says it sends a Shuttle down; it goes with the Frigate.

## Decisions pending (for the owner)
- (n1222y-da-portal-frame-words) The Portal Frame's text gives the least ring and says "bigger for a vessel", with no example size. The other choice is an example ("a small ship needs about 12 by 6").
- (n1222y-q-portal-ship-word) The message says "in a ship" where every other text calls a block ship a vessel (`ShipWordsTest`, `docs/design/ui.md`, "Names"). Default taken: the message exactly as asked, let through by name in that test. The other choice is "or in a vessel". Either way the line promises more than the rule gives: a vessel does not carry a Colossus down, it crosses and leaves the Colossus behind, so "in a ship" is true only after changing to a smaller body. A third choice is to end at "Go down in a smaller one."
- (n1222y-da-portal-left-behind) A too-big body whose vessel crosses without it has a line of its own, in the chat, since the pane writes its own line on the action bar every tick the body is in it. The other choice is the action bar.
