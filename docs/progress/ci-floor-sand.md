## Fix: full CI red on 847e14b6, the floor field's sand (2026-11-10)
Full CI on `847e14b6` was red in 1029 s on one GameTest, `GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff`: "sand above the floor did not fall onto it". Every other step was green.

- **Cause, as read from the code (not reproduced):** the test put its sand two blocks north of the generator, at Z -2, which is the next chunk. `inEntityTickingArea` waits only for the generator's chunk to tick; the next chunk ticks blocks once its own neighbours are in, and those the test does not force. On a fresh world under a full run they came late and the sand's one scheduled tick was never run. Alone, on a fresh world or an old one, the test passes (tried both), so the fix was not seen to turn a red run green.
- **Fix:** the sand stands in the generator's chunk (Z +2), and the test asserts so. Test-only; no game code changed.

### Known issues
- The next full CI run is the real check of this fix. If the test fails there again, the cause is another one: look first at whether the generator lit within the two ticks before the sand's scheduled tick.
