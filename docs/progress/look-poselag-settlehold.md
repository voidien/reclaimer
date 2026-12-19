## Docs: look-poselag-settlehold, `/vrclient poselag` and `debug portal settlehold` looked at in the test client (2026-12-18, look-poselag-settlehold)

The two debug tools merged without a client look (vrclient-poselag, a5c57de7c: the heavy queue was busy; settle-hold-debug, 5384d39a7: its client half is a photo-facts line). Looked at on main 5384d39a7, `scene ship`, `debug sit`, pushing the deck forward with W:
- `/vrclient poselag` with no number: "Ship poses: on time (pose lag off)". `/vrclient poselag 20`: "held back 20 ticks on this client only (0 ships)" right after, then "(1 ships)" once the deck had moved: the count is the ships with poses kept so far.
- With the lag at 20, the photo facts said "Client sees Test Ship ... 1.6 from the server's, 18.9 ticks behind it"; with `poselag 0`, "0.2 from the server's, 1.4 ticks behind it" (Sable's own interpolation). The lag is the one asked for.
- The photo facts carry the new line "Client: no hold word waiting" (seated at a Helm, no crossing).
- `debug portal settlehold 15`: "A crossing ship's settle is held till 17 ticks after it crosses, until a server start or settlehold 0; 0 waiting"; with no number, the same; `settlehold 0`: "A crossing ship's settle is not held: it runs as it always does; 0 held earlier still waiting".
- Not looked at: a crossing with the settle held and a crew member the hold takes back (known issue tilted-crew-view's case); that is the next look of that known issue.

Client look: the facts files and the lagged shot are in `~/Projects/reclaimer-audit/solo-1218/look-1218/`.
Tests: none (a look).
Left: nothing.

## Decisions pending (for the owner)
- None.
