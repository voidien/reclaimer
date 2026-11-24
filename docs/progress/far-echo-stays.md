## Every echo stays until the next pulse is ready (2026-11-24, far-echo-stays)
**Asked by:** the owner, in the briefing of the stretch of 2026-11-24 (06:19): "Build it: every echo stays until the next pulse is ready, about ten seconds" on the Running page's row `n1123q-far-echo-stays`.

**Why:** an echo stayed six seconds from the moment it came, fading from the first tick. A far cloud's echo comes about three seconds after the pulse and low on the screen, already dim: in the replay of 2026-11-23 it took two pulses, ten seconds apart, to see where one was.

**Changed (client only):**
- New `client/input/EchoTiming` (pure): an echo stays for the pulse's cooldown (`pulseCooldown`, 10 s by default, so 200 ticks), never under the old 6 s and never over 30 s, since its heading is from where the pulse was sent and goes stale as the body flies on. It is at full brightness until its last two seconds and fades over those.
- `ClientSensorController` reads the cooldown as an echo arrives and asks `EchoTiming` for the fade; `ECHO_DISPLAY_TICKS` is gone.
- `docs/design/world-and-dust.md` (the Pulse line) says it.

**Tests:** `EchoTimingTest`: the default cooldown gives 200 ticks, a short or long cooldown is held to 6 and 30 seconds, the brightness is full until the last two seconds, falls evenly over them and is none at the end.

Seen to fail: 4 of 4 faults caught (`tools/fault.py`, `EchoTiming`): the old six seconds whatever the cooldown ("the default cooldown of ten seconds ==> expected: <200> but was: <120>"); the old fade from the first tick ("age 1 ==> expected: <1.0> but was: <0.995>"); the upper limit raised to fifty minutes ("expected: <60000> but was: <12000>", the test reading the limit the fault had moved against the cooldown it gave); and an echo past its end no longer dark ("expected: <0.0> but was: <-0.125>").

Client look (2026-11-24, `reclaimer-w19`, the station scene, a full Mech): one pulse, shots 3, 7, 9 and 12 seconds after the key: "~ echo" and its mark at full brightness in the first three, dim in the last, which is its last second. Before, the 7-second shot would have shown it nearly gone.

**Known issues:** none new.

- Closes: n1123q-far-echo-stays
