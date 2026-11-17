## `debug issued <player>`: a player's issued starter parts, counted (p1116-debug-batch)
- `/void_reclaimer debug issued [player]` (`IssuedParts.countLines`): the starter issue the player is on and whether they are in the main body or a shell, then the issued parts in the body they are in (sections, modules and waiting parts) and in their inventory, each count split into this issue's and another's. To test the starter-parts rule without reading stacks by hand (the T14's review, 2026-11-07; one of the batch the owner kept on 2026-11-16).
- Test: `MainWreckGameTests.theDebugIssuedCountsABodysAndAnInventorysIssuedParts` (a new starter body reads all its parts as this issue's; an inventory of one part of this issue, one of the issue before and a made one reads two issued, one of each). Seen to fail with this issue's parts counted as another's and with the modules left out of the body's count (`tools/fault.py`).
- Not seen in a client: chat lines of a debug command, read whole by the GameTest; in the stretch's batch client look.
- Closes the Ideas entry "Count issued parts (2026-11-07, from the T14's review)".

## Ideas for the owner
- None new.
