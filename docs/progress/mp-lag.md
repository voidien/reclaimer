## Debug: real lag for the multiplayer checks (2026-12-11, mp-lag)

- The owner's Build it (2026-12-11): `tools/client-test/mp.sh lag MS [JITTER]` starts `tools/client-test/lagproxy.py`, a TCP proxy on port 25571 in front of the dedicated server (25570) that holds every byte MS ms back each way (a round trip is twice that), plus up to JITTER ms drawn per chunk; one sender per direction takes the chunks in turn, so jitter never reorders the stream. While it runs, `mp.sh join` and `mp.sh second start` connect through it; a player already in must rejoin. `mp.sh lag off` stops it, `mp.sh lag` says whether it runs and at what delay. The two held-player fixes of 12-11 (`HeldMovePacketMixin`, `ReleaseGrace`) only show under lag like this; loopback has none.
- Listed in `docs/debug-commands.md` (the `mp.sh` row).
- Tests: `tools/test_lagproxy.py` (in the workflow's "Tool tests", in `tools/verify.sh` when the proxy or `mp.sh` changes, and on `tools/light.sh`'s list: it starts only an echo server and the proxy on free local ports): a round trip at 150 ms each way takes at least 300 ms, 0 ms is quick, 40 chunks under 60 ms of jitter arrive in order, a half-close passes through with the data before it, bad arguments are refused, and `mp.sh`'s usage lists `lag MS`.
- Seen to fail (`tools/fault.py`, tool target): the hold removed (round trip 0.4 ms), the half-close turned into a close (the echo lost), the negative-delay refusal removed, and a priority queue in place of the in-turn queue (chunks reordered under jitter): 4 of 4 caught. A `max(last, ...)` ordering guard first written was not caught, because the in-turn sender already keeps order: it was dead code and is gone.
- Not seen in a client: no player text. Tried by hand with `mp.sh lag 100`, `mp.sh lag`, `mp.sh lag off` (no server up); not yet run with a real dedicated server and client behind it.
- Ref: `mp-lag`.

## Decisions pending (for the owner)
- n1211w-da-mp-lag-proxy: the lag switch is a small Python TCP proxy started by `mp.sh lag MS [JITTER]` on port 25571, the same delay each way, which `join` and `second start` use while it runs (no root needed, unlike `tc netem`; decided alone).
- n1211w-da-lagproxy-light: `tools/test_lagproxy.py` goes on `tools/light.sh`'s list of light tool tests (it starts no game or Gradle, only local sockets for under a second; decided alone).
