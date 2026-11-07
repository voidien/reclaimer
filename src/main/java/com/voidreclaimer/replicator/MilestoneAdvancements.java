package com.voidreclaimer.replicator;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MilestoneReachedEvent;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.registry.ModTriggers;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Fires {@link MilestoneTrigger} (docs/design/ui.md, "Advancements"): when a milestone is reached, and at log-in for every milestone
 * the player has, so a save from before the trigger, a milestone given by command and an advancement a datapack adds later all catch up.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class MilestoneAdvancements {
    private MilestoneAdvancements() {}

    @SubscribeEvent
    static void onMilestone(MilestoneReachedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ModTriggers.MILESTONE.get().trigger(player, event.getMilestone());
        }
    }

    @SubscribeEvent
    static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            catchUp(player);
        }
    }

    /** Fires the trigger for every milestone {@code player} has reached. */
    public static void catchUp(ServerPlayer player) {
        for (ResourceKey<Milestone> milestone : Replicator.data(player).unlocked()) {
            ModTriggers.MILESTONE.get().trigger(player, milestone);
        }
    }
}
