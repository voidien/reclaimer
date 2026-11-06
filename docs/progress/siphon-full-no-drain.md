## Fix: a full Cloud Siphon draws no Forge Energy
- **Found** by the repository review of 2026-11-05 (its low batch for machines). A Cloud Siphon whose nine output slots were full still took Forge Energy from its buffer every tick to run, then could place nothing: a full siphon on electricity emptied its buffer for no items.
- **Fix:** `CloudSiphonBlockEntity.tick` draws energy only when one more of its item fits in the output (`hasRoom`), as the design already said a full output pauses it. A shaft-driven siphon is unchanged. Line in `docs/design/world-and-dust.md`.
- **Test:** `CloudSiphonGameTests.aFullSiphonDrawsNoEnergy`: a full siphon at 0 RPM with 1,000 FE keeps all of it for 100 ticks, and draws again once ten items are taken out.
