## The Station Anchor's screen turns amber where its owner is warned (2026-11-15)
- The Anchor's reserve bar turned amber under a quarter of its capacity, its own number, while the owner's toast comes under config `station.anchorLowReserve` (a known issue from Station Anchor A2). The menu now sends that share as a thirteenth number (`StationAnchorMenu.LOW_SHARE`, in whole thousandths, `thousandths`), and the screen's bar and state line turn amber under it (`StationAnchorScreen.colour`), so a world set to warn at a tenth shows green at 24%, and one set to 0 never shows amber. The config's comment says toast, not chat, as the warning has been since 2026-11-12.
- Tests: unit `StationAnchorScreenTest` (the colour at shares 0.25, 0.1, 0.5 and 0; the thousandths, rounded (0.0016 is 2) and held to 0 to 1); GameTest `AnchorScreenGameTests.theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned` also reads the share from the server's menu; `DebugScreensTest` makes the made-up Anchor fill the new number.
- Docs: `docs/design/ships-and-stations.md` (the A2 screen; the limit is gone).

## Known issues
- This replaces the known issue "The screen's amber line is fixed at a quarter; it does not follow `station.anchorLowReserve`".
