## The pulse answers with the nearest cloud of the dust held least of (2026-11-24, pulse-scarce-kind)
**Asked by:** the owner, in the briefing of the stretch of 2026-11-24 (06:19), on the Running page's row `n1123p-pulse-same-kind`: "the pulse answers with the nearest cloud of the kind you hold least of, within its range, else the nearest". The second box ticked there, the echo's mark in the cloud's colour, is the next PR.

**Why:** the pulse answered "the nearest cloud I am not in", whatever it held. The replay of the first hours (2026-11-23) met Carbon and then five Silicate clouds before its first Ice: from one Silicate cloud the pulse pointed at the next, and 400 blocks out into the unknown it pointed back. It took eight clouds and about 90 minutes of play to hold all four kinds, with the Backup Core and every Mech part waiting on Metallic and Ice.

**Changed (server):**
- `SensorPulse.scarcest(held, kinds)`: the kinds a reserve holds least of, among the kinds clouds are made of (cloud weight above 0). Several when they tie within 0.05 (a new body holds no Ice and no Carbon), every kind when the reserve is even.
- `SensorPulse.computeEcho(..., wanted)`: the nearest cloud of a wanted kind within the pulse's range, never the cloud the body is in; with none in range, the nearest cloud of any kind, as before. `SensorPulse.pulse` asks it for the player's scarcest kinds. The echo itself is unchanged: a blurred heading, a strength, a delay, no name and no distance.
- `DustField.nearest` and `DustField.sight` take a filter on the cloud (the old forms stay, for `dust locate`, the hum and the showcase).
- Words: the card "Dust Sensor online" reads "B sends a pulse. Its echo gives a rough heading to a cloud of the dust you hold least of, or else to the nearest cloud, and says how strong it is. N shows or hides the outlines of clouds near you, each in the colour of its dust." The Codex's Dust Sensor page reads "Once it is fitted, B sends a pulse. Its echo gives a rough heading and a strength: to the nearest cloud of the dust I hold least of, if one is in reach, or else to the nearest cloud. N shows or hides the outlines of clouds near me, each in the colour of its dust."
- `docs/design/world-and-dust.md` ("Dust Sensor", Pulse) says the rule.

**Defaults taken alone (on the Running page as `n1124a-pulse-scarce-choices`):**
- "Hold" is the body's own reserve, in dust, not a share of its capacity and not what Dust Tanks hold.
- A tie looks for any of the tied kinds, the nearest first.
- With no cloud of the scarcest kind in range the pulse falls back to the nearest cloud of any kind, not to the next scarcest kind.
- Inside a cloud of the scarcest kind, the pulse looks for the next cloud of that kind (the cloud one is in is left out, as before).

**Tests:** `DustFieldTest.scarcestIsEveryKindTheReserveHoldsLeastOfAmongTheKindsInClouds` and `theEchoIsOfTheNearestCloudOfAWantedKindAndElseOfTheNearestCloud` (unit); `DustGameTests.aPulseAnswersWithTheNearestCloudOfTheDustHeldLeastOf` (a real pulse by a player whose reserve lacks one kind, at a place where a cloud of another kind is nearer and more than 70 degrees off, read from the payload sent).

Seen to fail: five faults, five caught (`tools/fault.py`): the wanted kinds ignored in `computeEcho` ("the echo left the wanted kind's cloud"); every kind counted as scarcest ("expected: <[void_reclaimer:ice]> but was: <[... carbon, silicate, ice, ...]>"); the fall back to the nearest cloud taken out (the same unit test); `pulse` asking for no kind (the GameTest: "the echo was 76.9 degrees off the cloud of the dust held least of (void_reclaimer:metallic)"); and the card's new words taken out of the lang provider ("lang/en_us.json ... 1 files differ in src/generated").

Not seen in a client: the new words of the card and the Codex page; they are looked at in the replay of this stretch, in the batch look with the echo's colour.

**Known issues:** none new.
