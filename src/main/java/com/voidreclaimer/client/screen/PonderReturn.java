package com.voidreclaimer.client.screen;

import com.voidreclaimer.VoidReclaimer;
import net.createmod.catnip.gui.NavigatableSimiScreen;
import net.createmod.catnip.gui.ScreenOpener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Esc in a Ponder scene opened from the Codex goes back to the Codex, where it would close every screen (the owner's answer of
 * 2026-11-07; docs/design/ui.md, "The Codex"). The Codex opens Ponder through Ponder's own screen history ({@link ScreenOpener}), which
 * keeps the Replicator screen under the scenes; Esc reopens that screen straight away, past any scenes opened from the first one, and
 * empties the history as Ponder's own close does. Ponder opened anywhere else keeps its Esc.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class PonderReturn {
    private PonderReturn() {}

    @SubscribeEvent
    static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() != GLFW.GLFW_KEY_ESCAPE || !(event.getScreen() instanceof NavigatableSimiScreen)) {
            return;
        }
        for (Screen screen : ScreenOpener.getScreenHistory()) {
            if (screen instanceof ReplicatorScreen codex) {
                event.setCanceled(true);
                ScreenOpener.clearStack();
                Minecraft.getInstance().setScreen(codex);
                return;
            }
        }
    }
}
