## 2026-12-21: The test client starts in a checkout that has the world but no options (`client-options-seed`)
- `tools/client-test/quick.sh start` copied `options.txt` only together with the test world. A checkout whose world a script had copied itself got none, the game stopped at the first-launch screen, and the run ended after 150 s with "no 'joined the game'" (`discovery-list-now`'s look, 2026-12-21). The options are now copied whenever they are missing; a checkout's own are kept.
- `tools/ship.sh`, when the look check finds changed looks, says where the new and old pictures are and asks for them to be looked at before `SHIP_LOOKS=accept`: `look-arena-drone-still` took a wrong picture into the baseline because it came out the same twice (`held-idle-stuck`).
- Test: `tools/test_quick_seed.py` (3), seen to fail on the old script.
- Not seen in a client: a script change; its next use is the next client start in a fresh worktree.

## Decisions pending (for the owner)
- (n1221j-da-client-options-seed) Decided alone: the test client copies missing options, and the ship script asks for changed pictures to be looked at before they are accepted.
