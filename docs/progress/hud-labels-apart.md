## HUD: marker labels from every layer keep apart (2026-11-11)

- Every marker layer (stations, the death mark, the way home, the dust cloud, relics, wrecks and shells, ore) places its label through `HudKeepOut.label`, which keeps the labels drawn this frame and steps a new one a line clear of them. Before, each layer only knew its own labels, so a wreck's, a shell's and a station's labels at one edge drew over each other at small GUI sizes.
- The stepping is the pure `KeepOut.label` (`KeepOutTest`, three new tests; two faults caught: a label that does not move, and one that turns back up after a top piece moved it down).
- Seen in the test client at all eight GUI sizes (`quick.sh hud`): an Anchor's, a station's and a wreck's labels on one spot stack a line apart, at the centre and at the right edge; two frames in a row place them the same.

## Known issues

- Marker labels can still draw over Jade's box at GUI 427 and 320 wide: the placer does not know that box (`JadeClearance` is separate).
- The "Anchor Hadar" label over a distance number was not shot again; it is the same kind of overlap and should be gone.
- Three or more marks on one spot give a stack of labels with the marks themselves still on top of each other.

## Ideas for the owner

- A `hud_setup.txt` state `marks` (a station, a shell and a wreck near the player, turned to put them at one edge) would let the HUD sweep check marker labels in one command; today it is set up by hand.
