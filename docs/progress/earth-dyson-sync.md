## Earth: Ruined Earth's sky shows the Dyson swarm as it is now (2026-12-08, earth-dyson-sync)

- The owner's answer n1208g-earth-sky-sync of 2026-12-08 ("Sync an unsaved copy of the Dyson numbers to Earth"), which fixes known issue `swarm-earth-sky`. The Dyson numbers are an attachment of the deep-space level, which a client has only while there, so Earth's sky drew the swarm as the client last saw it in deep space: none for a player who joined on Earth, and no launch made while on Earth until the next visit.
- A new attachment of Ruined Earth, `void_reclaimer:earth_dyson_sky` (`ModAttachments.EARTH_DYSON_SKY`), holds a copy of deep space's `dyson_sphere`, synced to the clients there and never saved (no serializer). `dyson/EarthDysonSky` compares the two once a second (`EVERY`, 20 server ticks) and sets the copy when they differ, which sends it; it looks rather than being told by each writer, so a new writer of the deep-space numbers (the swarm's wear, Dyson PR 2) needs nothing here. A level that loads starts with the default and has the copy within a second.
- `RuinedEarthEffects.drawDyson` reads the client level's copy; `DysonSky.seen`/`lastSeen` and their client reset are gone, with `DeepSpaceEffects`' call.
- Tests: `DysonGameTests.ruinedEarthKeepsAnUnsavedCopyOfTheDysonNumbersForItsSky`: the copy is made equal to deep space's (37 satellites), follows a change (120 and 4 trusses, the same tier), is not set again when already equal, and is not in the Earth level's saved attachments.
- Seen to fail (`tools/fault.py`, 1 of 1 caught): `mirror` that never sets the copy fails the test, Earth's copy still the empty sphere when deep space holds 37 satellites.
- Docs: `docs/design/earth.md` (the swarm in the sky), `docs/known-issues/swarm-earth-sky.md` deleted and `docs/known-issues.md` rebuilt.
- Not seen in a client: the sky's look is unchanged; only where its numbers come from. To look at with the stretch's batch client check: join on Earth, see the swarm before any deep-space visit.
- Known issues: none.

## Decisions pending (for the owner)

- (n1208i-da-earth-sky-once-a-second) The Earth copy is compared and sent once a second rather than set by every writer of the Dyson numbers, so a launch shows in Earth's sky up to a second late and no writer has to remember Earth. Implementation detail; decided alone.
