## Flight: softer crashes (2026-12-13, crash-softer)
The owner, in the play test, found a bump at walking pace hurt a body and a head-on hit killed it. Their answers of 2026-12-13 on the Running page set three defaults:
- `gforce.instantLimit` 30 → 62.5 g: a hit harms a body from 5 blocks a second, not 2.4 (row n1213a-q-crash-harm-start). A move's G-force reads the same limit, as the row said.
- `crash.atTopSpeed` 1.0 → 0.5: a head-on hit at top speed takes half the health under the plating (row n1213a-q-crash-top-share).
- `crash.wearsFirst` false → true: a crash wears the frame, then the other sections and modules, each to half, before health (row n1213a-q-crash-wears-first).
- An old `void_reclaimer-common.toml` keeps its old values: `ConfigStale` names all three in the log (wearsFirst's old default is now off, since 2026-12-13). Edit or delete the file, the play-test server's too.
- The wording that said 2.4 blocks a second at 30 g now says 5 at 62.5 g (`BodyCrashEvent`, `BodyCrash`, `CrashRules`, `GForce`, `ModItems`, `docs/design/plans.md`, `docs/design/extension-points.md`); `config_defaults.txt` and `ConfigStaleTest` follow.
- Tests: `CrashGameTests` read the new defaults: a head-on hit at top speed takes half a worn body's health and a second destroys it (`aHeadOnHitAtTopSpeedDestroysABody`), plating soaks up the share (`platingSoaksUpAHit`), a burn takes no less (`aBurnDoesNotSoftenAHit`), and the hint, second-report and adventure tests wear the body to half first, as a crash now wears a fresh one. With `crash.wearsFirst` off, a crash still takes health at once (`aCrashTakesAFreshBodysHealthAtOnceWhenWearsFirstIsOff`, its own batch). The band between the harm speed and the safe speed is empty by default (both 5 b/s), so `aWornShipUnderTheSafeSpeedIsHarmedAndBreaksNothing` sets 30 g for its hit, and `aBumpOverTheInstantLimitIsReported` a safe speed of 8 (a touch at 4 b/s unreported, a bump at 6 reported). `GForceGameTests` fling a mob 7.5 blocks a tick (93.75 g, half again the new limit; it loses a quarter of `crash.atTopSpeed` of its health) and a helper drone 13 (162.5 g).
- Known issues L70 and L71 name the renamed test; L70's owed health after a crash is the default path again.
- Not seen in a client: no text a player reads changed but the config comments.
- Ref: `crash-softer`.

## Decisions pending (for the owner)
- (n1213a-q-crash-harm-start) Answered 2026-12-13: harm from 5 b/s (`gforce.instantLimit` 62.5).
