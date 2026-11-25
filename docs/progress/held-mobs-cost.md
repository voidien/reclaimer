## What 100 held pigs cost a tick, measured (2026-11-24, `held-mobs-cost`)
The T14's lane of the 2026-11-24 stretch ("CI plus known issues"). A known-issues line said the sweeps of a leaning held body were "not measured with many held mobs". Measured with a throwaway GameTest (not kept): a 13 x 13 block deck, 100 pigs held on it (`HeldDecks.heldAt`, goals removed, spread over the deck), the server's wall time per tick over 100 ticks with no pigs, with them on the still deck, with the deck turning at 1 rad/s, and 100 ticks later: 2.29, 1.97, 1.57 and 1.31 ms a tick. The pigs cost nothing above the run's noise (the first reading is the slowest as the JIT warms; the spread, about 1 ms, is bigger than any cost the pigs add). So 100 held mobs on a deck are not a freeze risk; a few hundred was not tried.
- `docs/known-issues.md`: the line says so, and keeps its other claims.
- No code change.

Seen to fail: not a test; the measurement is the evidence.

Not seen in a client: a GameTest server's tick, no client.
