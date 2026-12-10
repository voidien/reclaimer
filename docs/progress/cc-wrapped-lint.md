## Tests: the wrapped CC startup lives in one place (cc-wrapped-lint)

2026-12-10, a test under the owner's standing yes (test helpers and checks), the cc-wrapped-one builder's idea.

- Closes: cc-wrapped-lint

## What was built
- `GameTestWholeFilesTest.theWrappedStartupLivesOnlyInCCRealComputerGameTests` (fastTest): a source scan of the GameTests that fails on `window.create(term.current()` anywhere but `CCRealComputerGameTests`, whose `wrapped(run)` is the one "run in a window, write out.txt" startup since cc-wrapped-one (17363bcf1); it was patched in copies three times in one day. It also holds that the one own startup is found, so a rewrite of it is looked at again.

## Tests
- Faults (`tools/ship.sh --faults`): the own startup changed, a copy added to the data-disk test; both caught.

## Decisions pending (for the owner)
- Decided alone (tools, tests and debug aids): comments are scanned too, so even a comment quoting the call outside `CCRealComputerGameTests` fails it; none does today.

Not seen in a client: a unit test only.
