## 2026-12-21: The Replicator's detail box stops saying a block's line twice (`batch-lines`)

Found in the survival pass of 2026-12-20: under "A cheap building block. Place it by hand or build with it using the Nanite Swarm." the Scaffold's box said, dimmed, "Eight cheap building blocks. Place them by hand or build with them using the Nanite Swarm."

- The box already drops an opening that repeats the line above word for word (`WhatItIs.unrepeated`), but these descriptions said the same in the plural or in slightly other words. 20 of them now open with the line's own words and end with what is new, so the box shows only that ("Eight to a batch.", as the Repair Bay Frame said already). The design row's tooltip still shows the whole text.
- The Scaffold, Airship Envelope, Hull Plating, Hull Frame, Hull Truss, Hull Hatch, Hull Lamp, Hazard Plating, Viewport, Wired Hull Plate, Storage Link Cable and Repair Bay Frame (batches), and the Asteroid Tug, Blueprint Printer, Chemical Thruster, Docking Clamp, Dust Tank, Holo Projector, Ion Thruster and Tether Anchor. Nothing a text said is gone: batch sizes, what else makes them and how they are used all stay.
- Test: `WhatItIsRepeatTest.noBoxSaysItsFirstLineAgainInOtherWords`, over every block with both texts: what is left never opens with a sentence of which three quarters of the words were just said (a plural counted as its singular). It failed for 10 blocks when written.
- Faults (`tools/fault.py`): caught (1 of 1, in the ship that merged this): the Scaffold's description in the plural again.
- A row on the Running page (decided alone, yours to undo): `n1221j-da-batch-lines`.

Not seen in a client: the box's drawing did not change, only the text it is given, which the test reads.
