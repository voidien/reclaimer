## Relics: crawlspaces only a Drone fits, to a small cache (2026-12-09, wreck-crawlspaces)

- `api/relic/RelicDesign` gains an optional `crawlspace`, a loot table (data first; none by default): a built wreck then has a crawlspace cut under its floor (`relic/Crawlspace`, pure): a one-block hole in the floor, a one-block shaft down, and a tunnel one block high and wide, 5 long, with solid wreck all round it, to a Relic Locker holding that loot at its end. A Mech, two blocks tall, can't go along it; a Drone can (row n1207c-crawlspaces). Cut after the damage and before the heavy parts, which keep out of it. A wreck with no room for one has none.
- The cache's loot, `relic/cache` (placeholder amounts): 2 to 3 stacks of plates, circuits, a motor or a power cell, and a schematic one time in four, rolled as a medium ship wreck's. It is never the wreck's prize locker.
- The ship designs from the transport up have one: transport, ark, great ark.
- `Relics.Placed` gains the loot it holds in place of its design's (null for the rest).
- Tests: `CrawlspaceTest` (every hull 38, 50 and 62 long has room, over 40 seeds; the tunnel is open, one block high, the cache at its end, nothing else taken; the same seed cuts the same; a wreck with no solid ground has none); `CrawlspaceGameTests.aDroneCrawlsToTheCacheAndAMechDoesNot` (an ark written to the world round its cache: a Drone's box fits the tunnel's last step, a Mech's does not; the cache is a locker with the cache's loot, and it rolls something) and `CrawlspaceGameTests.aCrawlspaceLeavesTheRestOfTheWreckAsItWas`.
- The cut draws from a random of its own (the wreck's seed plus `Crawlspace.SEED`), so it takes nothing from the wreck's: `CrawlspaceGameTests.aCrawlspaceLeavesTheRestOfTheWreckAsItWas` builds the ark with and without its crawlspace over five seeds, and every other block (lights and heavy parts aside, which follow the blocks) is the same, less the hole, shaft, tunnel and cache spot. A design with no `crawlspace` builds exactly as before; old designs load as they were (the field is optional).
- Seen to fail (tools/fault.py, 7 of 7 caught): `CrawlspaceTest` by a tunnel one step short, by the cut blocks left in, and by a tunnel two blocks high; `aDroneCrawlsToTheCacheAndAMechDoesNot` by the cache given the wreck's loot and by the ark's generated JSON naming another loot table; both GameTests by the cut cells not used.
- Docs: `docs/design/relics.md`, `docs/design/extension-points.md` (the relic design's new field).
- Not seen in a client: owed to the stretch's batch client look (crawling into a wreck's crawlspace as a Drone).
- Old wording: none.
- Known issues: a small transport (under about 30 blocks long) often has no room under its floor for a crawlspace, so it has none; the hole in the floor is a plain gap.

## Decisions pending
- n1208j-cache-loot (open): what a crawlspace's cache holds. Default taken (placeholders): 2-3 stacks of plates (1-3), circuits (1-2), a motor or a power cell, and a 25% schematic of a medium ship wreck. Options: keep; richer (an artifact chance too); poorer (one stack).
- n1208j-crawlspace-which (open): which wrecks have a crawlspace. Default taken: the ship designs from the transport up. Options: keep; the minds' wrecks too; only the large ones.
- n1208j-da-crawl-shape (decided alone): a 1-block hole, a 1-block shaft and a 5-long tunnel; why: 5 keeps the cache out of a Mech's reach from the shaft, and the shape works under any built wreck's floor.
