## Docs: drafts of the five wreck-story logs and the three signal fragments (2026-12-08, ambience-log-drafts)

- The ambience plan's first PR (IDEA-007, `ambience-log-drafts`): `docs/design/lore-drafts.md` gains "Wreck stories: drafts, not in the game", one log per story of `docs/design/relics.md` (Crossed Out, the survey ship; Half a Hold, the ore freighter; Bearing Held, the watch post; Forty Seats, the lots ship; Standing Order, the unfinished order) and a broken fragment per signal kind (distress, industrial, anomaly), with the words heard from far off in bold. "Each log's words go to the owner as a draft, word for word, before any is built."
- Tests: none (docs only); the texts meet `ShipWordsTest`'s wording rules when a later PR puts them in the lang provider.
- Not seen in a client: drafts, in no build.
- Known issues: none. Left: every text waits on its Running page row.

## Decisions pending (for the owner)

- (n1208k-lore-survey-ship) Story text, "Crossed Out", the survey ship's log: Keep / Change. Default: not built until kept.
- (n1208k-lore-ore-freighter) Story text, "Half a Hold", the ore freighter's log: Keep / Change. Default: not built until kept.
- (n1208k-lore-watch-post) Story text, "Bearing Held", the watch post's log: Keep / Change. Default: not built until kept.
- (n1208k-lore-lots-ship) Story text, "Forty Seats", the lots ship's log: Keep / Change. Default: not built until kept.
- (n1208k-lore-unfinished-order) Story text, "Standing Order", the unfinished order's log: Keep / Change. Default: not built until kept.
- (n1208k-lore-signal-fragments) Story text, the three signal fragments and which words are heard from far off: Keep / Change. Default: not built until kept.
