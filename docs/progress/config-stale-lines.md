## The config known-issues line is two lines, one for each known issue its note listed (2026-11-23, `config-stale-lines`)
A follow-up to `config-stale-fill`: its note listed two known issues and `docs/known-issues.md` had one line for both, which `progress_fold.py --check` warned of ("lists 2 known issue(s), and docs/known-issues.md has 1 line(s)"). The line about the hand-edited snapshot stays with the stale-config line; the boolean and string options, `crash.wearsFirst` among them, get a line of their own. Docs only.

Not seen in a client: docs only, no game code.
