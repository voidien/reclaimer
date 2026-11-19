## Drifting asteroids PR 2: chosen small rocks drift by themselves when a player comes near (2026-11-19)

Build order step 8, the second of three drift PRs (the Drifting Asteroids Calls page, rows `n1119g-drift-*`, all answered as recommended on 2026-11-19). PR 1 (`drift-lift`) built the lift and `debug drift lift`; this one decides which rocks lift and when.

- `asteroid/DriftingRocks.look`, once a second for each player in deep space (a `LevelTickEvent` subscriber). It looks at the small rocks within `asteroids.driftApproach` (96) of the player, nearest first. A rock lifts when all of these hold:
  - it is chosen by a hash of its `noiseSeed` (`DriftingRocks.chosen`, `driftShare` 0.25): the same rocks in every world of a seed, whoever comes near first;
  - it lies at least `driftClearOfSpawn` (1,000) from the spawn;
  - it is untouched, as PR 1 defined it (snow on it drifts along), and not big enough to pull: a rock that pulls never drifts, so the one-in-four share is of the rocks that may drift (PR 1's `mayDrift`, in `smallNear`);
  - no addon cancels the new `api.event.AsteroidDriftEvent`, which can also change the push and the tumble.
- The cap: nothing lifts while the player has `driftMostNear` (12) drifting rocks within 256 blocks, and one look lifts at most two. So a field met at speed lifts over a few seconds, not in one tick.
- The push and tumble come from `driftSlowest`, `driftFastest` (0.2 to 1 block a second) and `driftMostTumble` (one turn a minute). `asteroids.drift` turns it all off.
- No saved data. A lifted rock's blocks are gone from where they were generated, so it is never untouched again, and that makes "once" free.
  - A chosen rock that is touched, cancelled, or refused by Sable waits a minute before it is looked at again. The wait is kept by its seed, in memory only.
  - A rock not all loaded is looked at again at the next look.
  - A rock passed over for the cap is not marked, so it can still lift while the player stays near.
- The field comes from the level's `asteroid_seed`, as natural gravity's does, so a datapack's own generator gets no drift (`DriftingRocks.field` is now null there; `debug drift lift` says so).
- `debug drift` adds a line with whether the drift by itself is on and its numbers. `debug drift lift` uses the config's speeds and still lifts any untouched small rock, chosen or not, firing no event.
- On the GameTest server the drift by itself is paused (`DriftingRocks.pause`, set in `TestEventListeners.onServerStarted`). A test world's rocks lie anywhere and its test players fly about them, so a rock lifted there would be a ship no test made. The tests call `look` with their own numbers, so no test sets config and none needs a batch of its own.
- Tests:
  - Unit tests in `DriftingRocksTest` (2 new): about one rock in four is chosen, always the same ones, a share of 0 or 1 holds, and a rock chosen at a tenth is chosen at a quarter; the push and tumble keep to the config's numbers, and a fastest set below the slowest gives the slowest.
  - GameTest `DriftingRockGameTests.aLookLiftsTheChosenRockNearAPlayerAndLeavesTheOther`: of two untouched rocks near a player, the chosen one lifts whole and the other keeps every block; addons are told of the right rock once; a push an addon set (2 blocks a second east) is the one it drifts at; a second look lifts nothing.
  - GameTest `aLookLiftsNothingPastTheMostNearTheSpawnOrWhenAnAddonSaysNo`: a chosen, untouched rock stays while the player already has its most drifting rocks round it, while it lies 500 blocks from the spawn, and when an addon cancels; once cancelled, it is not lifted at the next look either.
  - Each uses its own chosen seed and forgets any wait an earlier run left for it, since tests in one batch run side by side.
- Docs:
  - `docs/design/machines-and-materials.md` ("Drifting rocks": what PR 2 built);
  - `docs/design/extension-points.md` (the `AsteroidDriftEvent` row);
  - `docs/debug-commands.md` (`debug drift`).
- Seen to fail (8 of 8, `tools/fault.py`): every rock chosen (a look lifted both rocks and told addons of 2); the cap dropped (a rock lifted with the player's most drifting rocks round it); the spawn check off (a rock 500 blocks from the spawn lifted); the cancel ignored (an addon's no: 1 lifted); the minute's wait ignored (a rock an addon said no to lifted at the next look); the push taken from the rock's own motion, not the event's (0.223 east in 20 ticks, not 2 blocks a second); in `DriftingRocksTest`, the seed's hash mix removed (0 of seeds 1 to 1,000 chosen) and the fastest-below-slowest guard removed (1.57 for a slowest of 2).
- `debug drift why` now says for each rock that may drift whether the drift by itself would lift it: "chosen to drift by itself", "not one of the 25% that drift by themselves", or chosen but too near the spawn (`DriftDebug.byItself`). Without it, a real world's look that lifted nothing could not tell chance from a fault.
- Fixed with it: `debug drift` listed every drifting rock as "0 blocks". It counted `Ships.blocksOf`, which holds only block entities, and a rock has none. It counts `StationAssembly.blocksOf` now, every block. drift-lift's readout had it too.
- Client look (w17's vrtest world, real rocks at 2873 528 -3503):
  - At 25%, none of the 6 rocks that may drift there lifted in 50 s. About one time in five that is chance, and `why` could not say which. The why line above was added for this.
  - At 100% (`driftShare = 1.0` in the run's config for this look, set back after), the 6 rocks lifted by themselves as the player came within 96, 2 of them at login. All 6 drift at 0.22 to 0.83 b/s, tumbling 0.05 to 0.90 turns a minute, and the client saw each where the server had it (0.0 off, 1 tick behind).
  - `why` afterwards read "chosen to drift by itself" for each, its places air, with 0 blocks round it.
  - The rocks render with their snow on (photos `dauto2-15`, `dauto2-35`), at 118 fps.
  - The "0 blocks" in `debug drift` showed in this look; the fix came after it and was not seen in a client.
  - The snow had grown, 18 to 33 blocks on one rock, as w17 did not yet have space-snow.
- Next, PR 3: the watch drone warns of drifting rocks on course too.
