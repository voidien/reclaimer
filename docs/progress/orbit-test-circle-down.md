## Tests: the orbit readout's circling deck comes down before it can be left in orbit (2026-12-01)
- **The red full CI:** the full CI of b387d3586 (on the Omen, batch order seed 213040896) failed one test, `anAnchorThatCannotPayLetsItsStationDriftInSlowlyAndHoldsItAgainWhenCharged`: "an Anchor that cannot pay let its station fall into the black hole within 10 s (fastest seen 2.288 b/s, cap 1.00)". Its deck fell at no more than 2.3 b/s toward the black hole, yet was gone within 10 s.
- **The cause, from the run's log:** `debugOrbitReadsTheRealBlackHoleNearest` (`BlackHoleGameTests`, batch `black_hole_orbit_readout`) sends a deck round the black hole nearest spawn at a circle's speed, 5 edge radii out. By its last look it has flown out of its loaded chunks, and the tidy-up skips a deck no longer loaded, so it stayed in orbit in the saved chunks. In this order that batch ran two batches before `anchor_black_hole`, whose four tests use the same black hole at the same 5 radii: loading their chunks loaded the old deck, the orbit catch-up put it on its ring ("The vessel vr_test_orbit_circle ... caught up 9.7 s away: ON at (10050.3, -761.5, 7817.4)", 120 blocks from the hole's middle at (9949.5, -761.5, 7752.5)), about 25 blocks from the failing test's deck and moving at about 22 b/s along the ring, and it knocked that deck into the hole. In the fixed order the anchor batches run first, which is why it never showed before.
- **The fix:** the circling deck is taken down right after the first look reads it (a quarter second in, still in its loaded chunks). The second look reads only the falling deck, as before. Test code only.
- **Tests:** the main suite's lane 1 of 2 in the failing order (`tools/gametest.sh --chunk-saves --lane 1/2 --shuffle 213040896 main`) passed in 185 s, `anAnchorThatCannotPay...` with it, and the circling deck no longer turns up later in the log.
- Not seen in a client: test code only.

## Ideas for the owner
- (n1201c-left-vessels-check) **A check after each GameTest batch names the test vessels still loaded or saved** (any sub-level named `vr_test_*`), as `VR_LEFT_PLAYERS` does for players: this leftover took a shuffled full CI to find, and only because its catch-up line named it.

## Decisions pending (for the owner)
- None.
