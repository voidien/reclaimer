## 2026-12-23: a ship stops a turn with whatever jets it has left (`one-way-turn`)
- A ship whose jets turn it only one way round about an axis (some shot off, or never built) now stops a spin those jets can stop. Before, the RCS lock and the mouse left them shut and the ship turned on for good: known issue L82, the ship that kept rolling after hitting others.
- A turn key on such a ship keeps to the key's rate (`helm.keyRate`). Before, it spun the ship up for as long as it was held: past 850 degrees a second after 5 seconds in the unit test.
- Jets stronger one way round than the other no longer throw the ship past still at every correction.
- The cause: `AimController` reckoned every correction by the weaker way round. It still goes by that for how fast a turn may be asked for, since that is what has to stop it; what closes the gap now goes by the way it pushes (`AimController.Ways`).
- No saves, networking or numbers changed.
- Tests: `AimControllerTest` (3 new, each red on the old code), `AeronauticsGameTests.theRcsLockStopsARollWithTheJetsForOneWayRoundGone`.
