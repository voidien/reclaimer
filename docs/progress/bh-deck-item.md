## Black holes: an item on a vessel's deck is tested, and the HUD and death checks seen in the game (2026-11-14)
A test-only follow-up to Black holes Phase 2, PR 10. `BlackHoleLooseGameTests.anItemOnAVesselsDeckIsLeftToItsVessel`: a 5 x 5 iron deck 3.5 edge radii out on +x -z, an emerald lying on it. Sable tracks the item as standing on the deck (checked after 5 ticks), and over 30 ticks, while the black hole pulls the deck some 14 blocks, the item moves under 0.75 blocks across it (0.28 measured). With the aboard skip taken out of `BlackHoleGravity.pullLoose` it slides 1.88 blocks (the deck's friction holds it back), and the test fails. This closes PR 10's known issue "an item lying on a vessel's deck is left to its vessel: not tested"; an item in a ship's plot is still covered only by the edge's own tests.

`docs/debug-commands.md`: `/vrphoto blackhole <out> <edge>` now says `out` is the distance to the edge, not to the middle.

**Client checks of Phase 2, done 2026-11-14 in the test client (`tools/client-test/quick.sh`), all as designed:**
- PR 8 (the HUD rows), closing its known issue that the smallest GUI and the Helm were not seen: at 320 x 240 the body's row reads "HOLE 124 b" in amber and "HOLE 40 b" in red; at 427 and 480 wide the middle forms ("NO RETURN IN 76 b", "NO RETURN: EDGE 40 b") show, at 640 wide the full forms; all fit. At a Helm only the pilot's row shows ("HOLE 100 b", amber) and the body's row is hidden.
- PR 4 (leaves nothing), closing its known issue that the messages were not seen: a main body's death reads "Dev crossed a black hole's edge" and respawn works. A shell hurt by `void_reclaimer:black_hole` (`link spawn drone`, `link force`, `/damage @s 1000 void_reclaimer:black_hole`) puts "Shell gone for good, and all it carried. Nothing is left to salvage. [Placeholder, lore text pending.]" in chat, the mind goes home, and no death screen shows.

## Known issues
- The death screen's placeholder line says "Restoring from the last backup" after a black hole death too, which leaves nothing to restore (see "Ideas").

## Ideas for the owner
- The death screen's line chosen by `#void_reclaimer:leaves_no_wreck`, so a death that leaves nothing says so instead of "Restoring from the last backup".
- No reviewer read this PR (rule 9: a test and docs only).
