package com.voidreclaimer.mixin;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.MilestoneTabStart;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Opens the milestone tab at its start ({@link MilestoneTabStart}) instead of the middle of its tree. Vanilla scrolls a tab once, the
 * first time it is drawn, while {@code centered} is false; this sets the scroll first and marks it done, for our tabs only. No event
 * reaches a tab's scroll.
 */
@Mixin(AdvancementTab.class)
abstract class AdvancementTabStartMixin {
    @Shadow
    @Final
    private AdvancementNode rootNode;
    @Shadow
    @Final
    private AdvancementWidget root;
    @Shadow
    private double scrollX;
    @Shadow
    private double scrollY;
    @Shadow
    private int minX;
    @Shadow
    private int maxX;
    @Shadow
    private int minY;
    @Shadow
    private int maxY;
    @Shadow
    private boolean centered;

    @Inject(method = "drawContents", at = @At("HEAD"))
    private void void_reclaimer$openAtStart(GuiGraphics graphics, int x, int y, CallbackInfo ci) {
        if (centered || !VoidReclaimer.MOD_ID.equals(rootNode.holder().id().getNamespace())) {
            return;
        }
        scrollX = MilestoneTabStart.scrollX(root.getX(), minX, maxX);
        scrollY = MilestoneTabStart.scrollY(root.getY(), minY, maxY);
        centered = true;
    }
}
