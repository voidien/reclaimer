## The Dust Sensor's card and Codex page say a cloud's outline is in its dust's colour (2026-11-23, outline-says-kind)
**Asked by:** nobody: found in the replay of the first hours (the stretch of 2026-11-23, order item 2), changed alone under the briefing's latitude for wording and hints. On the Running page as `n1123q-outline-says-kind`.

**Why:** after Diversified the game wants Metallic and Ice (the Backup Core, every Mech part), and the pulse answers with the nearest cloud whatever it holds. The replay flew to four Silicate clouds in a row. The outline the scanner draws within 512 blocks is tinted with the kind's colour, which tells a wrong cloud before the flight to it, and nothing said so: the sensor's card read "N shows or hides the outlines of clouds near you." and the Codex's Dust Sensor page did not name the key at all.

**Changed (words and one Codex entry's keys):**
- The card "Dust Sensor online" ends "... N shows or hides the outlines of clouds near you, each in the colour of its dust."
- The Codex's Dust Sensor page: "Once it is fitted, B sends a pulse. Its echo gives a rough heading to the nearest cloud and how strong it is, whatever dust that cloud holds. N shows or hides the outlines of clouds near me, each in the colour of its dust. For a kind I lack, I fly on past the others and pulse again." Its Keys list gains "Toggle Cloud Scanner" (`BuiltinCodex.DUST_SENSOR`).
- `docs/design/world-and-dust.md` says so.

**Tests:** none new: the texts are data (`en_us.json`, `codex/dust_sensor.json`), and the tests that hold our texts to their rules pass (`fastTest`).

Seen to fail: two datagen faults, two caught: the page's second key left out of `BuiltinCodex` ("codex/dust_sensor.json ... 1 files differ in src/generated") and the card's new words taken out of the lang provider ("lang/en_us.json ... 1 files differ in src/generated").

Client look: (2026-11-23, the branch's worktree, a copy of the replay's world `vrfirst6`) `hint show @s dust_sensor` drew the card in five lines above the hotbar, whole, ending "each in the colour of its dust."; the Codex's Dust Sensor page showed its nine lines whole with no scroll, and under Keys "Dust Sensor Pulse B" and "Toggle Cloud Scanner N".

**Known issues:** none.
