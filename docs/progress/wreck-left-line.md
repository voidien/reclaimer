## Remote control: wreck-left-line, a wreck says which items wait for a mod (2026-12-21, wreck-left-line)

- Salvaging a wreck leaves items from a mod that isn't loaded, so they are there when it comes back. The line counted them with those that did not fit ("Salvaged 2 stacks; 1 more will not fit"), so a player made room and nothing changed. It now says "Salvaged 2 stacks; left, as their mod isn't loaded: 1", or both counts when some did not fit too (`link/Wrecks.leftLine`).
- Tests: `aWreckKeepsAGoneModsParts` reads the line with room to spare and with none. Faults: `playthrough-1220/faults/wreck-left-line.txt` (2).
- Known issues: none.
- Client look: a wreck holding two sticks and an item of a gone mod, salvaged with room to spare (2026-12-21): "Salvaged 1 stack; left, as their mod isn't loaded: 1".
