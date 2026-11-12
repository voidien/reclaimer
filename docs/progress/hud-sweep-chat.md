## Tools: the HUD sweep can keep the chat fresh (i157, 2026-11-12)

- **What:** `tools/client-test/quick.sh hud NAME [STATE] chat` clears the chat (F3+D) and says three lines before each size's shot, so all eight sizes on the sheet show where the chat sits. Without the word nothing changes. Tools and docs only.
- **Seen in the client:** `quick.sh hud chatcheck calm chat`: each of the eight frames shows the same three lines above the hotbar's left end.

## Ideas for the owner

- The first sheet with chat shows that at the smallest GUI (640x480 at 2) three chat lines sit right over the boots readout and reach the far-left signal markers' height; a full chat (ten lines) covers the markers on the left half. Worth a look when the HUD is next tuned: the chat could be narrowed there, or the markers drawn over it.

## Docs: closing Ponder in the test client (i076, 2026-11-12)

- `quick.sh ponder` already closes its scene with Escape; the `client-test` skill now says to use `key Escape` and not `key e` by hand, since E closes Ponder and opens the inventory in one press. Nothing in the tool changed for this, so i076 is off the list.
