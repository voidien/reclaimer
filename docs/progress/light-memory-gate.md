## 2026-12-23: A light job waits for memory beside a heavy one (`light-memory-gate`)
- At 02:30 a landing, a full check and the unit tests ran at once beside a local language model of the owner's. The machine ran out of memory, and the session ended with them. `tools/heavy.sh` looks at the free memory before it starts a second job; `tools/light.sh` did not.
- `tools/light.sh` now waits until 5 GB are available (`VR_LIGHT_MEM_GB`) while a heavy job holds either slot. With no heavy job it goes at once, as nothing would give the memory back.
- Tests: `tools/test_light.sh` (both slots, and no heavy job).
- 3 of 3 faults caught.
- Not seen in a client: a tool.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-da-light-memory: a light job waits for 5 GB beside a heavy one. Decided alone (a tool).
