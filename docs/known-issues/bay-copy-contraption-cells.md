area: Ships and stations (Sable, Aeronautics, the ship layer)
status: narrowing
reachable: unchecked
checked: 2026-12-23

A Repair Bay's copy of a vessel (`station/BayCopies`) names places. A piston or gantry aboard that stands elsewhere than at the last clean hold (held clean pulled in, held damaged pushed out) has its blocks at other places, so the hold marks the old ones as ghosts and a repair builds those blocks a second time. A contraption that is moving at the hold is left alone since `bay-contraption-cells` (2026-12-23), as long as it was taken up from where the copy has it. (`bay-copy-contraption-cells`, 2026-12-19)
