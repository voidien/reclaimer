## Debug: a second play-test bundle in the same second gets its own name (2026-12-12, bundle-name-free)

- From the record-auto-bundle builder's idea: bundle zips are named by the second (`<stamp>-<player>.zip`, `<stamp>-server.zip`), so a second bundle in the same second, such as a hand-made `debug record bundle` beside the one an autorecord stop now makes, or two quick `/vrclient record bundle`s, replaced the first. `PlaytestBundle.freeZip` gives the next free name, `-2`, `-3` and so on before `.zip`, counting a zip still being written (its `.part`) as taken; both bundles name their zip through it, so every reply and log line names the file really written.
- Test: `PlaytestBundleTest.aSecondBundleInTheSameSecondGetsItsOwnName`. Seen to fail (`tools/fault.py`): 2 of 2 caught (the `.part` not counted; no suffix at all).
- Decisions pending (for the owner):
  - (n1211w-da-bundle-name-free) a bundle whose name is taken gets "-2", "-3" before ".zip", as the recorder already names a second recording folder in one second (tool; decided alone).
- Not seen in a client: a file name.
- Ref: `bundle-name-free`.
