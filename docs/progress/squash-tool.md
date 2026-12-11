## Tests, CI & debug tools: tools/squash.sh squashes a branch without staging main's reverts (2026-12-11, squash-tool)

- The owner's Build it to `n1211w-idea-squash-tool`: `tools/squash.sh "message"` squashes a branch's own commits onto its merge base with `origin/main` (`SQUASH_ONTO` overrides), so main's later work never enters the staged diff, and refuses, with nothing changed, when that diff touches a file none of the branch's own commits (merges left out) changed, or when the work tree has changes. A builder's `git reset --soft origin/main` once staged reverts of 20 files after main moved, caught only by the diff stat. The builder agent's rules now name it.
- Tests: `tools/test_squash.py` (4, a throwaway repo), run by `tools/verify.sh` when the tool changes and by the "Tool tests" step of the GitHub workflow. Seen to fail: 3 of 3 faults caught (squash onto `origin/main` itself, the refusal removed, the clean-tree check removed).
- Known issues: none. Not seen in a client: a tool.

## Decisions pending (for the owner)
- None.
