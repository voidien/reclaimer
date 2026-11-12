## The log says when a ship joins or leaves a level (i020, the second half)

- **The owner's answers (2026-11-12, the running page):** "Build the ship lines next", then "Also in the real game, at
  debug level".
- **The lines.** `[ships] ship 1a2b3c4d added to LEVEL in game tick N`, and `unloaded from` (still in the save) or
  `removed from` (gone for good) when it leaves (`ship/ShipLog`, started beside `Relays.init()`). They come from Sable's
  public observer (`SubLevelObserver`, the hook `link/Relays` already uses), so no new hook on Sable's side was needed.
- **At debug level, everywhere.** A player's `latest.log` stays quiet; `debug.log`, and every dev, GameTest and CI run
  (which log at debug level), have them. "Added" covers a ship newly assembled and one loaded from the save: the observer
  does not tell them apart.
- **Tests:** `ShipLogTest` (the words). Seen in a real GameTest run's log.
- i020 is done and off `docs/approved-ideas.md`.
