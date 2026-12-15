## Tests: caps on assist's cached prefix (2026-12-15, assist-prefix-cap)
- The cheat-sheet builder's idea of this stretch: `AssistProgramTest.theCachedPrefixStaysUnderItsCaps` fails when `help vr/index` (the reference every request carries) passes 48,000 characters or `help vr/cc-api` (the sheet every Haiku request carries) passes 8,000: today they are 37,175 and 5,936. A page that grows past a cap is then a choice made on purpose, the cap raised in the test and said in the PR's note. 1 fault (the index padded by 12,000 characters), caught.
- Not seen in a client: a test only.

## Decisions pending (for the owner)
- Decided alone (`n1215j-da-prefix-caps`): caps a third or so over today's sizes, in characters (about 12K and 2K tokens), since both go out on every request.
