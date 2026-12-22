## 2026-12-22: The Retro Diffusion tool asks for icons and machine blocks the way the trials showed works (`rd-tool-looks`)
- The words half of the audit of our RD tools (after `rd-tool-faults` and `rd-tool-pictures`), built on the owner's three paid trials. No art is generated or promoted here.
- **Icons** go to RD's Craft item style, 4 takes, with three of our own dark-outlined icons to look at and a palette of our icons' colours: 9 to 15 colours came back in the trial, against 57 to 130 without the palette. A prompt that names a colour such as violet gets our icons' shades of it too.
- **Machine blocks** go to RD's Craft block style, which draws all six faces in one job. The new net cutter cuts RD's flat 64x64 net into six 16x16 faces, turned as RD's block file says, and brings the whole block to at most 12 colours of our block palette. Tried on the four real nets of the third trial.
- **Tiles** never go to RD's Craft tile style: the tool gives the reason if it is asked for.
- **A prompt check** leaves out, by name, a row whose prompt says "transparent", "pixel art", "vein", "flecks" or the mod's name, before anything is sent (`--any-words` sends it anyway). It flags 36 of the 394 image rows; their prompts are not rewritten here.
- **Each take is reported on:** its colours, the sides where an icon has no margin, and a broken outline. No take is deleted or changed for it.
- The settings are in `docs/art/looks.json`, where a row can name its own style or references, which wins over everything. Ten textures that are no whole block (cracks, crystals, the iris blade, the portal, the helm's particle) keep RD Plus there.
- Tests: nine new ones in `tools/art/test_rd_generate.py`, against its fake server, which now sends a block's net and file.
- Seen to fail: 32 breaks by hand, one at a time, each caught by a test (the reference choice, the palette, the net's places and turns, the 12 colours, the word check, the report, the row settings, the restyle).
- Left: the 36 flagged prompts, and prompts that describe one face where a block job draws the whole block.
- Known issues: none. What RD sends for these defaults through this tool is unverified: no paid job was run.
- Not seen in a client: tools only.

## Decisions pending (for the owner)
- (n1222r-da-rd-looks-defaults) The RD tool now uses the trials' recipe for icons and machine blocks unless a row or `--image-tier` says otherwise, drops the shared style words from those prompts, and brings a block to 12 colours of the style guide's block palette. Undo: `--image-tier plus`, or change `docs/art/looks.json`.
- (n1222r-da-rd-looks-skip) A prompt with a refused word is left out and named while the other rows go on, instead of stopping the whole run.

## Ideas for the owner
- (n1222r-rd-one-job-a-block) **Let one block job fill all of a block's rows** (its side, top and back): today each face row buys the whole block again, 102 jobs at $0.20, and the faces of two jobs do not match. One prompt a block would save about half that money and make the faces belong together.
