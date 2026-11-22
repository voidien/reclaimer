## The Body tab says which socket to fit first (2026-11-21, `queue-parent-first`)
Found in the first-hour pass, part 7 (the owner's briefing of 2026-11-21: the first hour in a client, small fixes as small PRs). On a fresh Mech of torso, head and pelvis, the empty left foot said "Install section: Nothing matching in your inventory." and offered "Queue in the Replicator: [Mech Foot]", though a foot can't go in while its shin and thigh are empty (`BodyRules.Check.NO_PARENT`), and nothing said so.
- **The line:** an empty socket that hangs from an empty one now says, in the caution colour under its heading, which to fit first: of the empty sockets above it, the one nearest the core whose own parent is there, "Fit the left thigh first: this hangs on it." (`body.void_reclaimer.parent_first`, the socket's name in lower case). The queue offers stay, so a player can still queue the foot ahead.
- **The rule:** `BodyRules.firstEmptyParent(chassis, socket, filled)`, pure, the same reading of a parent as the install check's (a parent that is the core socket, or one the layout doesn't have, counts as there).
- `docs/design/body.md`, the sockets line, says so.

Tests: `FirstEmptyParentTest` (unit, new): the empty parent nearest the core comes first; nothing when the parent is there, is the core socket or is not in the layout.

Client look: (2026-11-21, w19, world vrmech1: a Mech of torso, head and pelvis, 1280 x 720) the Body tab, the empty left foot: under "Install section:", in amber, "Fit the left thigh first: this hangs on it.", then "Nothing matching in your inventory." and the queue offer; the empty left thigh, whose pelvis is there, shows no such line.
