## 2026-12-24: ship identity, landings beside the gate, and the server pack (`wrap-1224b`)
- The owner's 20 answers on the Running Decisions page (all as recommended) moved to `docs/history/running-decisions-answered.md`; 35 new rows and 3 ideas went on the page.
- Full CI on a529653ba (seed 2770953531), 86e8e2223 (seed 2263409186), 91cf06255 (seed 2446263845), 006417084 (seed 6559496), 01b88f748 (seed 28872564) and b283fbe4d (seed 2994994148) green, recorded. The run between them, on be268353f, was red for a test that depended on the tick it began in (`plume-test-phase`) and a job past its 30 minutes (`ci-aero-split`).
- The owner answered all 38 open rows the same day; they moved to the archive too, and 5 new rows went on the page.
- `docs/PLAYTEST.md`, section 9h: what to try of the ship names, plates, logs and landings; 9i: of the bridges and the hangar bays.
- The known issue `ci-due-land-slow` is closed: `ci-due-one-read` had fixed it the day before.
- **The two-player runs** (a real server and two real clients, the ship crossing to Earth and back again and again): RUNS
- The owner asked whether the agent board (kit 2) could replace some of our steps. Tried offline with the page's 38 rows: all went in with their ids. It would save the rebuild and republish of the whole page for each new row. Missing: pictures on a question, the Mission Control section of a row, and its answers in the archive's form. Nothing was set up.

## Decisions pending (for the owner)
- (n1224e-q-agent-board) Whether to try the agent board for new decision rows for a week. Default: nothing changes, the Running Decisions page stays.
