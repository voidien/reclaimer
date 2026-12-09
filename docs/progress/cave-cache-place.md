## Asteroids: an ice cave's cache sits at a random spot on the cave wall (2026-12-09, cave-cache-place)

- From n1209c-cache-place (the owner, 2026-12-09): "At a random spot on the cave wall". `AsteroidHollows.Hollow.cacheAt` now walks from the cavern's middle along a direction drawn from the giant's seed (a salt of its own, so the hollow and the cache share are unchanged) to the first rock cell; the locker's face is its side whose neighbour is carved that looks most back along the walk, so it still opens onto the cavern (a cluster there is still cleared, `IceCaches`). A draw that leaves the giant (out through the crack) or finds rock with no open side is drawn again, up to `CACHE_DRAWS` (16), then the old far wall (`Hollow.farWall`, kept) is taken. Same seed, same spot, at every load; caves already generated keep theirs.
- No locate or debug readout reads the cache yet; `IceCaches.cacheOf` is the one place that says where it is, and the GameTest and placement read it, so anything that later points at it follows.
- Tests: `AsteroidHollowsTest` (unit, 8 now): `anIceCavesCacheLiesInItsWallFacingTheCavern` (the cache and the far wall each in the giant's rock with an open face, the same cell every time, the far wall on the far side from the crack) and the new `anIceCavesCacheIsAtARandomSpotOnItsWall` (of 200 caves 50 to 150 on the crack's side of the cavern's middle, fewer than 20 in the far wall's cell, every face looking back into the cavern). `AsteroidGameTests.anIceCaveHoldsAFrozenCacheOnce` reads the spot through `cacheOf`, unchanged.
- Seen to fail: 2/3 unit faults. Caught: the far wall always taken ("0 of 200 caches on the crack's side of the cavern"), the open side not checked for a carved neighbour ("its face is open to the cavern"). Not caught: the face's preference turned to look along the walk instead of back: a wall cell's only carved neighbours face the cavern, so it picks the same side in practice (an equivalent fault, left).
- Docs: `docs/design/machines-and-materials.md` ("Hollow asteroids and crystals").
- Not seen in a client: an ice cave's locker in its wall, for the stretch's batch client check (find a hollow ice giant far out in new chunks).
- Known issues: none.

## Decisions pending (for the owner)

- (n1209m-da-cache-face-open) The locker at its random spot keeps a face open to the cavern, with a cluster in front cleared, so it can be found by looking round the cave rather than cut out of the ice; the far wall stays as the fallback after 16 draws.
