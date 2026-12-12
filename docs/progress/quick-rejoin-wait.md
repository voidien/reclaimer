## Tests & debug tools: a test client's rejoin waits for its own join line (2026-12-12, quick-rejoin-wait)

- `tools/client-test/quick.sh start` joining a server (`mp.sh join`, `VR_JOIN_LOG`) now reads the server log only past its length when the start began, so a rejoin waits for its own "joined the game" line; it matched the last join's line at once and said "in the world after 3s" while the client was still loading, and the next commands found no game ("the game took no command"). `mp.sh second start` had the same fix already (join-on-moving-deck's idea).
- Found in solo 12-12b's catch-up look (a guest logging out aboard an orbiting deck and back): its first run read every after-rejoin line too early.
- Not seen in a client: a tool's wait only; the catch-up look's second run used it and every rejoin read came after the real join (19 s, the join line at the server's 10:57:09 and 10:58:49).
- Ref: `quick-rejoin-wait`.

## Decisions pending (for the owner)
- (n1212b-da-quick-rejoin-wait) Decided alone (a tool): a test client's rejoin through `mp.sh join` waits for a join line written after it started, as `mp.sh second start` does. Keep / Undo it.
