## A hint card in the first dust cloud says that flying gathers (2026-11-23, cloud-hint)
**Asked by:** nobody: found in the replay of the first hours (the stretch of 2026-11-23, order item 2), built alone under the briefing's latitude for hints. On the Running page as `n1123p-cloud-hint`.

**Why:** dust comes in by density times (a trickle plus a scoop for each block flown), so a body flying through a cloud gathers many times what a parked one does. Only the Codex's Dust page said so ("faster while I fly through it"). In the replay a Drone parked 34 blocks from a Carbon core, at 70% density, gained 4.4 dust a minute; the twelve seconds of flight in had given 6.5. A new player who parks in the core for the 200 dust of Expansion would sit there for three quarters of an hour and think the game slow.

**Built:** a twelfth one-time hint, `in_cloud`. Title "Dust around me"; text "My reserve fills on its own in a cloud, and far faster while I fly through it. The denser the dust, the more each block flown gives." It comes the first time the middle of the body is inside a dust cloud (where the dust gain itself asks), at order 15: after the Dust Sensor's card, which the same minutes bring, and before the tool's. Like every hint it is then kept in the Codex's Journal. A save already past its first cloud shows it once, the next time it is in one.

**Extension points:** the hint condition `void_reclaimer:in_cloud`, in `docs/design/extension-points.md`.

**Tests:** `HintGameTests.theFirstCloudSaysThatFlyingGathers` (open space brings nothing; the middle of the nearest cloud brings the card and it is remembered).

Seen to fail: four faults, four caught. The condition true everywhere and the condition turned round: "open space brought Showing[id=void_reclaimer:in_cloud, endsAt=425]". The generated hint's `when` set to `low_power`: "a cloud did not bring the hint: Showing[id=null, endsAt=0]". The built-in hint given another condition in `BuiltinHints`: datagen wrote a different `hint/in_cloud.json` ("1 files differ in src/generated").

Client look: seen (the branch's worktree, a copy of the replay's world `vrfirst6`, whose Drone sits in a Silicate cloud and had never seen the card, before the merge): four seconds after the world opened the card "Dust around me" stood beside the crosshair with its four lines whole, clear of the dust meter, the objective and the hotbar.

**Known issues:** none.

