## Tests: one helper pair breaks and mends the main body in the link (2026-12-18, homebreak-helper)
- `TestPlayers.breakHome(helper, player)` and `TestPlayers.mendHome(helper, player)` break and mend the main body waiting in the link exactly as `link break-home` and `link mend-home` do (`debug/HomeBreak`: its `body` moved aside under `vr_debug_broken_body`, so it can't be read), failing the test if the command refuses; `breakHome` gives back the broken tag. Test-only: no command, no save, no player text.
- Switched to it, with no change to what they assert: `DroneHopGameTests.aHopFromADroneWithAnUnreadableMainBodyTakesItsThingsIntoTheShell` and `aStuckDroneBodysThingsOutliveACrashBeforeRestart` (each removed the `body` by hand and rebuilt the link, one dropping its `aboard`), `LinkSwapGameTests.anUnreadableMainBodyLeavesThePlayerInTheShell` (broke by hand, mended by putting the old link back), and the 8 break-home and 1 mend-home calls of `LostUnreadableHomeGameTests` (their own `source` helper goes). Left by hand on purpose: `LinkSwapGameTests.breakHomeAndMendHomeMakeTheMainBodyUnreadableAndBack` (the commands' own test, which damages a tag another way to see break-home refuse it) and the census test's broken `active_tool`.
- Tests: the switched tests above. Seen to fail: 3 of 3 faults (`~/Projects/reclaimer-audit/solo-1218/homebreak/faults.txt`): a drone-to-drone hop not refused with the main body unreadable, the wake taking an unreadable main body as lost, and the helper's mend that does not mend.
Not seen in a client: test-only.
Closes: n1121b-homebreak-helper
Left: none.

## Decisions pending (for the owner)
- (n1218h-da-homebreak-place) The pair lives in `TestPlayers` (beside the other per-player test helpers), not a new harness class, and the hop tests now break the main body the debug command's way (body moved aside) rather than deleting it: both leave a tag `BodySnapshot.load` refuses. Test helper, decided alone.
