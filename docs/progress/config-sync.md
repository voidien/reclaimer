## Multiplayer: the server's main config reaches every player (2026-12-11, config-sync)

- A server sends its whole `void_reclaimer-common.toml` to each player on login, and again to everyone when the file is reloaded (`ConfigSync`, `network/ServerConfigPayload`). The player's game takes it into memory with FML's `ConfigTracker.acceptSyncedConfig`, never writing the player's file, and reads its own file back on leaving (`client/ClientConfigSync`). The owner of a singleplayer or LAN world is sent nothing. `ConfigStale` leaves a server's values alone. Rule in `docs/design/world-and-dust.md`.
- Tests: `ConfigSyncTest` (who is sent it, the bytes arrive whole, the file fits one payload). FILL-TESTS
- Seen to fail: FILL-FAULTS
- Not seen in a client: no player-visible text; checked on a dedicated server with two clients in `tools/client-test/mp.sh` (FILL-MP).
- Known issues: after a server's config has been taken once, the player's own config stays a copy in memory until the game restarts, so an edit to the file in that time is not watched (FML forgets the file's path once a copy replaces it). Values a class read once at load do not follow the server's.
- Decisions pending: none (the idea n1211w-idea-config-sync was "Build it").
- Ref: the explorer's lookup in `~/Projects/reclaimer-audit/solo-1211b/mp/config-sync-lookup.md`.
