## The echo's mark is in the colour of its cloud's dust (2026-11-24, pulse-echo-colour)
**Asked by:** the owner, in the briefing of the stretch of 2026-11-24 (06:19), the second box ticked on the Running page's row `n1123p-pulse-same-kind`: "the echo's mark is drawn in the cloud's colour, so its kind is seen before the flight".

**Why:** an echo said a heading and a strength and nothing of what the cloud held; the outlines tell a kind by colour only within 512 blocks, the pulse reaches 2,048. In the replay of 2026-11-23 five flights of three minutes or more each ended at a Silicate cloud the reserve was already full of.

**Changed:**
- Server: `SensorPulse.Echo` and the payload `SensorEchoPayload` carry the kind of dust of the cloud the echo came from (an optional id; none when nothing answered). The heading is as rough as before, and no name and no distance are sent.
- Client: `DustSensorLayer` draws the echo's mark in that kind's colour (`DustKinds.color`, so a datapack's kind shows in its own). The words by it ("~ strong echo") stay pale yellow, and an echo with no kind keeps the pale yellow mark.
- `/vrphoto markers` (`DebugMarkers`): the fake strong echo is of Ice and the faint one of Carbon, each with pale yellow words, as a real one is drawn.
- Words: the card "Dust Sensor online" and the Codex's Dust Sensor page each gain "Its mark has the colour of that cloud's dust." (the Codex page adds ", so I know what I am flying to").
- `docs/design/world-and-dust.md` ("Dust Sensor", Pulse) says it.

**Defaults taken alone (on the Running page as `n1124b-echo-small-choices`):**
- Only the mark takes the colour. Carbon's dark grey (`6E6A80`) would not read as words on black, and the owner's words were "the echo's mark".
- The echo of a kind the client does not know (a pack removed since) is drawn in `DustKinds.color`'s fallback, as its cloud's outline is.

**Tests:** `DustFieldTest.theEchoIsOfTheNearestCloudOfAWantedKindAndElseOfTheNearestCloud` now also reads the echo's kind (the wanted cloud's, the nearest cloud's, none with nothing in reach); `SensorEchoPayloadTest` (the network form with a built-in kind, a pack's kind and none); `DustGameTests.aPulseAnswersWithTheNearestCloudOfTheDustHeldLeastOf` reads the kind from the payload a real pulse sent.

Seen to fail: 3 of 3 faults caught (`tools/fault.py`): `computeEcho` naming no kind ("expected: <Optional[void_reclaimer:ice]> but was: <Optional.empty>"); the payload's codec dropping the kind (`SensorEchoPayloadTest`, two tests, "expected: <Optional[void_reclaimer_test:rare]> but was: <Optional.empty>"); and the pulse sending no kind (the GameTest: "the echo said Optional.empty, the cloud is void_reclaimer:metallic"). The generated `en_us.json` is byte for byte what `runData` writes from the provider.

Client look (2026-11-24, `reclaimer-w3`): `/vrphoto markers true`: the strong echo's mark light blue (Ice), the faint one's grey-violet (Carbon), the words of both pale yellow. A real pulse at the test station, by a body holding 36 Metallic, 36 Silicate and nearly 700 each of Ice and Carbon, standing by an Ice cloud: "~ echo" with a tan mark, a Silicate cloud, not the Ice cloud beside it; so the rule of `pulse-scarce-kind` and the colour are both seen in play. The card "Dust Sensor online" (eight lines) and the Codex's Dust Sensor page read well with the new sentence; this also covers the words `pulse-scarce-kind` left unseen. Tan (Silicate) and the pale yellow words are close in hue; the mark still reads as its own colour beside them.

**Known issues:** none new.
