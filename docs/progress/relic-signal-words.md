## Relics: a signal's broken words fill in as you close in (2026-12-09, relic-signal-words)

- The ambience plan's `relic-signal-words`, with the owner's Keep on row n1208k-lore-signal-fragments (the words of `docs/design/lore-drafts.md`, "Signal fragments", word for word, without the quotes). Three lang lines, `hud.void_reclaimer.signal_words.void_reclaimer.distress`, `.industrial` and `.anomaly`, mark with `*` the words heard from any distance. `client/hud/SignalWords` (pure): closeness from the distance (0 at the Relic Scanner's range, 1 on the wreck), and the fragment as heard: marked words always, every other letter once the closeness passes its own seeded threshold, `-` before; spaces and punctuation always.
- Shown under the Signal Map's label while the scanner's marks show, for the nearest marked wreck, in its signal colour, right-aligned to the map and wrapped at 150 GUI pixels (`SignalMapperLayer.drawWords`); the map's keep-out and `bottom()` grow with it, so the Swarm Uplink's lines go under it. A datapack's signal kind with no lang line shows no words.
- Tests: `SignalWordsTest` (unit, 5): from far only the marked words; on the wreck the whole line; closer always keeps what farther heard, the same each time, the shape kept, and about half the letters at half the closeness; closeness from range to wreck; each built-in kind has its line in `en_us.json`, its marks paired, part heard and part hidden from far.
- Seen to fail (`tools/fault.py`, 4 of 4 caught): the far-heard marks ignored; every letter at the first letter's threshold; closeness turned round; punctuation hidden like letters.
- Docs: `docs/design/ui.md` (the signal's words), `docs/design/relics.md` ("Signals").
- Client look: `~/Projects/reclaimer-audit/solo-1209/relic-signal-words-look.sh` (a Mech with a Relic Scanner and a Signal Mapper, scanned among wrecks): the Anomaly fragment under the map's label in the signal's purple, right-aligned to the map and wrapped to four lines, nearly whole when the nearest mark was close ("If you can hear this, you are the next one. I -ave b-en w-iting to tell you wha- I s-w.") and with most unmarked letters dashed when it was farther ("If you can hear -hi-, --u --e the next one. ..."); nothing overlaps.
- Known issues: none.

## Decisions pending (for the owner)

- (n1209m-da-signal-words-place) Screen: the words go under the Signal Map's label for the nearest scanned wreck, in its signal colour, wrapped at 150 GUI pixels, a letter not yet heard shown as `-`; the drafts' quotation marks are left out.
