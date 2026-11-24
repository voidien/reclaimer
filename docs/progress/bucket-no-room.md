## A bucket that does not fit a Spout or tank says why (2026-11-23, bucket-no-room)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123l-bucket-no-room`: "Build it: a line on the action bar when the bucket does not fit, with the amounts" (as recommended).

**Why:** a bucket moves whole or not at all, so on a Spout a pump had left at 140 mB a Coolant bucket did nothing, and nothing said why (`playtest-truss2`, the seventh leg). The rule is right, since the click ends at the machine and the bucket is never poured out beside it; only the words were missing.

**Built:** `machine/HandFeeding`. When a fluid container's click on a block of `#void_reclaimer:filled_by_click` moves nothing, the action bar says why:
- a full container the tank has no room for: "No room for a whole bucket: 140 of 1,000 mB" (what the tank holds, of what it can);
- a full container on a tank that holds another fluid: "It holds Water: another fluid cannot go in";
- an empty container on a tank with some fluid and less than the container takes: "Less than a whole bucket to take: 140 of 1,000 mB".
An empty container on an empty tank says nothing, and a click that moves fluid says nothing.

**Defaults taken alone (on the Running page, `n1123o-bucket-lines`):**
- The second and third lines, which the row did not ask for. They are the same silent click: without the second, a Lava bucket on a Spout of water would have read "No room", which is not the reason.
- Amounts with their thousands set apart ("1,000"), as the row wrote them; other lines of ours write "1000".

**Tests:** `HandFeedingGameTests.aBucketThatDoesNotFitSaysWhy` (a real Spout at 140 mB: the three lines with their numbers on the action bar, the bucket and the tank untouched each time; nothing said on an empty Spout or when a bucket fills); `HandFeedingWhyTest` (the rule, and the amounts).

Not seen in a client: the lines go out through the same action bar call as the mod's 76 other messages, and the GameTest reads the packet with its words and numbers.

Seen to fail: five faults, five caught (the other-fluid line dropped: a Lava bucket on water said "No room"; `<` to `<=`: a bucket that fits exactly had something to say; the line not sent: "said []"; the line sent to chat, not the action bar; an empty bucket on an empty tank had something to say). The test's first run failed for a reason of its own: an action bar line goes out as a system chat packet with its overlay flag set, not as an action bar packet, and the test now reads that.

**Known issues:** none. The known-issues line on the silent bucket is deleted, and the line `arrival-engage-line` owed (the red "FALLING" line half under the chat as a Mech arrives) rides along here.

- Closes: n1123l-bucket-no-room
