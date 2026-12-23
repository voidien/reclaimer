package com.voidreclaimer.client.input;

import com.voidreclaimer.client.hud.HudGate;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/**
 * Where a key of the HUD Link Mk II means something: in the game, at a Helm or away from it, with a Link fitted that draws AR. Without one
 * the key is not there, so Ctrl+T is T with Ctrl held and opens the chat as ever. docs/design/ui.md, "Keys".
 */
public final class ArLinkKeyContext implements IKeyConflictContext {
    public static final ArLinkKeyContext INSTANCE = new ArLinkKeyContext();

    private ArLinkKeyContext() {}

    @Override
    public boolean isActive() {
        return KeyConflictContext.IN_GAME.isActive() && HudGate.drawsAr();
    }

    /** It can be active with every key but a screen's. */
    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return other != KeyConflictContext.GUI;
    }
}
