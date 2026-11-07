## UI 4.2b: the Codex screen (2026-11-07)
- Plan step 4.2, the Codex, part b of three: the screen for 4.2a's pages. c is the Ponder and JEI links.
- **The Codex tab** takes the Logs tab's place in the one tab bar (`AiTabs.CODEX`, "Codex"). Its own row holds three chips:
  - **Journal:** the old Logs view (Objectives, logs, read hints), unchanged;
  - **Systems** (`client/screen/CodexView`): the open pages on the left (110 px, icon and title, a cut title whole in a tooltip), and on the right the chosen page: its icon and title in the accent colour, which stay put, then its text and a "Keys" heading over its keys, which scroll under them;
  - **Controls:** one table of keys. Movement comes first, the six movement keys under our own names ("Thrust up", not vanilla's "Jump"), then each open page's `keys` under its title. A key row shows the action dim on the left and the bound key on the right; an unbound key says "Not bound", dim.
- Every list scrolls by wheel and by its bar. **Change Keys** sits in the primary button's place on Controls and opens vanilla's Key Binds screen; Esc comes back to Controls. On the Codex tab, Collect output shows on the Journal only.
- The tab remembers its chip and the chosen page for the session. A log toast's key opens the Journal, and the Journal stays when the screen is laid out again (a resize, back from Change Keys).
- `itemAt` (JEI's look-up under the mouse) returns nothing on the Codex tab: before, it found queue and output items on the Logs tab, where neither is drawn.
- The toast line is now "Press %s to read it in the Codex." Player-facing config comments and the design docs say the Codex's Journal for the Logs tab (`ui.md`, `replicator-and-tools.md`, `relics.md`, `progression.md`).
- Tests: unit `CodexViewTest`: the list's rows fit the content box; the page keeps at least 170 px for its text, and the list, gap and page fill the box; the Journal is the first chip; the last chosen page stays chosen, else the first. That last test caught a crash before it shipped: `List.indexOf(null)` throws on an immutable list, which the first open of Systems would have hit, since nothing is chosen until the first click.
- Faults caught: the chosen page always the first; eleven list rows; the page's padding dropped from the width.
- In the client (vrtest, all twelve pages open): all three chips at GUI 1, 2 and 3; `gui` found no overlaps on Systems or Controls; Change Keys opens and Esc returns.
- **In-game checklist:** R, then the Codex tab: Journal shows the Objectives and logs; Systems lists the open pages, a click shows one, the wheel scrolls the list on the left and the text on the right; Controls lists Movement then each page's keys; Change Keys opens the key binds, Esc comes back; close and reopen: the same chip and page.

## Known issues
- `quick.sh scale N` leaves JEI's item list where it was at the old scale, so at scale 2 it draws over the screen until the screen is reopened. That's the test tool, not the game: a real scale change re-lays JEI out.

## Decisions pending (for the owner)
- **Three chips: Journal, Systems, Controls** (made without the owner). The Journal is the old Logs view, unchanged, and comes first, so a log toast's key still lands on what it announced.
- **Systems' layout** (made without the owner): the page list 110 px on the left, the page 188 px on the right, its header (icon and title) fixed while the text and keys scroll.
- **Controls: Movement first, under our own names** (made without the owner): "Thrust forward/back/left/right/up/down" for vanilla's movement keys, then each open page's keys under its title. A page with no keys isn't listed.
- **Change Keys opens vanilla's Key Binds screen** (made without the owner), from the primary button's place on Controls; there is no key editing inside the Codex.
- **Collect output hidden on Systems and Controls** (made without the owner): it belongs with the queue, which the Codex doesn't show.
- **Remembered for the session, not saved** (made without the owner): the chip and the chosen page last until the game closes.
- **Key rows' colours** (made without the owner): the action dim, the key in text white, headings in the accent colour.
