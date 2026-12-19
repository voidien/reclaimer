## Debug tools: pflyer-click, `scene portal_flyer`'s chat runs `/vrclient flyroll 30` on a click (2026-12-18, pflyer-click)

The owner's Build it on `n1218h-idea-pflyer-click` (the Running page, 2026-12-18): the scene's chat line carries a click-to-run `/vrclient flyroll 30`, so a portal crossing's client look can be scripted end to end.
- `PortalFlyerScene.chat(line)`: the `FLYROLL` in a line ("Roll your own view: /vrclient flyroll 30") becomes an aqua, underlined link whose click runs it; the rest of the line, and its text, are unchanged. `/void_reclaimer scene portal_flyer` sends its lines through it. A clicked command is a client one here: NeoForge's `ClientPacketListener.sendUnsignedCommand` (what a chat click calls) hands it to `ClientCommandHandler.runCommand` first (read with javap from the 21.1.265 jar).
- No hover text: `HoverEvent`'s actions load the item registries, which the unit test has not; the colour and underline match `scene orbit aboard`'s take-over link.
- Test: `PortalFlyerChatTest` (the link's text runs `/vrclient flyroll 30`, the line reads the same; a line without it has no click).
- Faults caught: 2 of 2 (`tools/light.sh tools/fault.py`): the click made a suggestion, and the command never found in the line.
- Docs: `docs/debug-commands.md`, the `portal_flyer` scene.
- Closes: n1218h-idea-pflyer-click
- Not seen in a client: the line's words are unchanged; only its style and click are new.
- Old wording: none.
- Left: nothing.

## Decisions pending (for the owner)
- (n1218h-da-pclick-run) The link runs the command on a click (not puts it in the chat box, as `scene orbit aboard`'s take-over link does), as the idea asked, and has no hover text, so its unit test needs no registries. Debug tool wording and behaviour, decided alone.
