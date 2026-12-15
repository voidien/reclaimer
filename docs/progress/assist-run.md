## CC: assist runs a program with a yes (2026-12-14, assist-run)
- The assist prototype, PR 4, its last (rows `n1214j-assist-*`): a seventh tool, `run_program`, runs a shell command on the computer once the player says yes (`Let the daemon run: dock (up to 10s)? (y/n)`), for at most the seconds the model gives (10 unless given, 1 to 60), and hands back how it ended (`ended`, `ended with an error`, `stopped after Ns`) and the lines the program left on the screen. The player watches it run on the screen as ever: each drawing call is also made on a hidden window of the same size, which starts blank, so only the program's own lines go back. A program stopped at its time ends there, though what it told a block to do goes on; Ctrl+T stops the program and assist. The persona says to state in one line what a run will do and to keep runs short.
- Tests: 4 more in `AssistProgramTest` (35 in all) on a stand-in screen, `parallel` and `shell.run`; `CCRealComputerGameTests.aRealComputerRunsAProgramForTheDaemonAndReadsBackWhatItPrinted` runs CC's own `echo` and a `sleep 30` stopped after a second on a real computer. 8 faults, all caught.
- The prototype is whole: chat, tools and runs. Nobody has run it against the real service (the owner's key only).
- Not seen in a client: with PR 2's and PR 3's look, in one batch.

## Decisions pending (for the owner)
- Decided alone (`n1214j-da-run-seconds`): a run gets 10 seconds unless the model asks for more, 60 at most, and then is stopped, its commands to blocks left standing.
- Decided alone (`n1214j-da-run-capture`): what the program left on the screen goes back (a screenful at most, read from a hidden copy), not every line it ever printed.
