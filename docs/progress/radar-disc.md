## 2026-12-23: the HUD Link Mk II has a radar disc (`radar-disc`)
- The 3D scanner disc the owner picked for the Mk II (`docs/design/ui.md`, "HUD Link Mk II: navigation"; the page rows `n1215b-radar`, `-blips` and `-scale`): a plane turned with your view at the bottom right, a blip for each vessel and loose rock near you, on a stalk to its height, green, amber or red by its time to impact. It reaches farther the faster you go.
- Client only: no saves, networking or gameplay. `client/hud/RadarDisc`, a piece of the vessel's cluster, so the chat, the action bar, the hint cards and the marks keep clear of it as they do of the cluster. `ContactLayer` looks for the contacts once a tick for both.
- Left: pinned contacts outlined, once contacts can be pinned.
- Tests: `RadarDiscTest` (8), and the gate and piece lists.
- Seen to fail: 6 of 6 faults (ahead drawn down; a far contact off the rim; a range that flickers at its step; a coming hit drawn dim; a gap in the rim; no limit to its height).
- Client look: seen on 2026-12-23 at GUI scale 2, one vessel: ahead at the top of the disc, to the left at its left after a turn, over you on a stalk, red as it came at 10.7 b/s, behind you once it had passed, and no disc with nothing near. Not seen: a Helm's rows under it, a contact past the range, the longer ranges.
- Known issues: none.

## Decisions pending (for the owner)
- (n1223c-da-radar-disc) The disc sits on the bottom-right cluster, turns with your view rather than the vessel's nose, reaches 64, 128 or 256 blocks, and shows only while there is something on it. On the smallest screen a Helm's rows leave it no room, so it is not there.
