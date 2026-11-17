## `body fit <player> <module> <socket> <index>`: a module into a named mount (p1116-debug-batch)
- `body fit` takes a socket and an index after the module: the module goes in that mount only (of its own kind), by the Body tab's rules, replacing what is there; a mount the body has not got says "no <kind> mount <index> on <socket>". The plain form still takes the first mount that takes the module. So a Signal Mapper and a Storm Scanner can be on the test Mech together (the 2026-11-11 idea, one of the batch the owner kept on 2026-11-16). A test helper that changes only a body the command names, as the plain form does.
- Test: `BodyGameTests.theFitCommandPutsAModuleInANamedMount` (a preset with two sensor mounts: the plain form fits the Mapper, the named form puts the Scanner on the other mount beside it, a mount the body has not got changes nothing). Seen to fail with the socket and index ignored (`tools/fault.py`).
- Not seen in a client: a command's effect, read by the GameTest; in the stretch's batch client look.

## Ideas for the owner
- None new.
