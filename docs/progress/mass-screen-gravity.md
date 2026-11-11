## The Artificial Mass screen shows "Gravity here N%" (2026-11-11)

The owner's answer on the "Stretch Calls 11-11" page: the goggles' line is on the block's own screen too.

- `ArtificialMassScreen`: a fourth line under the state, from the same synced `gravityPercent()` and the same lang key as the goggles; the panel is 11 pixels taller (95).
- Like the goggles' line it can be up to a second old on a client.
- Client-only; seen in the test client inside a deck's field in `scene frames` ("Gravity here 100%", the same as the goggles' panel beside it); the panel has no overlaps (`quick.sh gui`). No automated test: the number's sync is covered by `MassPullGameTests`.
