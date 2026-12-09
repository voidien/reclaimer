## Batch client look, 2026-12-09 (`batch-look-1209`)
The stretch's PRs that added player text, looked at in the test client in two batches at the stretch's end (the owner's rule of 2026-11-16: a PR that adds or changes text a player reads is looked at before the stretch ends, in one batch if need be). Scripts: `batch-look-1.sh` and `batch-look-2.sh` in the stretch's audit folder; shots under `build/client-shots/batch1-*` and `batch2-*` in the look's worktree (not committed).
- Client look: `relay-unlock`: the "Dyson Sphere: Two worlds" toast and its log words read whole and wrap cleanly.
- Client look: `swarm-shield-power`: the goggles line "Swarm carries 25% of its stress (256 FE a tick)" reads whole.
- Client look: `relic-story-logs`: "Log: Crossed Out" reads whole in the Codex Journal.
- Not seen in a client: `relic-story-logs`'s own toast. Two toasts at once stack and the second was hidden under the first; a look for a single toast needs a gap or a shot of its own.
- Client look: `railgun-cross-dimension`: its two Sensor Card lines were seen in `relay-wear`'s look.
- Client look: `cave-cache-place`: `/void_reclaimer debug locate hollow` named an ice cave (cache cell 12834 1717 13803 of a giant at 12808 1768 13791); seen from about 13 blocks the locker sits set into the cave wall with its face toward the cavern, and from the cavern's middle it is a small dark block among the ice. Not looked at: whether it shows from outside the cave (the far wall).
- Tests: none new; this note records looks only. Ref: the stretch's merges `relay-unlock`, `swarm-shield-power`, `relic-story-logs`, `railgun-cross-dimension`, `cave-cache-place`.
- Known issues: none.
