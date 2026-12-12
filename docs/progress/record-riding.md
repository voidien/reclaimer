## Debug: the play-test recorder says who rides what, and the report leaves carried moves out of the snaps (2026-12-11, record-riding)

- From the lag rehearsal of 12-11 (`rehearsal-report-2.md`): Dev, seated at a Helm while its ship flew at about 18.6 b/s (his body's top speed 10), showed 16 snaps, and Tester2, held on the deck while it sped up, 3 held ones. The server measures `speed_bps` from where the player was a second before, so a carried body's speed is in the data, but over its own top speed every second.
- `debug record`'s `samples.csv` has a last column, `riding`: the type of the entity the player rides at the root (`void_reclaimer:helm_seat`), empty for none (`PlaytestRecorder.riding`, `PlaytestFormat`). Read only; last so that older readers read on.
- `tools/playtest_report.py`: a jump made riding something (the `riding` column at either sample) is listed as "carried, not snaps: N (biggest X blocks; N riding TYPE)", and so is one held at both samples whose gap is within 8 blocks of the last second's speed ("held, matching its last speed"); a held jump the last speed does not explain stays a snap. A file with no `riding` column reads as before. The per-player crash count says "crashes (body impacts)", not "crashs". Listed in `docs/debug-commands.md`.
- On the rehearsal's own recording (no `riding` column yet): Tester2's 3 held snaps leave for carried (12 to 9); Dev's 16 stay until the next recording. Tester2's other 9 are after the release, standing on the moving deck with `vessel` empty: see the idea in the result.
- Tests: `PlaytestRecordTest.aRiderNamesWhatItRidesInTheLastColumn` (and the header and row tests updated); `tools/test_playtest_report.py` `test_a_rider_s_jumps_are_carried_not_snaps`, `test_a_held_body_s_jumps_at_its_last_speed_are_carried_but_a_sudden_one_is_a_snap`, `test_a_recording_with_no_riding_column_reads_as_before`, `test_a_crash_is_counted_as_a_body_impact`.
- Not seen in a client: a recorder column and a tool's text.
- Ref: `record-riding`.

## Decisions pending (for the owner)
- n1211w-da-record-riding-no-speed: no carried-speed column: `speed_bps` is already measured from the position a second before, so it is the carried speed, and a seat's own motion on a Sable ship is not certain to be the ship's. Decided alone (tools).
- n1211w-da-record-riding-either-end: a jump counts as carried when either of its two samples rides something, so the seconds of sitting down and standing up from a moving Helm are not snaps either. Decided alone (tools).
- n1211w-da-record-riding-held-sudden: a held body's jump is carried only when its gap is within 8 blocks of the last second's speed; a sudden one stays a snap, as a held body jumping is what the hold fixes look for. Decided alone (tools).
