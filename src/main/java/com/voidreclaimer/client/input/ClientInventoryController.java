package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.network.OpenInventoryPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * E opens the body inventory instead of the vanilla inventory (survival and adventure; creative keeps its own screen). The mod's own
 * Inventory key (I) opens it too, and works where vanilla's doesn't: in flight, where Q and E roll.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientInventoryController {
    private ClientInventoryController() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.INVENTORY_CONTROLLER_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.INVENTORY.consumeClick()) {
            if (mc.screen == null) {
                open(mc);
            }
        }
    }

    /**
     * Opens the inventory as vanilla's key does: a horse's or a boat's own inventory where it has one, else the body inventory in survival
     * (below) and the creative one in creative. The terminal's key opens it this way too.
     */
    public static void open(Minecraft mc) {
        if (mc.player == null || mc.gameMode == null) {
            return;
        }
        if (mc.gameMode.isServerControlledInventory()) {
            mc.player.sendOpenInventory();
        } else {
            mc.setScreen(new InventoryScreen(mc.player));
        }
    }

    @SubscribeEvent
    static void onScreenOpening(ScreenEvent.Opening event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getNewScreen() instanceof InventoryScreen && mc.player != null && !mc.player.isCreative() && !mc.player.isSpectator()) {
            event.setCanceled(true);
            PacketDistributor.sendToServer(OpenInventoryPayload.INSTANCE);
        }
    }
}
