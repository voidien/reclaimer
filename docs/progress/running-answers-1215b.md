## Docs: the Running page's 36 answered rows trimmed (2026-12-15, running-answers-1215b)
- The owner answered all 36 open rows of the Running page as recommended (the display-hud2d, ar-render and display-putall rows, and the stretch's 15 ideas, all Later). They are trimmed to `docs/history/running-decisions-answered.md`.
- Not seen in a client: docs only.

## Ideas for the owner
- (n1215l-idea-checks-light-first) **`tools/heavy.sh --checks` runs compile and fastTest in the light lane first.** A branch waited behind three ships in the heavy queue before its compile and fastTest ran; running those two in the light lane first, and queueing only the faults and verify, would show a compile error about 20 minutes sooner and keep no place in the queue (the display-hud-retire builder's idea). Why later: a tool change; saves queue time when ships stack up. (section: cc)
- (n1215l-idea-ci-wait-helper) **A GameTest wait for what the client was last sent.** A real-computer HUD test went red on main because it read the panel the client was sent a tick before the program's last put arrived (realhud-wait); a `TestPlayers` wait that holds until the last payload of a type matches would make that race hard to write again. Why later: a test helper; fewer timing flakes in CC GameTests. (section: cc)
