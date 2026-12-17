package com.voidreclaimer.client.render.ar;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.hud.HudGate;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.network.BalanceViewPayload;
import com.voidreclaimer.network.ShipBalancePayload;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The client's side of the HUD Link Mk II's balance view (docs/design/ui.md, "The balance view"; the {@code balance-view} PR): its key
 * ({@link ModKeyMappings#TOGGLE_BALANCE_VIEW}, unbound) turns it on and off and tells the server ({@link BalanceViewPayload}); the server
 * then sends the balance of the ship the player is aboard or looks at ({@link ShipBalancePayload}, installed as its client handler), kept
 * here as the layer {@link ArRenderer} draws. Off at every launch and every join: leaving a world turns it off ({@link ClientResets}), as
 * the server forgets it at logout. Drawn only while this client's own body draws AR ({@link HudGate#drawsAr}): a player who lost the Mk II
 * is sent nothing more, not "no ship". Client main thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BalanceView {
    /** What a press of the key does. */
    public enum Press {
        TURN_ON,
        TURN_OFF,
        /** Not turned on: the body draws no AR, so the view would show nothing. */
        NEEDS_MK2
    }

    private static boolean on;
    /** The layer of the ship last sent, or null for none (no ship, or none sent yet). */
    @Nullable
    private static ArGroup layer;
    /** Whether "no ship" has been said since the view last had one, so it is said once and not 4 times a second. */
    private static boolean toldNoShip;

    static {
        ClientResets.register("balance view", () -> (on ? 1 : 0) + (layer != null ? 1 : 0), BalanceView::reset);
    }

    private BalanceView() {}

    /** What a press does: off always turns off; on needs a body that draws AR. Pure. */
    public static Press press(boolean on, boolean drawsAr) {
        if (on) {
            return Press.TURN_OFF;
        }
        return drawsAr ? Press.TURN_ON : Press.NEEDS_MK2;
    }

    /** Installed as {@link ShipBalancePayload#clientHandler}. Nothing kept while the view is off: a late one after turning it off is let be. */
    public static void onBalance(ShipBalancePayload payload) {
        if (!on) {
            return;
        }
        layer = payload.balance().map(BalanceLayer::layer).orElse(null);
        if (layer != null) {
            toldNoShip = false;
        } else if (!toldNoShip) {
            toldNoShip = true;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.displayClientMessage(Component.translatable("message.void_reclaimer.balance_view_no_ship"), true);
            }
        }
    }

    /** The layer to draw this frame, or null: the view off, no ship, or the body drawing no AR. */
    @Nullable
    public static ArGroup shown() {
        return on && layer != null && HudGate.drawsAr() ? layer : null;
    }

    /** Whether the view is on: for a test and {@code /vrclient}. */
    public static boolean on() {
        return on;
    }

    private static void reset() {
        on = false;
        layer = null;
        toldNoShip = false;
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick();
        FrameCost.end(FrameCost.BALANCE_VIEW_TICK, started);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.TOGGLE_BALANCE_VIEW.consumeClick()) {
            if (mc.player == null || mc.screen != null) {
                continue;
            }
            Press press = press(on, HudGate.drawsAr());
            switch (press) {
                case TURN_ON -> {
                    on = true;
                    toldNoShip = false;
                    PacketDistributor.sendToServer(new BalanceViewPayload(true));
                    mc.player.displayClientMessage(Component.translatable("message.void_reclaimer.balance_view_on"), true);
                }
                case TURN_OFF -> {
                    reset();
                    PacketDistributor.sendToServer(new BalanceViewPayload(false));
                    mc.player.displayClientMessage(Component.translatable("message.void_reclaimer.balance_view_off"), true);
                }
                case NEEDS_MK2 -> mc.player.displayClientMessage(Component.translatable("message.void_reclaimer.balance_view_needs_mk2"), true);
            }
        }
    }
}
