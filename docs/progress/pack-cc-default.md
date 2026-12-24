## Tools: pack-cc-default, CC: Tweaked rides in the play-test pack by default (2026-12-23)
- `tools/pack/cf_pack.py build` and `server` carry CC: Tweaked's Modrinth jar unless `--no-cc` is given (the owner, 2026-12-23: "I want with cc tweaked to be the default"). The plain zip name is now the one with CC; the one without ends in `-no-cc`. `--with-cc` still works and changes nothing.
- Tests: `test_cc_rides_along_unless_left_out` in `tools/test_cf_pack.py`, for both commands. Seen to fail with the default turned back to off.
- Known issues: none. Not seen in a client: a pack tool, no game code.
