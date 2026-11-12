## Fix: the turbine test and the solar panel test shared blocks (2026-11-12)

`SteamTurbineGameTests.aTurbineWithoutFuelOrWaterStandsStill` failed once in a verify run with "the shards melted to 0 mB". Root cause:
its two turbines stood at (327,008, 80, 8) and (327,011, 80, 8), and `SolarPanelGameTests`' first test clears x 327,001 to 327,013 on
the same row and sets panels at 327,010 and 327,011. Both run in one batch, so whichever started second cleared the other's blocks; it
passed whenever the timing was kind.

The turbine tests now stand at z 72, four chunks from the solar row. Test only: no game code changes.

Checked by a run of both classes together: 6 passed.
