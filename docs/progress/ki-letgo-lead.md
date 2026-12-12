## Docs: the late let-go known issue's lead, corrected by a second run (2026-12-12, ki-letgo-lead)

- `docs/known-issues/mp-held-release-late-packet.md` (and the list): a second `check-held` (thrusters, 150 ms each way; `~/Projects/reclaimer-w79/run-server/void_reclaimer/playtest/20261212-030807`, WARN after all 3 let-gos) repeated the first's lines: 7.8, 7.8 and 9.0 blocks behind the server's carry, at 3.7, 56.8 and 3.7 b/s against 55.6. The let-go made at full speed was pulled back in both runs, so fold 12's lead (the client's thruster flight taking the carry) is narrowed: what every pulled-back let-go shares is its place, the lag's carry behind. The lead now: give the client the server's place and carry at the let-go, or have the server take the client's. Not built: gameplay and networking, after the weekend.
- Decisions pending (for the owner):
  - None (a known issue's evidence).
- Not seen in a client: no text a player reads changed.
- Ref: `ki-letgo-lead`.
