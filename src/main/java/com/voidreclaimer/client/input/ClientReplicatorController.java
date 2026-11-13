package com.voidreclaimer.client.input;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.MilestoneToast;
import com.voidreclaimer.client.screen.ReplicatorScreen;
import com.voidreclaimer.api.milestone.Milestone;
import net.minecraft.resources.ResourceKey;
import com.voidreclaimer.replicator.ReplicatorData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.Toast;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Opens the Replicator screen (R) and toasts newly reached milestones. */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class ClientReplicatorController {
    private ClientReplicatorController() {}

    /** Installed as {@link ReplicatorData#clientSyncListener}. */
    public static void onSync(ReplicatorData previous, ReplicatorData current) {
        Minecraft mc = Minecraft.getInstance();
        java.util.List<ResourceKey<Milestone>> reached = ReplicatorData.newlyUnlocked(previous, current);
        if (MilestoneToast.batched(reached.size())) {
            mc.execute(() -> mc.getToasts().addToast(new MilestoneToast(reached)));
            return;
        }
        for (ResourceKey<Milestone> milestone : reached) {
            mc.execute(() -> mc.getToasts().addToast(new MilestoneToast(milestone)));
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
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
    }

    /** The Codex's Journal while the toast of a milestone with only a log waits (it asks the player to read it there), else the recipes. */
    private static ReplicatorScreen.Start start(Minecraft mc) {
        boolean logWaits = mc.getToasts().getToast(MilestoneToast.class, MilestoneToast.LOG_ONLY) != null;
        boolean designsWait = mc.getToasts().getToast(MilestoneToast.class, Toast.NO_TOKEN) != null;
        return logWaits && !designsWait ? ReplicatorScreen.Start.JOURNAL : ReplicatorScreen.Start.RECIPES;
    }
}
