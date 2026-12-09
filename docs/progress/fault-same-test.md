## 2026-12-09: Tooling, `tools/fault.py --same-test` names the test once (`fault-same-test`)
- `tools/fault.py --same-test "main X" F old new -- G old new ...`: after the flags, `--same-test TARGET` names the test once and each fault after it gives only its FILE OLD NEW triples. The form with a test before each fault works as before, and `--lane` (so `tools/light.sh`) reads the new form too. Its `-h` text and the row in `docs/debug-commands.md` say so.
- Closes: n1209m-idea-fault-same-test
- Tests: `tools/test_fault.py` checks that the same test reaches every fault, that a fault naming its own test runs that one, that the old form is unchanged, that `--lane` reads the new form, and that `--same-test` with no test, a blank one, a short fault or an empty last fault exits 2. Seen to fail: `tools/fault.py --same-test "tool python3 tools/test_fault.py"` (the new form checking itself), with the test not added to the faults and with `--same-test` not read, both caught.
- Not seen in a client: tool only.

## Decisions pending (for the owner)
- Decided alone (a tool detail): under `--same-test`, a fault that still names its own test (one argument more than its edits) runs that test instead of being refused, since the count of its arguments tells the two apart and it lets one odd fault ride in a chain.
