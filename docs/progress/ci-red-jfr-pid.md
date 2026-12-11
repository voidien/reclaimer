## Tests, CI & debug tools: jfr.sh follows quick.sh's pid() again (2026-12-11, ci-red-jfr-pid)

- Main went red on GitHub (run 48873955276 on 93a4f374d, the tool tests): `test_jfr_top.py`'s `test_finds_the_client_as_quick_sh_does` holds `tools/client-test/jfr.sh`'s `pid()` to a copy of `quick.sh`'s, one line each, and mp-smoke had spread `quick.sh`'s over five lines to leave out a second player's client on display :98. `quick.sh`'s `pid()` is back on one line, doing the same, with a comment saying why, and `jfr.sh` takes the same line, so a profile never lands on the second player's game either.
- Tests: `python3 tools/test_jfr_top.py` passes (20); the test that failed is the check.
- Not seen in a client: no player-visible change.
- Known issues: none.

## Decisions pending (for the owner)
- None.
