package com.voidreclaimer.marks.display;

import com.voidreclaimer.api.display.DisplayComputer;

/**
 * A display that can say whether it still keeps a computer's layer. A display lets layers go on its own: the world as the HUD Link Mk II
 * leaves the core or the player leaves the game, a projector or a screen as it comes off the computer's side. {@link DisplayMirrors} asks
 * before it trusts its own copy of a layer. The built-in displays are all one; it is no part of the API, so an addon's display is taken to
 * keep every layer it took.
 */
public interface LayerHolder {
    /**
     * Whether the display {@code name} still keeps {@code computer}'s layer {@code layer}. Yes too while the computer does not reach the
     * display: it can't be told then, and the change that asked is refused for that. Server thread.
     */
    boolean holds(DisplayComputer computer, String name, String layer);
}
