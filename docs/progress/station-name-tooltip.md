## A station's cut name shows whole under the mouse (2026-11-15)
- The Station Anchor's and the Station Core's screens cut a long station name with an ellipsis, and the whole name showed nowhere on them, only in Jade and the goggles (a known issue from Station Anchor A2). Hovering the cut name now shows it whole in a tooltip, wrapped at 190 px as the Anchor's state tooltip is (`StationAnchorScreen.overCutName`, `nameTooltip`; both screens' name room is one method, `nameRoom`). A name shown whole has no tooltip.
- Tests: unit `StationAnchorScreenTest.aCutNameShowsWholeOnlyUnderTheMouseAndOnlyWhenCut`. Faults: 2 of 2 caught (the tooltip on a whole name; the hover reaching past the cut name over the switch).
- Client check at GUI 3: hovering "Hadar Deep Orbital..." on the Anchor's picture and "Hadar Deep Orbital Foun..." on the Core's shows "Hadar Deep Orbital Foundry Complex".
- Docs: `docs/design/ships-and-stations.md` (the A2 screen).

## Decisions pending (for the owner)
- The whole name shows as a hover tooltip, not by a smaller font or a second line: the screens keep their layout, and nothing shows until the mouse asks. Undo: drop the `nameTooltip` calls.

## Known issues
- This replaces the known issue "The cut name is shown whole nowhere on the screen; Jade and the goggles show it whole."
