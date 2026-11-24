## The Ore Prospector says that the biggest rocks hold ores the small ones never do (2026-11-23, ore-needs-size)
**Asked by:** the owner's answer on the Running page, 2026-11-23, row `n1123l-ore-needs-size`: "Build it: the Ore Prospector's lines say the biggest rocks hold ores the small ones never do" (as recommended).

**Why:** gold lies only in Metallic and Silicate rocks 80 blocks wide or more, nickel and platinum in Metallic ones 60 wide or more, Void Alloy in rocks 200 wide or more, and nothing in play said so. A player could prospect small rocks for gold for ever; in the playtest the giant rock was found by a debug command.

**Built:** text only. The sentence "The biggest rocks hold ores the small ones never do." ends the Ore Prospector's three lines: its item tooltip (166 characters now, of the 170 a tooltip line may have), the Replicator's description, and the line its first fitting shows as the system comes online.

**Defaults taken alone:** all three lines carry it, not one: the row said "lines", and the three are read at different moments (in the Replicator before it is made, on the item, and as it is first fitted).

**Tests:** none new; `fastTest`'s lang checks (line lengths, the pseudo-language fit) run over the three lines.

Not seen in a client: a sentence added to three existing lines, each of which wraps (the tooltip since `tooltip-width`, the description and the online line in their boxes).

**Known issues:** none.

- Closes: n1123l-ore-needs-size
