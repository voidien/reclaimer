## The release pocket probe is not kept (2026-11-24, `probe-not-kept`)
A correction to `release-pocket-probe` (f08b80e30): its known-issues line and note said the throwaway GameTest "lives on the T14's local branch `ki-held-release-pocket`". It does not: the probe's code was dropped when its worktree changed branch, and the branch holds nothing. Both texts now say it is not kept. The findings stand as written; the probe is rebuilt from the line's own description (a Mech at scale 1.2, held in the world's frame, a straight shaft along its up, `Holds.release`, two seconds of `BodyHarm.relieve`, forty `Entity.move` steps of a quarter block).

Seen to fail: not a test.

Not seen in a client: docs only.
