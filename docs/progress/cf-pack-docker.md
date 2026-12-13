## Tools: the play-test pack's server folder can be run in Docker (2026-12-12, cf-pack-docker)
The owner's yes in chat (2026-12-12, "add the --docker; default will be just no docker"), after asking whether to run the server in a container.

- `python3 tools/pack/cf_pack.py server --docker` (off by default) also writes `docker-compose.yml` in the server folder (`cf_pack.compose`): the folder mounted at `/server` as it is, its own `run.sh nogui` started in `eclipse-temurin:21-jre` as the folder's owner (the uid and gid of whoever ran the script, so no root-owned files), `HOME` the folder, port 25565, `mem_limit: 8g` with `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75` (Java's default 25% of a container's memory is too little for this pack), `stdin_open` and `tty` for `docker attach`, `restart: on-failure:3` (a crash restarts it; a clean stop or the EULA's refusal does not loop). The EULA stays as `eula.txt` says.
- Tests: `tools/test_cf_pack.py` (20 now): off unless asked, the compose file's lines (and no EULA in it), and `docker compose config` reads it where Docker is installed (skipped elsewhere, so CI runs the first two).
- Seen to fail: three faults by hand (`--docker` on by default, the container run as root, the ports key misspelt), each caught.
- Docs: `docs/PLAYTEST.md` section 9e ("In Docker"); the `docs/debug-commands.md` row.
- Not seen in a client: a tool; no text a player reads.

## Decisions pending (for the owner)
- (n1212c-da-cf-pack-docker) Decided alone, yours to undo: how the compose file runs the server. A plain Java 21 image running the folder's own `run.sh` (not `itzg/minecraft-server`, which would download NeoForge and the mods again by its own rules and needs a CurseForge API key for a pack), as the folder's owner, an 8 GB cap with 75% for the JVM, restarted up to 3 times after a crash, RCON not mapped.
