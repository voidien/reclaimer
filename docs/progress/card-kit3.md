## UI: the toasts' and hint cards' card in kit 3 (2026-12-11, card-kit3)

- The UI redo's step 16 ("hint card and toasts restyled", the 12-02 audit): `Kit.card`, which the hint card (`HintCardLayer`), the milestone toast (`MilestoneToast`) and the notice toast (`NoticeToast`) draw, is now kit 3: the HUD's ground as solid as the screens' opacity (`hud.screenOpacityPercent`) says, in a 1 px andesite edge, with a 2 px cyan bar down its left inside the edge. Before, it was kit 2: the plum inside a steel rim and a dark outline. Text still starts at x + 8 and stays solid.
- A card has no backdrop tint under it, so its ground never goes below 90% solid (`Kit.CARD_FLOOR`, `Kit.cardGround`), whatever the opacity option says: at the default 80% the card is 90% solid, and every text colour reads on it over a sun.
- Tests: `KitColoursTest.everyTextColourReadsOnACardOverTheBrightestBackdrop`: every text colour on a card's ground over the brightest stand-in (the sun), at the opacity option's lowest and its default. `tools/fault.py`: 2 of 2 faults caught (no floor; a 60% floor).
- Client look: in the test client (`vrtest`, w84, GUI scale 2), `hint show @s tool` put up the "Tool mount live" card above the hotbar and a milestone grant brought the "Log 0003: Foothold" toast at the top right: both in the kit 3 card (the dark ground with the world faint behind it, the andesite edge, the cyan bar), their words as before.
- Known issues: none.
- Ref: `card-kit3`.

## Decisions pending (for the owner)
- (n1211j-da-card-kit3) Toasts and hint cards are kit 3 cards: the HUD's ground at the screens' opacity, an andesite edge and the cyan bar, matching the kit 3 screens and plates.
- (n1211j-da-card-floor) A card's ground is never less than 90% solid, whatever `hud.screenOpacityPercent` says: with no backdrop tint under it, the red warning text read at 1.8:1 over a sun at the default 80%.
