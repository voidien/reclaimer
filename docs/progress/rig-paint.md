## 2026-12-22: Paint for bodies drawn as one model (`rig-paint`)
- The new bodies' step 2, on `rig-looks`. A rig may name a `paint` layer: a texture beside its own, of the same size and layout, clear where nothing is painted and neutral grey where paint shows.
- **What it uses:** the colour the Body tab's Colour row already sets and the save already keeps (`Cosmetics.tint`, `body-tint`; white is unpainted). No new saved field, and nothing sent that was not sent before, so another player's body and an empty shell show theirs too. Casing, accent and the sections' own paint stay saved and still show on composed bodies.
- **How it is drawn:** the layer in the chosen colour is laid over the texture once, and the body is drawn with that texture in one pass, so it costs a frame nothing and needs no render type of its own: nothing for Sodium, ModernFix, FerriteCore or ImmediatelyFast to trip on. 64 painted skins are kept at most, the one seen longest ago making room.
- A rig with no layer keeps the wash over the whole model it has had since 2026-11-01, and one whose layer file is missing falls back to it, with a warning. So the Colour row always changes something that is seen; the casing chip and the sections' paint show only on a body with sections.
- No rig names a layer yet: `drone-swap` brings the first two.
- Tests: `BodyPaintTest` (the laying over, another size, the skins kept), `BodyRigsTest` (a colour goes one way only, a missing layer), `BodyRigSpecTest`. Each seen to fail: ten faults, all caught.
- Not seen in a client: no rig names a layer yet; `drone-swap`, on top of this, is looked at.
- Known: with more than 64 differently painted bodies in sight at once their textures would be made again every frame.
