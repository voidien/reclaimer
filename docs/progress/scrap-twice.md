## 2026-12-22: Scrapping a parked body takes two sneak-clicks (`scrap-twice`, the owner's "Build it" on n1222z-idea-scrap-twice)
- Sneak and right-click on your own parked body asks first, on the action bar: "Do that again to scrap this body. Its parts and cargo stay in the wreck." A second one on the same body within three seconds scraps it. Another body, or a late click, starts over. Shift is also the key that flies down, so one slip no longer costs a body.
- The three seconds are those of the Leave Shell key and of Break Down.
- The question is the server's: `link/ScrapAsk` (the body and the game time, on the player, never saved), asked in `Wrecks.scrap`. A held button cannot answer it: a press is one click on a body, whatever it repeats (`client/input/UsePress`, unchanged).
- A wreck is salvaged with one click, as before. Someone else's body still says it is not yours, with no question.
- Machines: a Deployer never sneaks, so its click neither scraps its owner's body nor climbs into it, as before. A machine whose fake player does sneak has nobody to ask, so it scraps at once, as before.
- No tooltip, Jade line or Codex page spoke of the sneak-click, so none changed. `docs/design/body.md` and `plans.md` follow.
- Tests: `ScrapAskTest`; `ScrapTwiceGameTests` (one click asks and two scrap, with the parts and cargo in the wreck as the text says; two bodies; too late; machines). The older tests that scrap a body click twice now.
- Seen to fail: `tools/fault.py`, four unit faults (another body, a tick early, a tick late, an ask from a later clock), all caught. Four GameTest faults, all caught: no question asked, any body confirms, no time limit, a machine asked too.
- GameTests, run together with `fabricator-sort`: 71 of 71 main tests passed (`ScrapTwice`, `LinkLedger`, `RemoteShell`, `Climb`, `LostUnreadableHome` and the storage classes). `runData` from an empty cache changed nothing.
- Left: the five restart tests whose first half scraps a body were changed to click twice and have not been run since: `aScrappedShellStaysAWreckAfterACrash`, `aShellScrappedBeforeAnySaveKeepsItsIssuedPartsAfterACrash`, `aSalvagedWreckIsNotDoubledByACrash`, `aSalvagedSavedWreckIsNotDoubled`, `aSalvagedOldWreckIsNotDoubled`.
- Not seen in a client: the line on the action bar, and a held button at a body in play.

## Decisions pending (for the owner)
- (n1222z-da-scrap-twice-words) The question's words: "Do that again to scrap this body. Its parts and cargo stay in the wreck." Default taken: these, as short as the action bar needs.
- (n1222z-da-scrap-twice-machines) A machine whose player sneaks scraps its owner's body with one click, as before. Default taken: kept, as it has nobody to ask; no Create machine sneaks.
