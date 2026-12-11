# mp-smoke (2026-12-11, solo 12-11b, multiplayer readiness)

Tools and docs for the owner's weekend multiplayer play test (the owner's go, 2026-12-11 ~14:05).

- `tools/client-test/mp.sh`: a dedicated server of this checkout (`server start|cmd|log|stop`; `./gradlew runServer`, its own folder `run-server/`, port 25570, offline, RCON on 25575, vanilla's defaults otherwise), the usual test client joining it (`join`, so every `quick.sh` command works on it) and a second player on display :98 in `run-2/` (`second start|cmd|shot|stop`). `tools/client-test/rcon.py` is its RCON client.
- `build.gradle`: `-PjoinServer=HOST:PORT`, `-PclientUser=NAME`, `-PclientDir=DIR` for `runClient`; the `server` run plays in `run-server/` (it shared `run/` with the GameTest server's world), and gets the one-start-thread line in its `fml.toml` as the other runs do. `.gitignore`: `run-server/`, `run-2/`.
- `quick.sh`: `VR_JOIN=HOST:PORT start` joins a server instead of a world; its own client is the one not on display :98; it looks for display :99's Xvfb, not any Xvfb (`client.sh` too).
- `docs/PLAYTEST.md`: "9d. Multiplayer" (hosting, flying, one config for everyone, op, the shared spawn, what to check, what is known) and "9e. Sharing the play-test pack" (what the mod needs, licences, a CurseForge-format pack).
- `docs/debug-commands.md`: `mp.sh` and `rcon.py`, and a row under "Find a tool by task".
- Multiplayer check: LOOK.

## Decisions pending (for the owner)
- None.
