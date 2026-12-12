## Tests & debug tools: a LAN game in the multiplayer checks (2026-12-12, mp-lan)

- `tools/client-test/mp.sh lan [PORT]`: the usual test client's world is opened to LAN (`/publish`, 25580); `second start` and `lag` then aim at it while it listens. `mp.sh check-held --lan` runs the let-go check in a LAN game (`check_held.py`, the host's chat standing in for RCON). `debug/LanOffline`: with `-Dvoid_reclaimer.lanOffline=true` (the client run's `-PlanOffline`, which `quick.sh start` now passes) a world the client hosts skips the account check, never on a dedicated server; a test client has no real session, and a LAN game refused its second player with "Invalid session" before.
- Why: the owner asked for a LAN check before the weekend play test (2026-12-12). The checks had only run on a dedicated server.
- What the LAN check showed (2026-12-12, this branch): Tester2 joins the host's LAN game, spawns in deep space at 0.5 64 0.5, and the two see each other. `mp.sh check-held --lan` (150 ms each way, 3 let-gos at 60 b/s): WARN, each let-go pulled back by vanilla's "moved too quickly", 17.5 to 18.7 blocks off, 17 ticks after it, the same as on the dedicated server (`mp-held-release-late-packet`). Log: `~/Projects/reclaimer-audit/solo-1211b/lan-check-held.log`.
- Tests: `LanOfflineTest` (a client world with the property, without it, a dedicated server with it).
- Not seen in a client: no text a player reads changed (one log line, at the host's start, only with the property).
- Ref: `mp-lan`.

## Decisions pending (for the owner)
- (n1212a-da-mp-lan) Decided alone (a test aid, owner's yes to editing the script and a second client, 2026-12-12): the LAN mode (`mp.sh lan`, `check-held --lan`) and the dev-only `-PlanOffline` switch, which lets a test client's LAN game take a second test player without a real session; never on a dedicated server. Keep or Undo it.
