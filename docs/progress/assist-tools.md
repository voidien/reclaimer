## CC: assist's tools (2026-12-14, assist-tools)
- The assist prototype, PR 3 (rows `n1214j-assist-*`): the daemon looks for itself, with six tools offered in every request (before the system prompt, so in the cached prefix): `list_peripherals` (each side or modem name and its types), `read_docs` (one page of `help vr/`, by a topic of letters, digits and dashes only), `list_files`, `read_file` (cut at 12,000 characters, saying where), `write_file` (asks the player first when the file is there already or is a startup file; a no is an error the model reads) and `check` (compiles a file without running it, or gives the error with its line). It runs nothing ("tell the player the command to type"). `.settings`, which holds the key, and `/.assist` are out of every tool's reach and left out of `list_files`.
- A turn runs up to 8 tool rounds, each shown as a grey log line (`> read_file startup.lua`), and is kept only once it ends; a failed request drops it whole (a kept tool call with no result would be refused), though a file already written stays. After 8 rounds the turn is kept with its results, and the player's next words join that last message. One line of token counts for the whole turn; a request past 100K tokens says it costs more and that `assist new` starts over.
- CC's JSON writer refuses a table met twice in one request: each schema gets its own tables.
- Tests: 12 more in `AssistProgramTest` (31 in all): a tool round trip and what is kept, the tools offered, a failed round, the 8-round cap and the joined message, write_file's asks, the private paths, check, read_docs, read_file's cut, an unknown tool, the 100K line. 18 faults, all caught.
- Nobody has run it against the real service (the owner's key only).
- Not seen in a client: with PR 2's look, in one batch.

## Decisions pending (for the owner)
- Decided alone (`n1214j-da-tools-ask`): `write_file` asks only before replacing a file or writing a startup file; a new file is written at once and shown as a log line.
- Decided alone (`n1214j-da-tools-private`): `.settings` and `/.assist` are out of the tools' reach, read and write.
- Decided alone (`n1214j-da-tools-limits`): 8 tool rounds a turn, 12,000 characters a file read.
- Decided alone (`n1214j-da-tools-long`): past 100K tokens a request the player is told it costs more, and nothing is trimmed: cutting old tool results out of the conversation would change what the model's kept thinking was written against.
