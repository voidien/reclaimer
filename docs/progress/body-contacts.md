## 2026-12-23: bodies are contacts on the HUD Link Mk II (`body-contacts`)
- The HUD Link Mk II marks the bodies near you as it does vessels and rocks: "Body 40 b, closing 1.2", with a small figure as its mark, on the view and on the radar disc (the owner's `n1215b-contacts-what`: "Vessels, big bodies, stations, asteroids and black holes"). Another player's body counts, and one with nobody in it.
- A body from a Mech's size up is always marked, a Diver or a Drone only when it is about to hit you, as small rocks are. A body inside a vessel's box is not marked: the vessel is.
- It never says whose body it is: names come with the transponder.
- Client only: no saves, networking or gameplay. `ContactLayer.Kind` holds each kind's word, shape and size.
- Tests: `ContactTest` (7).
- Seen to fail: 3 of 3 faults (every small body marked; a Mech too small to count; only a body inside every vessel at once left out).
- Client look: 2026-12-23, a Drone with the Mk II and empty bodies. "Body 43 b" on a Mech ahead and its figure on the disc; a Diver 20 blocks off not marked while still, then in red with "closing 3.3" as the Drone flew at it, and unmarked again once it stopped; nothing when alone. Another player's body was not looked at.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-body-contacts) Contacts say "Body" for another player or an empty body, always from a Mech's size up and smaller ones only on their way to hit, never whose it is. Its mark is a small figure drawn in code.
