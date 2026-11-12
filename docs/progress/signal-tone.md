## The weak-signal warning sounds once (i023, the owner's answer of 2026-11-12)

- The owner's answers on the page: the line stays 15%, and "a soft tone once when it first shows".
- New `client/hud/WeakSignalTone.java` (pure): once as the warning comes up; armed again when the link ends, the signal is
  lost, or it comes back 0.1 clear of the line. Registered with `ClientResets` as "weak signal tone".
- `client/hud/StaticLayer.java` plays it: the prospector's ping at pitch 0.6 and volume 0.3.
- Tests: `WeakSignalToneTest` (five); with the "sounded" mark never set, "1709 tests completed, 3 failed".

## Known issues

- Not heard: the headless client has no ears, and the warning itself was only seen forced on. Needs the owner's ear at a
  real range edge.

## Decisions pending (for the owner)

- **i023, the tone is the prospector's ping, lower and quieter.** Taken alone: no new sound file was made. The other way: a
  sound of its own (an art item).
- **i023, the tone comes again only after the signal is 10 points clear of the line** (or lost, or the link ended), so a body
  drifting along the line does not chime every second. The other way: once a link, whatever happens.
