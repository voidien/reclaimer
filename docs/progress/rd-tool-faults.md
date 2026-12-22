## 2026-12-22: The Retro Diffusion tools retry a failed job, never lose a paid one, and know today's prices (`rd-tool-faults`)
- An audit after the owner's second trial read every request our tools make against RD's current docs. This is the money half of it.
- **A job RD failed can be tried again.** RD answers a key it knows with the job it made then, and we sent the same key each time, so only `--again` got past a failure. A failed (and refunded) job now gets a new key: images, 3D models, animations, model revisions, and the `--fix` edit tools.
- **A reply lost on the way is not paid for twice.** The request goes to `art/rd/state.json` under its key before it is sent, and the next run or `--resume` asks again under that key. With `--again` the key used to be lost with the connection.
- A job waiting for a plan slot (`waiting_for_plan_slot`), or in any state we do not know, counts as still running. It used to be dropped.
- Offline prices match RD's list of 2026-12: edit tools $0.12 (we said $0.18), effects $0.07 ($0.25), RD Pro above 256 px $0.26, and the Craft, Core, Lite and advanced animation styles. A style with no known price stops the run instead of counting as $0.06.
- `CLAUDE.md` and `docs/standing-rules.md`: RD's service has been used for real now, by the owner in their own terminal; the key rule is unchanged.
- Tests: `test_a_job_rd_failed_is_asked_for_again_under_a_new_key`, `test_a_lost_reply_is_asked_for_again_and_paid_once`, `test_a_failed_edit_is_asked_for_again_under_a_new_id` and `test_offline_prices` in `tools/art/test_rd_generate.py`, against its fake server; all five art tool suites pass.
- Left: the picture half (the sheet cutter, transparent inputs, RD's Craft styles) is the next PR. Which style and which words are best waits for the owner's third trial.
- Not seen in a client: tools only.
