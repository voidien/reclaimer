## Crashes take health at once again (2026-11-13)
The owner's answer on the Running page (`n1113x-crash-wears-first`, "Turn crash.wearsFirst off: a crash takes health at once, as before"): `crash.wearsFirst` is now off by default, so a crash hurts a body at once instead of wearing its frame and sections first; a head-on hit at top speed destroys a body again. The setting stays for anyone who wants G-force's wear on crashes, and a world whose config file already says `true` keeps it. G-force's own wear (a held load, a fling) is unchanged.

Tests: `CrashGameTests.aCrashTakesAFreshBodysHealthAtOnce` (new: a fresh body's crash costs health and leaves its frame whole) and `aCrashWearsAFreshBodysFrameFirstWhenSetTo` (the old wear test, with the setting on only for the one hit, in a batch of its own since it sets config).

Found on the way: endless damage (an addon's, through `BodyCrashEvent`) left a body with NaN health on the health-at-once path, since vanilla's armour sums turn infinity into NaN and no death follows; only the wear path capped it. A crash and a strike now hurt by at most the largest finite number, which kills (`anEndlessCrashDestroysABody` caught it). Faults: 2 of 2 caught (the default set back to on; the cap taken out).

## Decisions pending (for the owner)
- None.
