## The let-go sweep: each parking body, four deck angles (2026-11-29, `letgo-angle-sweep`)
Test only. The owner's answer of 2026-11-29, `n1128t-letgo-angle-sweep`: "Build it". It was the reviewer's idea on `held-big-lift`: that PR's blocking finding (a Titan's real box left in a deck turned 20°) was one body at one angle, and the sweep asks each.
- **Tests:** `HeldLetGoSweepGameTests`, twelve of them. The Frigate (Ship size), the Shuttle and the Titan are each parked on a deck turned 0°, 20°, 45° and 90° (a wall), let go, and both box sets must be clear of the deck: its own boxes and its real box, which vanilla's move and Sable's collision go by. There is one batch per body, which sets `holdBodies` and puts it back after. `HeldBigLetGoGameTests.letGo` takes the deck's angle now. Its rest-on-the-lowest-box check moved into its own two tests, as the Shuttle does not (below).
- **What they measured** (its own boxes' gap to the deck held → let go; its real box's held → let go; the lift):
  - Frigate (29 boxes):
    - 0°: own 0.0000 → 0.1000; real 0.3900 → 0.4900; lift 0.1000.
    - 20°: own 0.0000 → 0.1000; real 0.2874 → 0.3874; lift 0.1000.
    - 45°: own 0.0000 → 0.1000; real 0.1779 → 0.2779; lift 0.1000.
    - 90°: own 0.0000 → 0.1000; real 0.0900 → 0.1900; lift 0.1000.
  - Titan (19 boxes):
    - 0°: own 0.0000 → 0.1000; real 0.0000 → 0.1000; lift 0.1000.
    - 20°: own 0.0000 → 0.2200; real −0.1026 → 0.1174; lift 0.2200.
    - 45°: own 0.0000 → 0.3200; real −0.2121 → 0.1079; lift 0.3200.
    - 90°: own 0.0000 → 0.4000; real −0.3000 → 0.1000; lift 0.4000.
  - Shuttle (14 boxes), at every angle: its own boxes 0.5500 off the deck held → 0.6500 let go; real 1.0125 / 0.9099 / 0.8004 / 0.7125 → 0.1 more; lift 0.1000.
- **Found:** a parked Shuttle rests with its own boxes 0.55 above the deck at every angle. It hovers instead of standing on its lowest box, as the Frigate and the Titan do. A known issue for the held-bodies area: `docs/known-issues/shuttle-parks-hovering.md`.
- **Faults (`tools/fault.py`):** the real box kept only for a body with no boxes of its own (the reviewer's blocking finding on `held-big-lift`): `aTitanLetGoOffADeckTurned20IsClear` caught it ("its real box was let go in the deck: … −0.1026 held"). 1 of 1, on the green sweep run (14 of 14 with `HeldBigLetGoGameTests`).
- Decisions pending: none.
