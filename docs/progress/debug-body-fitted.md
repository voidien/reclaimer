## 2026-12-23: `body fitted` lists what is on a body (`debug-body-fitted`)

- `/void_reclaimer body fitted <player>` says what each socket holds and what is on each mount, the empty ones too, by the socket, kind and index `body fit` takes. A client look used to fit parts and take the picture without knowing that a fit was refused (seven of eight in `module-idles`' first look).
- Read-only: no saves, networking or gameplay.
- Tests: `BodyGameTests` (the test of `body fit`'s two forms reads every mount back through it).
- Seen to fail: 2 of 2 faults (a filled mount said to be empty; a mount after the first of its kind not said right), through the GameTest `theFitCommandPutsAModuleInANamedMount`.
- Not seen in a client: a command's chat only.
- Known issues: none.
- Row: `n1223d-idea-body-fitted`.
