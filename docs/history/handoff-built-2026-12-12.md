# HANDOFF.md, moved 2026-12-15

Word for word from `HANDOFF.md`'s Next list, moved to make room (its cap is 8,000 characters); the short line left there points here.

- **A guest back aboard an orbiting vessel (2026-12-12):** the LAN look is done: a guest who logs back in while their vessel is behind is now carried by its catch-up and their client takes the kick (crew-login-behind). The kick is now the hull's speed for such a guest (rejoin-kick). A catch-up now waits for such a guest's client to confirm where it is (kick-resend), and the guest lives; since rejoin-dampener-frame (12-12) they keep the vessel's frame until they first steer and are set at their place on the hull as they woke (LAN look: kept with the deck 55 s); left: a ~13-block jump at first (`rejoin-carried-drift-out`); a hovering guest (`rejoin-hovering-guest-left`) and the row n1212c-q-carried-deck-after-steer.
- The owner's perf asks of 2026-12-01 and 12-02 are built (moved to `docs/history/handoff-built-2026-12-01-to-02.md`); left: the body host's renderer (`n1202b-perf-body-host-render`, Later); the orbit scene's decks in a dust cloud were fixed by `scene-decks-no-drag` (2026-12-10).

Moved 2026-12-20 (handoff-room-1220):

- **Ship cameras (the owner's go, 12-16):** all 12 PRs built (through `cam-help`, 12-18); looks through `scene perf_cameras`; the plan: `docs/design/ships-and-stations.md`, "Ship cameras: the system".

## Moved from HANDOFF.md, 2026-12-20
- **Ship cameras (12-16):** all built (`docs/history/handoff-built-2026-12-12.md`).
- **A guest back aboard an orbiting vessel (2026-12-12):** built through `rejoin-dampener-frame`, `rejoin-holdack` and `rejoin-disarm` (2026-12-19); its three known issues closed by `rejoin-quiet-frame`, `rejoin-standing-report` and `trace-from-login` (12-20) (state: `docs/history/handoff-built-2026-12-12.md`).

## Moved from HANDOFF.md on 2026-12-24, both in main
- **Flying and ship building, polished (12-23):** in main; every changed number and choice is on the Running page. Clips: https://claude.ai/artifact/Xa4SAg7MGDL69JnTnJXc5e.
- **New bodies (the owner, 12-21/22):** a gyroscope Drone, a Diver (1.2 blocks), a knight Mech (1.8); Ship, Shuttle and Titan gone, the Colossus stays (`n1222a-q-colossus` open). In main.
