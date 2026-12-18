## Docs: HANDOFF's next steps brought up to date (2026-12-18, handoff-login-landed)
- `HANDOFF.md`: `join-on-moving-deck` and `hold-login-load` landed (edba45864, cfa26c448), so `orbit-log` is the only parked branch; the ship cameras' line says PRs 1-6 are built and `cam-turn` (PR 7) is next.
- Dropped: `seat-wait-no-chunk-load`, from finding 1 of the hold-login-load review (a Helm seat waiting for its vessel looks up the Helm's block entity, which was thought to load the plot's far chunk each call). The fault check showed it moot: with the early return taken out, the test counted the Helm's plot chunk loaded 0 times in 20 ticks of the wait (`ChunkEvent.Load` at that chunk), and the earlier `hasChunk` check did not catch it either, so the lookup costs no chunk load there. The branch is kept at `refs/archive/seat-wait-no-chunk-load` (the `HelmSeat.follow` change and the counting test).
- Tests: none (docs only). Not seen in a client: no player text.

## Decisions pending (for the owner)
- None.
