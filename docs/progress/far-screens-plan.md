## 2026-11-16: a plan for far machine screens (build order step 6)
`docs/design/plans.md`, under "Remote control", gets "Next, far machine screens". It holds the four Antenna page rows on it (all as recommended), what the code has today, and the three PRs to build it in. Nothing is built: the late stretch ended before it, and PR 1 adds saved data, which wants the full CI after it.

Docs only, no code.
Client look: none needed, since no player text changed.

## Decisions pending (for the owner)
- **What "the network reaches you" means for the main body** (mine, 2026-11-16, for `ar1116-screens-from`): inside a powered Relay's range, or a seat's range too. Default for PR 2: a lit Relay's range, a Range Module's, or a seat's, since those are the network's nodes today. A seat's reach then also lets you open screens from beside your own seat.
