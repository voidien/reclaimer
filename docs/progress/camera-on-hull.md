## A pilot's camera stays on the hull
- At the Helm's 100 blocks a second cap the T14 measured brief gaps between camera and Helm, 22 over 2 blocks in 225 s, the widest 9.1 blocks. A client doesn't tick an entity in a chunk it hasn't got yet, so the seat can stop for a moment while the ship goes on. The camera now goes by the hull as drawn each frame, so a stalled seat can't drag it off. With no stall the correction is nothing.
- This machine never showed the gap: it stayed under 0.05 blocks over a 3,000-block flight, so the fix needs the T14's machine to prove it.

## Ideas for the owner
- **One ship broke up in flight and it hasn't happened since:** at 100 b/s, about 1,000 blocks out, a test ship split into four and left its pilot behind. Three more flights of 3,000 blocks each didn't repeat it, with the dampener on and off. That one run flew down a line earlier test ships had been left on, and ships are meant to break when they hit each other, so a leftover ship is the likely cause. That is not proven: the run had no logging.
- **`debug shipspeed` reads as a crash:** `ShipCrash` sees 0 to 100 in one tick as a 100 b/s hit. It broke nothing in empty space, but a ship next to something could lose blocks.
- **`scene ship` can get stuck on a wreck:** building again goes back to any ship named Test Ship, so a piece with no Helm, or a ship that has flown off, stops a new one being built. It should only go back to one that still has a Helm.
