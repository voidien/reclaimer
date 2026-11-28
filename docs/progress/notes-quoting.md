## notes-quoting: a note's text is written so the shell cannot run it (2026-11-28)

The owner's rule of 2026-11-28, after a slip that day: a note was written through an unquoted heredoc (`python3 - <<EOF`), so the shell ran each backticked name in it as a command, `tools/ship.sh` among them (it printed its usage and did nothing).

- `docs/progress/README.md`: notes, the words of a commit or a merge, page rows and messages to the other machine are written with the Write tool or by a heredoc with a quoted delimiter (`<<'EOF'`), never inside double quotes or an unquoted heredoc; a value the text needs goes in as an argument; short arguments such as `tools/ship.sh`'s subject and title go in single quotes. The owner placed the rule in the doc that covers notes, not `CLAUDE.md`, which has under 800 characters of room.
- Docs only. Whether the guard itself catches a refused command hidden in backticks or `$(...)` is checked in its own change.

Known issues: none.
