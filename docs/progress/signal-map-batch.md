## A race between two relay tests and the rest
- `aSignalMapperShowsTheSeatAndTheRelays` reads every relay in deep space, because a map zooms out to fit them, so a row from a relay test running beside it failed it with `radius 29591`. It failed twice in a row here and had passed on CI, because it depends on timing.
- It now has its own batch, as the Holo network test that reads the same list already did.
- `theMapShowsWhatIsInReach` now removes the two rows it writes, which name no real block, so nothing would ever have cleared them.
