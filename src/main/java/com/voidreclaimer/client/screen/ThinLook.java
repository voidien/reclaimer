package com.voidreclaimer.client.screen;

/**
 * Kit 3's controls (the UI redo, step 4, docs/design/ui.md, "Redo (2026-12)"): what a thin button, tab or chip looks like in each state,
 * drawn with fills rather than a picture, so a fill's alpha follows the screen opacity and no shader colour is set. Plain values, no game
 * classes, so unit tests check every state reads.
 *
 * @param fill the face's colour (RGB; the screen opacity gives its alpha)
 * @param edge the 1 px edge's colour (ARGB, solid)
 * @param text the label's colour (ARGB, solid)
 */
public record ThinLook(int fill, int edge, int text) {
    /** At rest: a raised face in an andesite edge, white text. */
    public static final ThinLook REST = new ThinLook(Kit.ROW, Kit.ANDESITE, Kit.TEXT);
    /** Under the mouse or the keyboard's focus: the edge lights cyan. */
    public static final ThinLook LIT = new ThinLook(Kit.ROW, Kit.CYAN, Kit.TEXT);
    /** Chosen (the open tab, the picked chip): a deep cyan face in a cyan edge. */
    public static final ThinLook CHOSEN = new ThinLook(Kit.CYAN_DIM, Kit.CYAN, Kit.TEXT);
    /** Can't be pressed now: sunk into the ground, a dark edge, dim text. */
    public static final ThinLook INACTIVE = new ThinLook(Kit.HUD_GROUND, Kit.OUTLINE, Kit.DIM);
    /** A text box: a well like a pane; {@link #TYPING} while it has the focus. */
    public static final ThinLook TEXT_BOX = new ThinLook(Kit.HUD_GROUND, Kit.ANDESITE, Kit.TEXT);
    public static final ThinLook TYPING = new ThinLook(Kit.HUD_GROUND, Kit.CYAN, Kit.TEXT);

    /** A button's look: inactive first, then chosen, then lit. */
    public static ThinLook of(boolean active, boolean chosen, boolean lit) {
        return !active ? INACTIVE : chosen ? CHOSEN : lit ? LIT : REST;
    }
}
