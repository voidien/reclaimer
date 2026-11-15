package com.voidreclaimer.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The action bar line vanilla keeps to itself, for {@code client/hud/ActionBarClearance}, which wraps it between the HUD beside it. */
@Mixin(Gui.class)
public interface GuiOverlayAccessor {
    @Accessor("overlayMessageString")
    Component void_reclaimer$overlayMessage();

    @Accessor("overlayMessageTime")
    int void_reclaimer$overlayTime();

    @Accessor("animateOverlayMessageColor")
    boolean void_reclaimer$overlayAnimated();
}
