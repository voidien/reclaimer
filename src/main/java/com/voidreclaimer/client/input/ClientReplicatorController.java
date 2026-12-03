package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.MilestoneToast;
import com.voidreclaimer.client.screen.AiTabs;
import com.voidreclaimer.client.screen.ReplicatorScreen;
import com.voidreclaimer.client.screen.ToastWait;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.debug.FrameCost;
import net.minecraft.resources.ResourceKey;
import com.voidreclaimer.replicator.ReplicatorData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.components.toasts.Toast;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Opens the Replicator screen (R) and toasts newly reached milestones, holding them while a screen is open ({@link ToastWait}). */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientReplicatorController {
    private static final ToastWait<Toast> WAITING = new ToastWait<>();

    static {
        com.voidreclaimer.client.ClientResets.register("waiting toasts", WAITING::held, WAITING::clear);
    }

    private ClientReplicatorController() {}

    /** Whether a toast would cover a screen now: any screen but the chat. */
    private static boolean screenOpen(Minecraft mc) {
        return mc.screen != null && !(mc.screen instanceof ChatScreen);
    }

    private static void toast(Minecraft mc, Toast toast) {
        WAITING.offer(toast, screenOpen(mc), mc.getToasts()::addToast);
    }

    /** Installed as {@link ReplicatorData#clientSyncListener}. */
    public static void onSync(ReplicatorData previous, ReplicatorData current) {
        Minecraft mc = Minecraft.getInstance();
        java.util.List<ResourceKey<Milestone>> reached = ReplicatorData.newlyUnlocked(previous, current);
        if (MilestoneToast.batched(reached.size())) {
            mc.execute(() -> toast(mc, new MilestoneToast(reached)));
            return;
        }
        for (ResourceKey<Milestone> milestone : reached) {
            mc.execute(() -> toast(mc, new MilestoneToast(milestone)));
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.REPLICATOR_CONTROLLER_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        WAITING.release(screenOpen(mc), mc.getToasts()::addToast);
        while (ModKeyMappings.ASSEMBLY.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new com.voidreclaimer.client.screen.AssemblyScreen());
            }
        }
        while (ModKeyMappings.REPLICATOR.consumeClick()) {
            if (mc.screen == null) {
                mc.setScreen(new ReplicatorScreen(start(mc)));
            }
        }
        // The terminal (n1202k-ui-terminal-key): K on the tab last closed on, the Body's, the Codex's and Control's keys on theirs.
        while (ModKeyMappings.TERMINAL.consumeClick()) {
            if (mc.screen == null) {
                openTab(mc, AiTabs.last());
            }
        }
        while (ModKeyMappings.BODY_TAB.consumeClick()) {
            if (mc.screen == null) {
                openTab(mc, AiTabs.BODY);
            }
        }
        while (ModKeyMappings.CODEX_TAB.consumeClick()) {
            if (mc.screen == null) {
                openTab(mc, AiTabs.CODEX);
            }
        }
        while (ModKeyMappings.CONTROL_TAB.consumeClick()) {
            if (mc.screen == null) {
                openTab(mc, AiTabs.CONTROL);
            }
        }
    }

    /** Opens the AI's screens on {@code tab}: the Inventory as its key does, the Replicator as R does, the Body, the Codex or Control directly. */
    private static void openTab(Minecraft mc, int tab) {
        AiTabs.Target target = AiTabs.route(tab);
        switch (target) {
            case INVENTORY -> ClientInventoryController.open(mc);
            case REPLICATOR -> mc.setScreen(new ReplicatorScreen(start(mc)));
            case BODY, CODEX, CONTROL -> mc.setScreen(AiTabs.screen(target));
        }
    }

    /** The Codex's Journal while the toast of a milestone with only a log waits (it asks the player to read it there), else the recipes. */
    private static ReplicatorScreen.Start start(Minecraft mc) {
        boolean logWaits = mc.getToasts().getToast(MilestoneToast.class, MilestoneToast.LOG_ONLY) != null;
        boolean designsWait = mc.getToasts().getToast(MilestoneToast.class, Toast.NO_TOKEN) != null;
        return logWaits && !designsWait ? ReplicatorScreen.Start.JOURNAL : ReplicatorScreen.Start.RECIPES;
    }
}
