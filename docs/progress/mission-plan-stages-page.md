## Tools, Mission Control's page lists each plan's PRs with their evidence ticks (2026-12-04, mission-plan-stages-page)

Round 3, the page side of the plans' evidence (`mission-plan-stages` gave the data), in `tools/mission/server.py` and `index.html`:

- **`GET /api/plan?id=STEM`** beside `/api/agent`: one plan's PRs (`server.plan_detail`), STEM being the plan's folder stem (`glance.plan_key`). Each PR comes in the plan's order with its title in plain words (`sections.title_plain`; the slug only when it has no title), five ticks in words (planned, being built, landed, tested, looked; "no screen change" for a landed PR that owes no client look; "being built" also while a live work folder holds it) and its slug, merge and time for the details tap. Same key rules as every route (403 without it under `--lan`), GET and HEAD, and 404 JSON for an unknown id. The phone's snapshot still carries only each plan's counts.
- **Health** reads each plan as one sentence from `glance.health.plans[].counts`: "Control panel plan: 15 of 64 changes have landed; all passed a full test run; 1 still needs a look in the game. 1 is being built now: ..." (1, 0 and many each read right: "1 of 1 change has landed", "none has passed a full test run yet"). A plan whose changes have all landed folds into "Done: ...". A line "N changes have landed since the last full test run that passed" taps to the timeline.
- **A plan tapped** fetches its list once on open (again at a refresh when it is over 30 s old) and lists its changes by title, each with its tick row and a "details" tap holding the slug, merge and time.
- `docs/debug-commands.md`: the server's row names the route and the Health sentences.

Tests (`tools/test_mission_server.py`): the live route on port 0 answers by folder stem with the key, in the plan's order, HEAD too; 403 without the key or with a wrong one under `--lan`, a cookie works; 404 JSON for an unknown, empty, display-name or path id; POST/PUT/DELETE 405; `plan_detail`'s five ticks, "no screen change", being built from live work, plain titles; the page harness: the sentence with 1, 0 and many, none passed and still-to-look, the Done fold, the opened list's titles (no slugs) and tick row, the slug behind details, the "since the last green run" line in singular and plural and its tap to the timeline, and a plan that cannot be loaded. Faults (`tools/fault.py`, each failure read, all 12 caught): the route dropped; "no screen change" dropped; being built from live work dropped; the plain title dropped; the plan's order dropped; an unknown id answered 200; "has" for one landed dropped; the Done fold dropped; "none has passed" dropped; the waiting line's tap sent to Health; the page's fetch path wrong; the still-to-look clause dropped.

Client look: `tools/mission/look.py` at 390 x 844 on a server on port 8797 with the live data: Health shows the CI line, "20 changes have landed since the last full test run that passed. ›", the Control panel plan's sentence and "Done: Vanilla kit3 plan."; tapping the plan lists its changes by title with green ticks and a "details" tap, nothing cut off at the phone's width.

## Decisions pending
- n1204p-da-mission-plan-stages-page-1: a plan's PR list is fetched from `/api/plan` when it is opened (and again at a refresh when over 30 s old), never carried in the snapshot, so the phone's snapshot stays small as the plans grow.
- n1204p-da-mission-plan-stages-page-2: each plan is one sentence ("N of M changes have landed; K passed a full test run; ..."), not a row of counts, so the owner reads where it stands without decoding numbers.
- n1204p-da-mission-plan-stages-page-3: a landed PR that owes no client look shows a done tick "no screen change" instead of a dash or a blank "looked", so it never reads as a look missed.
- n1204p-da-mission-plan-stages-page-4: a plan counts as done (folds into "Done") once every change has landed, even before a full run covers them all, because "landed" is what the plan tracks; the tested count stays in its sentence when it is opened.
- n1204p-da-mission-plan-stages-page-5: the ticks' words and the plain titles are made by the server (`plan_detail`), the sentences by the page, so the route's answer is already plain English and testable in Python.

## Known issues
- None.
