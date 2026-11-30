## UI: the Probe Launcher's X and Z aim boxes show a coordinate at the world border whole (2026-11-30)
- **What changed:** known issue L146. The X and Z boxes were 59 px, eight characters, so a coordinate past 9,999,999 either way lost its sign while not being typed (`/vrphoto screen probe`'s made-up aim, -29,999,999, showed so), and the row was full. The panel is now 182 px wide, 6 more than a chest's, and the X and Z boxes 62 px, nine characters whole: "-29999999", the world border. The player's inventory and hotbar move 3 px right to stay in the middle (`ProbeMenu.INVENTORY_X`, 11), and the button column stands against the right inner edge as before (`BUTTON_X` worked out from the width). The Y box keeps 38 px ("-2032").
- **Tests:** `ProbeLabelsTest.eachBoxShowsAWholeCoordinate` measures "-29999999" in the X and Z boxes; new `theInventoryStandsInTheMiddleAndTheButtonsAtTheRight`: the inventory as far from either side, the buttons ending at the right inner edge.
- FAULTS_RESULT
- Decided alone (screen layout): a panel 6 px wider than a chest's, rather than a narrower Y box (which needs its 38 px for "-2032") or a smaller font; row `n1130w-da-probe-wide`.
- Docs: `docs/design/ui.md` ("The Probe Launcher's aim boxes"); known issue L146 deleted.

CLIENT_PENDING

## Decisions pending (for the owner)
- None.
