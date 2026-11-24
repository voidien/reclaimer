## The echo's words name its dust (2026-11-24, echo-names-dust)
**Asked by:** the owner, Running page row `n1124b-echo-small-choices` (answered 2026-11-24, a change from what I recommended: name the dust in the echo's words, "~ strong echo, Ice").

**Changed:**
- New `client/hud/EchoWords.label(strength, kind)`: the strength's words, then the dust's name where the echo names one, through the lang line `hud.void_reclaimer.sensor.echo.named` ("%s, %s"). `DustSensorLayer` asks it with `DustKinds.name`. The mark keeps the dust's colour; an echo that names no kind keeps the strength alone; "Pulse: no echo" is as it was.
- `docs/design/world-and-dust.md` says it.

**Tests:** `EchoWordsTest` (a named echo is the named line over the strength's words and the kind; one with no kind is the strength's words; every strength has its words).

**Fault checks:** 1 of 1 caught. What the tests said with the faults in: EchoWordsTest.anEchoThatNamesADustSaysIt(): expected: <hud.void_reclaimer.sensor.echo.named> but was: <hud.void_reclaimer.sensor.echo.strong> 

**Client look:** owed; it is done on `main` after the merge, with the other replay fixes, and written in a later note.

**Known issues:** none new.

- Closes: n1124b-echo-small-choices
