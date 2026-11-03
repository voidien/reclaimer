## Fault checks and landing as tools
- `tools/fault.py` and `tools/ship.sh` are the scripts used by hand for the last forty PRs, moved out of a session's scratch folder so every session has them. `tools/fault.py` also says when a run proved nothing because the fault didn't compile, which a bare "BUILD FAILED" hid twice.
- `tools/ship.sh` runs `fastTest` first, the T14's second tip, because a filtered GameTest run doesn't compile the unit tests.
