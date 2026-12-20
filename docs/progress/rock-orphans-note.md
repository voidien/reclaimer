## Docs: rock-orphans-note, the orphan rocks' fix waits on the owner (2026-12-20)
The known issue of comet heads and shower rocks left behind when their chunk was put away at a run's end (`comet-head`, `rock-shower`) now says what was tried and what waits.

- `docs/known-issues/comet-head-unloaded-at-end.md`: a sweep in `DiscoveryTicker.second` finishing any loaded `comet_head` or `shower_rock` ship no run names was tried and dropped, because `CometHeadGameTests` and `RockShowerGameTests` make runs outside the clock and the sweep would touch their rocks mid-test; the fix that holds saves the unfound ids in `DiscoveryClock`, saved data, so it is the owner's question (`n1220a-q-rock-orphans-saved`, Build it recommended).

Tests: none; a docs change (the known-issues list is rebuilt by `tools/known_issues.py`).

Known issues: unchanged, still open.

## Decisions pending (for the owner)
- (n1220a-q-rock-orphans-saved) Orphan comet heads and shower rocks are left as they are until the owner says whether the saved discovery clock may keep their ids to finish them when they load (`rock-orphans-note`).
