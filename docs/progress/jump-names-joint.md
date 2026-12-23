## 2026-12-23: a refused jump names the joint (`jump-names-joint`)
- The approved idea `n1222z-idea-jump-names-joint`: "a bearing, rope, spring, connector or sticker ties this vessel to something that can't come along" left you to look for it. The question that offers to break a joint named it already (`jump-asks-twice`); a plain refusal, and a spool stopped by a joint, did not.
- Both read "Jump refused: the Spring aboard ties this vessel to something that can't come along" now, with the block's own name. A joint that can't be broken from here comes first, as choosing the place again does not help with it (`JoinedHulls.tiedAt`). The old line stays for a vessel that is gone.
- Decided alone: the wording. Computers read `tied`, as before.
- Tests: `JumpAskGameTests.everyJointTiedToTheWorldLetsGoAndLosesNoItem` reads the refusal of a spring to a hull that is not loaded, and of a rule with no joint.
- Seen to fail: 2 of 2 faults (the old line for every joint; the joint named for another refusal).
- Not seen in a client: one line over the hotbar, as the other refusals.
- Known issues: none new.
- Closes: n1222z-idea-jump-names-joint
