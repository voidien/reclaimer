package com.voidreclaimer.client.screen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.link.FarMenus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Wires {@link ControlReturn} to the game: a far machine's screen opened from the Control tab goes back to the tab on Esc, and K or
 * Control's own key closes it and everything, as they close the terminal from any tab. Esc is taken before the screen sees it, as
 * {@link PonderReturn} takes it, at the lowest priority so a mod's focused search box keeps its own Esc; the tab opens only when closing
 * the machine's screen left none, so a screen the server sent meanwhile is never covered.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ControlReturnEvents {
    private ControlReturnEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onOpening(ScreenEvent.Opening event) {
        Screen next = event.getNewScreen();
        ControlReturn.opened(next, next instanceof AbstractContainerScreen<?> menu && FarMenus.far(menu.getMenu()));
    }

    @SubscribeEvent
    static void onClosing(ScreenEvent.Closing event) {
        ControlReturn.closed(event.getScreen());
    }

    @SubscribeEvent
    static void onSystemChat(ClientChatReceivedEvent.System event) {
        // A refused far open is said on the action bar (OpenFarScreenPayload); a far open that went through says nothing there.
        if (event.isOverlay()) {
            ControlReturn.refused();
        }
    }

    @SubscribeEvent
    static void onClone(ClientPlayerNetworkEvent.Clone event) {
        // A respawn or a dimension change: the machine's screen is gone with the old player.
        ControlReturn.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onKey(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!ControlReturn.returns(screen)) {
            return;
        }
        int key = event.getKeyCode();
        int scan = event.getScanCode();
        if (key == GLFW.GLFW_KEY_ESCAPE && screen.shouldCloseOnEsc()) {
            event.setCanceled(true);
            ControlReturn.clear();
            screen.onClose();
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen == null && minecraft.player != null && minecraft.player.isAlive()) {
                minecraft.setScreen(new ControlScreen());
            }
        } else if ((ModKeyMappings.TERMINAL.matches(key, scan) || ModKeyMappings.CONTROL_TAB.matches(key, scan)
                || ModKeyMappings.FAR_SCREENS.matches(key, scan)) && !typing(screen)) {
            event.setCanceled(true);
            ControlReturn.clear();
            screen.onClose();
        }
    }

    /** Whether a text box of the screen has the keys, so K is a letter typed (the Probe's and the Fabricator's boxes). */
    private static boolean typing(Screen screen) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof EditBox box && box.isFocused()) {
                return true;
            }
        }
        return false;
    }
}
