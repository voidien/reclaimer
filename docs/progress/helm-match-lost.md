## 2026-11-17: the pilot is told when a speed match is dropped for distance (`n1116z-ap-match-end-hud`)
The owner answered the Running page's row `n1116z-ap-match-end-hud` "Build it" (2026-11-17). Until now a pilot who had matched speed with a vessel found the match gone only by feeling the dampener stop the ship dead.

- **The change:** `HelmBlockEntity.matchedVessel()` drops a match once the vessel is gone or past the range it is kept in (one and a half times `ship.helmMatchRange`, `SpeedMatch.KEEP`). When the drop is because the vessel is still there and too far, and a pilot sits in the chair, the pilot gets an action-bar line, "Matching speed: OFF. The vessel is more than N blocks away; the dampener stops you dead." (`message.void_reclaimer.match_speed_lost`, N the kept range). A match lost because the vessel is gone, or because the Helm is on no ship, says nothing: there is nothing for the pilot to act on, and a script that kept pace is told by `vr_autopilot_done` `out_of_range`.
- **Told once:** the drop clears the match, so the next tick has nothing to drop and tells nothing. `HelmBlockEntity.matchLostTold()` is the game time of the last telling (-1 for never; not saved), the seam the test reads.
- **Test:** `AeronauticsGameTests.aPilotIsToldWhenTheMatchedVesselDriftsOutOfRange`: a seated pilot matches a second vessel (nothing told, the match reads its name), the vessel is moved far past the kept range, and six ticks later the match reads nil, the pilot was told and still sits.
- **Lang:** `en_us.json` regenerated for the new line.
- **Client look:** the line is the same kind as `match_speed_off` (an action-bar message, no new screen); not looked at in a client yet.

- **The test keeps the vessel loaded:** the first GameTest run found the pilot told nothing, because the vessel it sent 140 blocks off was in no loaded chunk, so Sable unloaded it and the match was dropped as a vessel that is gone. The test now forces the chunks round the vessel's new place, and the real drift (a vessel in range of loaded chunks) is what it checks.

### Decisions pending (for the owner)
- **Is a match lost to a vanished vessel told too?** The row said "the pilot told when a match ends out of range". The default tells only the distance case, which the pilot can act on (fly after it, match again). A vessel that is gone (unloaded, scrapped) says nothing, as before; telling that too is one more line in `matchedVessel()` with a message of its own.

### Ideas for the owner
- None.
