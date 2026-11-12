## Station Anchor A2, part three: the screen and warnings (2026-11-12)
The last of the three A2 PRs the owner approved ("Go, all three").
- **The screen** (`client/screen/StationAnchorScreen`, now 176 x 207; the chest and inventory moved down 27 px): a "Hold: on/off" button on the title row, "Reserve  N / M FE" with a bar (green, amber under a quarter, red when empty), and a state line: "Not a station yet", "Holding" with "N FE/t, T left", "Switched off" or "Reserve empty: drifting". Hovering the state line shows the assemble or set-down text as a tooltip; a plain use no longer writes it to the action bar.
- **The menu** (`StationAnchorMenu`): nine more data slots. A data slot carries 16 bits, so the reserve, capacity and block limit go in two halves and `join` puts them together. Button 2 flips the hold switch.
- **Goggles and Jade:** one more line, the state with the percent (`anchor_state` and `anchor_percent` in the update tag; the chest is never in it).
- **Warnings** (`StationAnchorBlockEntity.warn`): one chat line to the owner when a holding Anchor's reserve falls under config `station.anchorLowReserve` (0.25; 0 never warns), with the percent and the time left, and one when it runs out. Both are ready again only after the reserve has been above the share, or the Anchor was switched off or set down. The two flags are saved.
- **Pure rules** (`AnchorRules`): `state`, `percent` (never 0 while anything is left), `low`, `secondsLeft`. The state is four int constants, not an enum.
- **Tests:** `AnchorStateTest` (unit); `AnchorScreenGameTests.theAnchorsScreenShowsItsReserveAndItsOwnerIsWarned` (the menu's numbers over 65,536, the switch button, the update tag, and the warnings: low, empty, nothing more on a trickle that runs out twice, low again after a refill).
- **Fault checks, all caught:** the empty flag forgetting itself on a trickle ("a trickle that ran out twice more: [low, empty, empty, empty]"); the hold button doing nothing; the reserve's high half sent as 0. The first was **not** caught at first: the test's trickle of 5 FE was under one tick's upkeep (10 FE), so it was gone before the Anchor looked. The trickle is now two ticks of upkeep and one more.
- **Seen in the client** (unassembled Anchor at 20,000 of 100,000 FE): the button, the reserve line, the amber bar, "Not a station yet" and its tooltip, the chest line; `quick.sh gui` reported no overlaps; Jade's box shows "Reserve 20%" and fits. **Not seen:** the "Holding" line with its "N FE/t, T left", because my sneak-use from the test client did not assemble the Anchor (the first try had nothing connected; the second, on a 3 x 3 deck, did not take). The GameTest checks those numbers; the look is still owed.

## Known issues: the Anchor's screen and warnings
- The screen's amber line is fixed at a quarter; it does not follow `station.anchorLowReserve`. Syncing it is one more data slot.
- The owner must be online to be warned; nothing is kept for later.
- The update tag is resent whenever the percent changes, at most once a second (`StationGoggles`).
- The dim second and third inventory rows in the screen are the body's locked storage slots, not a fault of this screen.
- The "Holding" state line has not been seen in the client (above).

## Decisions pending (for the owner)
- **The Anchor's low-reserve line** (`n1112c-anchor-low` on the running decisions page): I took 25% of capacity, one chat line at low and one at empty, each once until the reserve has been back above the line. Say if the share, the wording or the channel (chat, toast, HUD) should differ.

## Ideas for the owner
- A CC event (`vr_anchor_low`, `vr_anchor_empty`) and an addon event when the reserve goes low or runs out, so a computer can throttle the station or call for charge.
- Send the low share to the screen (one data slot), so the amber bar follows the config.
- A `scene anchor` debug scene: a small assembled, charged station with an Anchor. Seeing "Holding" in the client took two failed tries by hand.
