## Tests: a railgun restart pair for a crate that crashed beside a Catcher (i115, 2026-11-13)
Idea i115, "crate crashed beside a Catcher, Catcher then charged, reload". The pair is `RestartGameTests.aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsChargedBeforeRestart` and `...AfterRestart`, and it is in `build.yml`'s `restart:` list as `aCrateThatCrashedBesideACatcherIsNotCaughtOnceItIsCharged`. Tests only: no game code changed.

`aCrateThatCameDownIsNotCaughtAgain` already covers a crate that came down on an empty spot and a charged Catcher placed there afterwards. This one has the Catcher there when the crate arrives: it holds too little charge (`RailgunCatcherBlockEntity.take` refuses), so `RailgunFlights.arrive` crashes the crate above it, and only then is the Catcher charged. The level and its data are written, the JVM ends, and after the restart the flight is read back as on its way and arrives again. The Catcher, which came back charged, must not take the crate as well:
- Before: a Catcher with no charge is there; the crate comes down as one `CargoCrate` and the Catcher holds nothing; the Catcher is charged; everything is saved; `RestartTests.crash()`.
- After: the flight arrives again; there is still one crate (a load of 1) and the Catcher holds no diamonds, and it did come back charged (so it could have taken it).

**Seen to fail** (`tools/fault.py`, restart): two faults, two caught: the early return in `RailgunFlights.arrive` for a crate of the flight's id already there taken out (the After test: "the Catcher took it as well: 9 diamonds"), and the Catcher's charge check taken out of `take` (the Before test: it came down as 0 crates).

## Known issues
- The pair covers a Catcher that was short of charge. A Catcher that was full (`fits` false) takes the same path in `arrive`, and is not run separately.
