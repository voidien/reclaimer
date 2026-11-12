## Station Anchor screen: seen holding, and a long name no longer runs under the switch (2026-11-12)
The look owed from A2 part three, done in the showcase world (`quick.sh start vrshowcase`, the `station_anchor` exhibit, a Creative Energy block set on the Anchor with `/setblock` at its own block position, which `debug look`'s text gives).
- **Seen in the client:** Jade reads "Holding, reserve 100%"; the screen reads "Reserve 100,000 / 100,000 FE", a full green bar, "Holding" in green with "10 FE/t, 8 min left" on its right, and "Chest: 4 slots" for the 27-block station. A click on the switch turns it to "Hold: off" and the state line to "Hold off: drifting" in grey, with no use figure. `quick.sh gui` reports no overlaps.
- **Fixed:** the station's name ran under the "Hold: on" switch when it was long ("Showcase station_anchor"). `quick.sh gui` could not see it, as the title is not a widget. The title is now cut with an ellipsis to the room left of the switch (`StationAnchorScreen.fit`). Client-only; seen in the client, no test.

## Known issues: the Anchor's screen
- The cut name is shown whole nowhere on the screen; Jade and the goggles show it whole.
- In the showcase, Jade's box sits over the crosshair at GUI scale 3 while one stands close to the Anchor. That is where Jade is set in the test client, not something of ours.
