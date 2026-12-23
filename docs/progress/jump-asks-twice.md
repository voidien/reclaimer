## 2026-12-22: A jump asks before it takes a station or breaks a joint (`jump-asks-twice`)
- The owner's "Just double maybe triple check before moving stations": a jump that would take a station along asks its pilot twice, so the place is chosen three times; and "Maybe being able to force the jump is an option": a vessel tied to a fixed block is refused once, the refusal says how, and choosing the place again within 10 seconds breaks the joint and jumps. A vessel with neither is asked nothing.
- `ship/jump/JumpAsk` (pure) keeps the question: same pilot, vessel, place, hulls, stations and joints, in time and no sooner than a double click; anything else starts over. Nothing is saved. Every other rule comes first, so a question is only put when the answer would start the jump.
- The spool keeps what was allowed (`Jumps.Allowed`): a station or joint that joins while it spools stops it (new refusal `station`). The joint breaks as the vessel jumps, not at the press: a cancelled or refused spool breaks nothing. Nothing is lost: a rope drops its coupling, a docking connector only lets go, the others drop as items.
- The jump list shows it on the row ("tied: choose twice", "a station goes too", then "choose again"), with the price in its tooltip, and comes back after each question.
- A computer: `jump(name [, options])` and `canJump` take `station = true` and `force = true`; without them such a jump is refused.
- Config `jump.confirmTicks` (200).
- Tests: `JumpAskTest`, `JumpRulesTest`, `JumpAskGameTests` (four).
- Client look: the jump list with its asking rows ("tied: choose twice", "station too: choose again"): both fit and read well. Not seen in a client: the joint breaking at a real jump.
- Left: a joint tied to a hull that is not loaded can't be broken from here (known issue `jump-tied-by-lost-rope-end` stays).

Decisions pending (for the owner):
- (n1222k-q-jump-ask-ticks) **How long a second choice counts.** Default taken: 10 seconds, config `jump.confirmTicks`.
- (n1222k-q-jump-own-station) **A station that jumps itself.** Default taken: asked about twice too, as a station taken along is.
- (n1222k-q-jump-cc-options) **A computer's say.** Default taken: `jump(name, {station = true, force = true})`; without them it is refused `station` or `tied`.
- (n1222k-q-jump-break-when) **When the joint breaks.** Default taken: as the vessel jumps, so a cancel costs nothing.
