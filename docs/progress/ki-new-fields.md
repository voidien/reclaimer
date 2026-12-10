## Tools: known_issues.py --new writes the status, waits and checked fields (ki-new-fields)

2026-12-10, tools, under the standing yes (the ki-fields builder's idea: the cheapest way to fill the fields is for each new issue to start with them).

## What was built
- `python3 tools/known_issues.py --new SLUG "AREA" "TEXT" [--status WORD] [--waits "WHAT"] [--checked YYYY-MM-DD]`: the fields go under the area line in the build's order; a bad value is refused as in any file and the file is not kept; an unknown or doubled flag is refused before anything is written. The tool's help and `docs/progress/README.md` say so.
- `tools/test_known_issues.py`: the fields written and listed, bad values refused with nothing kept, bad flags refused.

## Decisions pending (for the owner)
- None.

Not seen in a client: a tool, no player text.
