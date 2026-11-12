## Debug: `/vrphoto tooltip [item]` prints a tooltip as text (i132)

- **The command.** `/vrphoto tooltip` prints the tooltip of what the main hand holds; `/vrphoto tooltip <item>` that of any
  item written as `/give` takes it, components in brackets included. The lines are the ones the game would draw (other
  mods' lines, and the advanced ones when F3+H is on), numbered, in chat and in the log under `[tooltip]`; a blank line
  reads "(blank)" and a coloured line ends with its colour. An empty hand says "Nothing in the main hand". It does not
  enter photo mode. In the headless client: `tools/client-test/quick.sh cmd "/vrphoto tooltip"`, then grep the log.
- `client/debug/TooltipText` is the pure formatter (`TooltipTextTest`); `client/camera/PhotoScript` holds the command, with
  the other client debug commands. `docs/debug-commands.md` lists it (`DebugCommandsListedTest` failed until it did).
- **Seen in the headless client:** an empty hand, a held compass, `minecraft:diamond_sword` (six lines, the blank one and
  the colours said) and a stick with a custom name in brackets.

## Decisions pending (for the owner)

- **Where the tooltip command lives (i132):** the idea said "such as `/vrclient tooltip`"; there is no `/vrclient`, and
  every client debug command is under `/vrphoto`. Default taken: `/vrphoto tooltip [item]`, main hand only (no offhand
  or slot argument). Say if you want a separate `/vrclient` root for client commands that are not about photos.
