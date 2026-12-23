## 2026-12-22: The portal's line promises no ship (`portal-line-short`)
- A body too big for the portal reads "This body is too big for the portal. Go down in a smaller one." (the owner's answer to row n1222y-q-portal-ship-word). It ended ", or in a ship", which a vessel does not do for a Colossus: it crosses and leaves it behind.
- No text outside the story says "ship" now, so `ShipWordsTest` lets no line through by name any more.
- Old wording: "or in a ship"
- Tests: `PortalWordsTest.aBodyThatStaysInOrbitIsToldWhatGoesDown` (the words), `ShipWordsTest.onlyTheStorySaysShip`.
- Seen to fail: the old words, in the generated language file (both tests).
- Known issues: none.
- Not seen in a client: the line is shorter than the one looked at in `portal-words`.
