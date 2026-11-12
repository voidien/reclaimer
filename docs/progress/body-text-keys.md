## The Body tab's text buttons take the keyboard (i001, 2026-11-12)

- **What:** the area filters over the socket tree, [Remove], [Remove module], [Repair] and the chips (casing, trail, a blueprint's actions) are Tab stops now, on the Replicator's Body tab and in the assembly view. Enter does what a click does; the narrator reads the button's words; a ring shows where the keyboard is.
- **How:** `BodyPanel.press` adds the click region and gives the place one of 24 `TextSpot` widgets, as `spot` does for part places (UI 4.4f). Clicks still go to the regions.
- **Seen in the client:** Tab reached the "Arms" filter, Enter filtered the tree to the six arm sockets, and the chip kept its ring. `quick.sh gui` now names the chips instead of "body N". [Remove] and [Repair] were not pressed by key in the client.
- **Left of i001:** the colour swatches (they have no words to read).

## Decisions pending (for the owner)

- **Swatches wait for words.** A swatch as a Tab stop needs something for the narrator to read. Default taken: left click-only. Options: "Colour 3 of 8" (one new lang key), or a name per colour (eight keys, yours to word).
