## Tools: the Mission Control tests run beside a heavy job (2026-12-04, light-mission-tests)
- From row: n1203u-idea-light-list
- What: `tools/test_mission_collect.py`, `tools/test_mission_server.py` and `tools/test_mission_timeline.py` are on `tools/light.sh`'s list of light tool tests, so they (and a `tool` fault whose command is one of them) run beside a heavy job instead of queueing under its lock. Each read first: they start no Gradle and no game (the server test starts the mission server on a local port 0 and runs `node` over the page's script; every file it writes is in its own temp folder), and they ran in a few seconds each.
- Tests: `tools/test_light.sh` (+ 5 checks on light.sh's real list: every name is a file in `tools/`, none is there twice, each of the three Mission Control tests is on it). The three tests run through `tools/light.sh` and pass.
- Seen to fail (`tools/fault.py "tool bash tools/test_light.sh"` through `tools/light.sh`): 3 faults, each caught: a mission test off the list ("test_mission_server.py is on the list"), one name twice (2 checks), a name with no file ("every test on the list is a file in tools/").
- Not seen in a client: tool change, no game code and no player text.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1204d-da-lightmission-pin: `tools/test_light.sh` now also pins the real list (names exist, no repeats, the Mission Control tests on it), so a renamed or deleted test cannot leave a dead entry. Tool.
