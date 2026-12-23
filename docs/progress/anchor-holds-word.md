## 2026-12-23: the Helm says when the Station Anchor holds the vessel (`anchor-holds-word`)
- A pilot who presses a key at the Helm of a vessel its own charged Station Anchor holds now reads "The Station Anchor holds this vessel still. Switch off its Hold to fly." on the action bar, once a press. Before, nothing moved and nothing said why; the Codex's First vessel page has a player join their first ship with an Anchor.
- `HelmBlockEntity.sayAnchorHolds`, on the server. The Anchor's hold itself is as it was; no numbers, saves or networking changed. Row `n1223e-da-anchor-holds-word`.
- Tests: `AnchorHoldGameTests.aPilotIsToldTheirAnchorHoldsTheVessel`. Seen to fail: 2 of 2 faults.
- Not seen in a client yet.
