## A slow, honest Mag Clamp pull is tested as not a stall (2026-11-24, `clamp-slow-pull-test`)
The T14's lane of the 2026-11-24 stretch ("CI plus known issues", the owner's pick, relayed by the Omen): a known-issues line that needs no decision. It said no GameTest showed that an honest pull taking longer than the stall's twenty looks (about 105 ticks) is not read as a stall, so a `STALL_GAIN` too large (a pull that gains ground every look but slowly) would pass every test.
- `MagClampGameTests.aSlowPullIsNotAStall`: config `magClamp.closeSpeed` set to 0.2 blocks a second, the other ship two blocks off; at tick 130, past the twenty looks, the clamp is still `PULLING`, not `STALLED`, not locked, has paid, and has brought the ship over half a block nearer. Its own batch (`mag_clamp_slow`) puts the config value back, in the test's `finally` and in an `@AfterBatch`.
- `docs/known-issues.md`: the line is deleted.
- No change for the player, and no code change.

Seen to fail: one fault was caught (`tools/fault.py`): `STALL_GAIN` raised from 0.05 to 2.0 blocks (`aSlowPullIsNotAStall`: "a slow pull was read as a stall").

Not seen in a client: a test only; nothing a player sees changes.
