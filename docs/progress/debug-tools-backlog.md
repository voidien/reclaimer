## Docs: a ranked backlog of the approved debug tools, kept for later debug-tool stretches (2026-12-02)
- **What:** `docs/debug-tools-backlog.md`, made from a read-only review of every open line of `docs/approved-ideas.md` (three finders and a selector, 123 candidates): the 12 being built on 2026-12-02 (each by branch), the selector's 18 next in order, the other 83 by size and risk (what each does, the task it speeds, its size, risk, what it touches and its approval line), and what the review found already built or left out, with why. The owner asked to keep it: "keep the list that's made from this for future debug tool stretches".
- **Kept current:** a PR that builds an entry names its id in its note's `Closes:` line and deletes its line there; a new approved tool idea joins "The rest"; a debug-tool stretch starts from "Next". The lookup (`tools/debug_lookup.py`, landing beside this) searches it and names a planned tool as "not built yet".
- **Pointer:** the top of `docs/approved-ideas.md` names it.
- **Struck as already there** in `docs/approved-ideas.md` (the review's finding, checked against the code): `n1201d-heavy-queue-flag` (`heavy.sh --queue`), `n1201d-tickcost-client-thread` (`/vrclient framecost`'s client rows), `n1202e-seat-readout-end` (`link status`), `n1130y-unreadable-no-room` (`debug unreadable`).
- Tests: none (docs only).
- Not seen in a client: docs only.

## Decisions pending (for the owner)
- (n1202j-da-backlog-shape) **Decided alone (docs layout): the backlog is one file in `docs/`, ranked as "Being built", "Next", "The rest" (by risk, then size), "Already built" and "Left out", each entry in the `- (id) **title.**` shape of `docs/approved-ideas.md`, so the lookup and the fold read it as they read that file.** A memory note points future sessions to it too.
