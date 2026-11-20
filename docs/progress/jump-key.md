## Jump drive PR 5d: the jump list from the Helm (2026-11-20)

Build order step 8, the jump drive (the Jump Drive page, row `n1119l-jump-picker`, answered: "a list with distance, cost and safety, at the drive and the Helm"). The last PR of the jump drive's plan, after "Mark here" (5c).

- `client/input/ModKeyMappings.JUMP_LIST`: a key in the Helm's context (`SeatKeyContext.HELM`, so it acts only while seated at a Helm with no screen open) that asks for the jump list (`AskJumpListPayload` with no drive), read from the vessel the pilot sits in; the list opens on the server's answer, as from a drive. Its default is the grave key, the Module Wheel's away from a Helm: the two contexts never act together, as Q and E roll the body or the ship (`KeyDefaultsTest` agrees).
- Lang: `key.void_reclaimer.jump_list`, "Jump list (at a Helm)".
- Docs: `docs/design/ui.md` (the jump list), `docs/design/ships-and-stations.md` (the plan: 5d built, the plan done).

Seen to fail: 2 of 2 faults on the key's default caught by `KeyDefaultsTest.noDefaultKeySharesAKeyUnlessTheShareIsKnown` (green in the fastTest just before): J at the Helm, the Relic Scanner's everywhere, and the grave key in the body's context ("jump_list + module_wheel").

Client look: (2026-11-20, one session with 5b, 5c and Jade merged in, `look-jump`) the grave key at the Helm opened the list, read from the vessel the pilot sat in; a choice there (Start, 600 blocks, 19,800 FE) spooled for 10 s and jumped, and the pilot arrived near Start still seated at the Helm.

## Decisions pending (for the owner)
- (n1120z-jump-key) **The Helm's jump list key.** Default taken: the grave key at the Helm, which away from a Helm is the Module Wheel's (held there; at a Helm it does nothing else). Options: unbound until you pick one, as the far screens key was (`n1117b-far-key`); or another key free at the Helm, such as J (but J is the Relic Scanner's everywhere).
