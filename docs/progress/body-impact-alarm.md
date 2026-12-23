## 2026-12-23: the HUD Link Mk II warns a flying body that it is about to hit something (`body-impact-alarm`)
- The collision alarm of the Mk II's contacts, for a body flying by itself (`docs/design/ui.md`, "HUD Link Mk II: navigation"; the page row `n1215b-contacts-alarm`): "IMPACT 4.2 s · BRAKE" in the warning band, amber, then red with the vessel alarm's sound. A vessel's own warning goes first.
- It goes by whether the body can still brake to a harmless speed: amber from 2 seconds before braking must start, red from half a second before.
- Client only: no saves, networking or gameplay. `client/hud/BodyClosing`; the row is `ClosingHudLine`'s, the sound `ClientClosing`'s.
- Left: it looks from the body's middle, so an edge that only a shoulder would clip gives no warning; a vessel that does not frame the body gives none either.
- Tests: `BodyClosingTest` (6).
- Seen to fail: 4 of 4 faults (braking room left out; a harmless speed warned about; the later of two hits shown; the vessel's words on a body's row).
- Client look: seen on 2026-12-23, a Drone coasting at a wall at 7.5 b/s: nothing at 3 seconds, amber "IMPACT 1.8 s · BRAKE", red at 0.6 s, gone once it stopped; none standing still near the wall, none with the Mk I. The sound was not heard: a look has no ears.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-body-impact-alarm) A body's warning starts 2 seconds before it must brake, and the sound half a second before, instead of a vessel's 10 and 5 seconds to impact: a body is hurt from 5 blocks a second, so those would warn on every landing.
