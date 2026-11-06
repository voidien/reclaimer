## Fix: Separate and Relic Scan were both on J
- **Found** going over the repository (the owner's ask of 2026-11-06). Both key mappings defaulted to J, so a Titan pilot pinging for wrecks also came apart. The owner's answer of 2026-11-06: Separate moves to a free key; Relic Scan keeps J.
- **Fix:** Separate defaults to Y, which nothing in the dev pack binds (vanilla, Create, JEI, TFMG and ours, read from the dev client's `options.txt`; JEI has Ctrl+O, TFMG I). A player who had already bound it keeps their own key.
- **Client check (2026-11-06, headless client, Separate reset to its default):** as a Titan, J did nothing to the body and Y separated it ("Separated. The drive half holds here until it is linked.").
