## A test shared a plot
- `aRelayGoesWithItsShip` failed once: it goes on ticking the block a removed ship left behind, and another test's ship had taken over that plot, so the block wrote its row for that ship. The test now has a batch to itself. It can't happen in play, where the old block has gone by then.
