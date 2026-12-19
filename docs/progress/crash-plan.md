## Docs: crash-plan, the crash feel, the warning and the Repair Bay planned (2026-12-18, crash-plan)

- The owner's answers on the "Crash damage calls" page (https://claude.ai/artifact/UR4epY9sfLiqi4TbpjHQh5, `n1218j-*`, 16 rows, 14 as recommended; the bay is a multiblock frame, reach 64 then 256 a side in chat, 8 blocks a second) and three calls in chat (an any-size box frame, the larger the bay the more Forge Energy; the bay locks the ship and lets go on thrust; only a ship wholly inside), written into `docs/design/ships-and-stations.md`, "Crash damage: the feel, the warning and the Repair Bay", with its 12-PR plan. The old heading "research only, nothing built" was stale: crash damage was built by the block wear plan of 2026-11-17/18.

Tests: none (docs only).
Not seen in a client: docs only.
Left: the 12 PRs.

## Decisions pending (for the owner)
- (n1218k-q-bay-fe-scale) The Repair Bay's "larger bay, more RF": 200 FE a block for a box up to 32 blocks on its longest side, then in step with that side (1,600 FE a block at 256); two config numbers. A number, so a question; built this way until answered.
- (n1218k-da-destructive-warn) With Sable: Destructive loaded, ours logs a warning at start-up and says once in chat to an operator that both mods break blocks on a crash; nothing is turned off. Decided alone.
