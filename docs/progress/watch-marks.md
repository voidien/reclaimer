## 2026-11-19: the watch drone, PR 4: rock marks on the owner's HUD
**What:** the last of the watch drone's four PRs, from the Watch Drone Calls page taken as recommended (`docs/design/plans.md`, "Watch drone"): the owner sees where the rocks on course for a watched pad are, as a Storm Scanner shows rocks near the body.

**Built:**
- **Which rocks** (`helper/WatchMarks.onCourse`, common code, entity lookups only, so nothing loads): each debris rock on course for a pad one of the player's own drones is watching from, by the same rule the warnings use (`WatchSight.onCourse`, `helper.watchRange`, 64 blocks). Drones up to 160 blocks off count, as far as the client is sent one.
- **The marks** (`client/hud/RockMarkerLayer`): those rocks get the scanner's rock mark (colour and shape), with or without a Storm Scanner fitted; with one, the rocks near the body are marked as before. An ion storm blinds both.
- **The drone's owner is synced** to the client (`HelperDrone.syncedOwner`, set wherever the owner is set and on load). Nothing new is saved.
- The client counts a rock's life from when it first sees it, so a rock that fades out before it reaches the pad can stay marked for its last moments.
- Docs: `docs/design/plans.md` PR 4 done, `docs/design/ui.md` "Rock marks".

**Tests:**
- GameTest `CCDroneJobGameTests.aWatchDronesOwnerIsShownTheRocksOnCourseForItsPad` (x 530 200): a rock passing 8 blocks over the pad is listed for the drone's owner and not for another player beside them; a drone loaded from its save tells its owner; with the pad gone, nothing is listed.

Seen to fail (`tools/fault.py`, 3 of 3 caught): no owner filter ("another player was shown" the rock); no watching check ("with its pad gone the owner was shown" it); the owner not synced ("the owner was shown []").

Client look (2026-11-19, the stretch's client pass): a watch drone at a pad (0 64 -6) and a debris storm (`weather start void_reclaimer:debris_storm`), the player in survival (the weather skips creative players) on a Drone with no Storm Scanner (it would not fit: tier too high): small orange rock marks showed on the screen's left edge and above the hotbar for rocks out of view round the pad. They are the Storm Scanner's own rock mark, 3 GUI pixels across, and easy to miss.
