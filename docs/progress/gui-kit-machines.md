## GUI kit on the Probe Launcher and the Monolith
- Both screens draw the kit's frame, kit buttons and kit slots. A locked slot on the Monolith is a kit slot under a dark veil. The Monolith's "Raise the Shield" button sits beside the panel, now past the frame.
- `Kit.Framed` is how a container screen in the kit says where its frame ends: one generic JEI handler (`VoidReclaimerJeiPlugin`) reads it for every container screen, the inventory included, so JEI keeps clear of the whole frame.
- Checked in the client: the Probe Launcher screen (frame, kit slots, kit buttons, JEI clear of the frame). The Monolith screen was not opened in the client: it needs a raised Monolith on Earth. It is the same pattern as the Probe screen.
