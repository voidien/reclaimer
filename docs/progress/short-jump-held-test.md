## short-jump-held-test: test only: a pig held on a deck comes through a short jump unhurt (2026-11-27)

Test only, after `short-jump-no-g-force` (1358263d1), whose GameTest had a loose pig and a seated pilot but nothing held on the deck by a Gravity Generator.

- `ShipJumpGameTests.aShortJumpIsNoGForceForAPigHeldOnTheDeck` (spot 575_000): a held pig, `debug shipjump` by 10 blocks; it lives with its health, stays held and its meter reads nothing of the jump (1.0 g, its standing weight, before and after).
- So all three ways of being aboard are held: loose, seated, held.

Faults caught: 1 of 2 (the call out of the debug jump: "the short jump hurt the held pig, or its meter read it: pig alive false, health 0.0 of 10.0, read 125.0 g", so a held pig died of a 10-block jump before the fix too. Not caught, as in the first PR: `CARRIED_TICKS` 0, since the held pig was also moved by the next tick; the three ticks stay a margin only the unit test holds.)

Seen in a client, for the fix itself (main 1358263d1, `vrtest`, survival): `scene ship`, `debug sit`, `debug shipjump by 0 0 10`: `debug gforce` read "Peak 0.00 g" for the seated player after the jump, and `debug gforce ship` "peak reading 0.00 g" for the vessel.

Known issues: none new.
