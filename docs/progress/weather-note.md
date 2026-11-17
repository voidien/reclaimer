## 2026-11-17: `weather-note`, the second script broken on purpose (CC track, item 11)
The approved `n1113v` item "the broken scripts" (the owner's answer of 2026-11-11: "a few found scripts are broken on purpose, to fix"), the second of them after `fuel-gauge`, of another kind. A found script and its tests, no Java.

- **What it is.** `weather-note` (`found_scripts/void_reclaimer/ship/4/weather-note.lua`, ship log 4 "The Rain" beside `shelter`, the same hand on a dull night): a computer beside a Sky Sensor says the weather in a line: "Calm: nothing in the sky.", "Warning: ion storm in 45 seconds, strength 60%." or "Toxic air is here for 5 minutes more, strength 25%." (seconds under 90, minutes after; one second is not plural).
- **How it is broken.** One word: the file asks `peripheral.find("void_reclaimer:sky-sensor")` where the type is `void_reclaimer:sky_sensor`. It does not crash, which is the point: `fuel-gauge` stops with an error, this one runs to its end and says "no Sky Sensor found" with a sensor in reach, so a player has to doubt a message that reads as an honest answer. The comment says so in the pilot's voice and tells the reader to read the name it looks for "one letter at a time". The mend is one character (a hyphen for an underscore).
- **Tests.** `LuaProgramsTest` runs the file as found and the mended file side by side on CC's VM with a stand-in Sky Sensor: the first says there is no sensor (and does not error), the mended one prints calm, a warning, an active weather and the one-second case. It pins that the misspelt type is in the file once and that the mend leaves the length alone. `FoundScriptsShippedTest` puts it on the ship kind at log 4 and reads its sensor call and its four keys (`state`, `id`, `strength`, `secondsLeft`) against `SkySensorPeripheral` and `SkyReadings`, and that the real type is `sky_sensor`.
- **Docs.** `docs/CC_PERIPHERALS.md` (the found-scripts table), `docs/design/ships-and-stations.md` (item 11's list) and `docs/approved-ideas.md` (`n1113v`).
- Not seen in a client: text a computer prints, nothing a player sees on a screen changes.

### Decisions pending (for the owner)
- **What kind of break.** Default: a wrong type name that makes the script lie politely (no crash, a "not found" message), as the second kind after `fuel-gauge`'s call-less function. The other ways: a wrong number, a loop that never waits, an off-by-one in a count, one at a time as small data files.
- **Log 4 for it.** Default: beside `shelter` ("The Rain"), so the sky's scripts sit together. A datapack or one file moves it.
- **A real-computer GameTest.** Default: none; the unit test on CC's VM runs the broken and the mended file, and the shipped test reads the Sky Sensor's keys from its source.

### Ideas for the owner
- **A shared "mend it" nudge** (the same as `fuel-gauge`'s idea): when a player reads a found script that was broken on purpose, the Archive could say so once. Not built; it touches the Archive's text.

### Known issue found by the first verify
- A second script at log 4 changed the disk of a decoded "The Rain": `CCDataDiskGameTests.anOldProgramShowsOnTheDiskWithItsLog` lists that disk's exact files and its README count (4 programs became 5). The test now lists `weather-note.lua` after `shelter.lua`, reads it as found (broken), and expects "Programs saved: 5 of N". Nothing else listed log 4's files.
