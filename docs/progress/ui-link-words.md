## UI 6.5a: link results in words (2026-11-07)
- The plan's 6.5, first part. A link, a wake or a shell order that fails now says why in words ("The link failed: the signal does not reach it"), not the result's code name ("The link failed: OUT_OF_RANGE"). The Uplink Seat, the body's own uplink and the shell orders all use it.
- `Links.Result.text()` gives the lang key `link.void_reclaimer.result.<name>`, one for each of the 20 results. The debug command `/void_reclaimer link` keeps the code name, for tests and bug reports.
- Tests: `LinkResultWordsTest` (2: every result has words that don't read as a code, and the key is the name in lower case).
- Fault caught: one result's words set back to its code name ("OUT_OF_RANGE"). Not seen in a client: the action bar shows the same message, with words where the code name was.
- **In-game checklist:** sit in an Uplink Seat and pick a shell out of the seat's signal: the action bar says "The link failed: the signal does not reach it"; link to a shell while already in one: "... you are in a shell already, so wake first".

## Decisions pending (for the owner)
- **The wording of each result** (made without the owner), in lower case after "The link failed: ": for example "the other half is too far off to join", "your main body could not be read, so you stay in the shell", "the shell's surroundings took too long to load", "something stopped it" (an addon said no) and "something went wrong, and the move was undone". The full list is in `ModLangProvider` after `message.void_reclaimer.uplink.failed`; say if any should read differently.
