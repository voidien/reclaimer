## 2026-12-23: a target contact with a lead marker and a match-speed cue (`lead-target`)
- With a HUD Link Mk II, look at a contact and press Ctrl+T to make it your target; press it looking at nothing to let it go (the owner's `n1223c-q-lead-target`). The target is also the pin: it stays marked with a white outline, on the view and on the radar disc, though five others are nearer.
- Four white corners show where to point to meet it at the speed you have, with "there in 12 s". Bring the drift ring (at a Helm the prograde ring) into them.
- The target's label says when to burn to match its speed: "match speed in 8 s", amber from 5 seconds, "match speed now" in red, then "speed matched".
- Client only: no saves, networking or gameplay. `client/hud/ContactTarget`, `Lead` and `TargetLeadLayer`; the lead marker hides alone as `lead`.
- The key is there only with a Mk II fitted (`ArLinkKeyContext`), so without one Ctrl+T still opens the chat as T does.
- Tests: `LeadTest` (8), `ContactTargetTest` (5), and the key, gate and piece lists.
- Seen to fail: 12 of 12 faults (the hull left out of the meeting; a faster target met in the past; the later of two meetings; a lead standing still; the burn reckoned from the closing speed alone; "matched" never said; red dropped for amber; a hull not counted to its edge; the bigger of two under the crosshair; the target listed twice; a target back in range still lost; the key on plain T).
- Client look: `navigation-1` to `-7` and `lead-1` to `-3` (`~/Projects/reclaimer-audit/solo-1223d/navigation/`): the target chosen, outlined on the view and the disc, still marked while looking away, let go; the corners ahead of a crossing vessel, the cue counting down to amber. Not seen in a client: "match speed now" in red, the lead at a Helm under way.
- Left: the player's own label on the target. It needs a text box over the flight, so it was not simple; routes are not built.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223d-da-target-key) Decided alone: the target key is Ctrl+T, there only with a HUD Link Mk II fitted.
- (n1223d-da-target-words) Decided alone: the target's words, colours and the four white corners; it is let go after 5 seconds out of the contacts.
