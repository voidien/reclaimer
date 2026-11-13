## A Charging Pad holds enough to charge one drone: the buffer default is 6,000 FE (i012; 2026-11-12)
- The T14 measured that a pad's 4,000 FE won't fill one drone from where it goes home (20%) to where it goes back to work (90%): that trip costs about 5,600 FE, so a pad that is not fed, on a base the sun can't reach, gave up partway. `helper.padFeBuffer` now defaults to 6,000, the smallest round number that holds the whole trip at the defaults. A config file written before this keeps its 4,000 until its `padFeBuffer` line is deleted (the config's tooltip says "Default: 6000").
- `ChargingPadDefaultsTest` works the trip out from the other defaults (70% of a 2,400 battery is 1,680 charge, at 3 a tick for 560 ticks, at 10 Forge Energy a tick: 5,600) and says the buffer holds it. If someone changes one of those defaults, it fails and says what a pad should hold now. 3 faults caught (the buffer back to 4,000, the charge rate, the share a drone goes back to work at).

## Decisions pending (for the owner)
- 6,000 is my default for the pad's buffer (the smallest round number that holds one drone's trip). Also on the Running page (`n1112z-pad-buffer`).
