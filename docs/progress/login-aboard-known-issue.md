## Docs: known issue, logging out aboard a vessel that moves on (2026-12-11, login-aboard-known-issue)

- The fix branch `hold-login-load` (with `join-on-moving-deck` stacked in) passed its GameTests and verify after the review's two must-fixes, and a real two-player `mp.sh` run (2026-12-11): a player held on the deck came back held on it 500 blocks on and followed it on a further jump, but a player seated at the Helm came back floating where they had logged out. By the owner's answer of 2026-12-11 (park it if the real-client check still fails), it is parked; `docs/known-issues/login-aboard-moved-vessel.md` records it, and `docs/PLAYTEST.md` §9d tells players not to log out aboard a vessel someone else flies on without them.
- Ref: `login-aboard-known-issue`.
