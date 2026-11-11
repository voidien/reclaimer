## The warm server's weight (2026-11-11)

The owner's answer on the "Stretch Calls 11-11" page: a warm GameTest run is light while it only runs tests, heavy when it has to compile first.

- `tools/gametest-warm.sh` takes its own lock. `run` and `swap` take the light lock (`tools/light.sh`'s) when no source, resource or build file is newer than the last compile for that server, and skip Gradle; otherwise they take the heavy lock (`tools/heavy.sh`) and compile. `start` takes the heavy lock while the server comes up; the lock is free again once it waits for requests.
- `tools/gametest-warm.sh weight [main|aero]` prints which lock a run would take now.
- `tools/heavy.sh` gives its command `VR_HEAVY_HELD=1`, so the script wrapped in it does not wait for the lock it is under.
- A source edited while a light run waited for the light lock ends the run with "run it again" rather than compiling under the wrong lock.
- `tools/test_warm_weight.sh` (in `tools/verify.sh`) runs a copy of the script in a made-up checkout: what is light, what is heavy, and which lock each asks for.
- The guard is untouched: it still refuses to start another heavy job while a warm server is up.
- Tried on a real server (2026-11-11): `start` 13 s under the heavy lock; a run with nothing changed was light, 2 s; after a touched source it was heavy, 4 s with the compile, and light again after.
