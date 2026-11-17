package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/**
 * A player's helper drones on their shell list (drone takeover, PR 1; the owner's answer of 2026-11-17, {@code n1117d-drone-list}): so the
 * picker, the signal rows and the hop can offer a drone with no second list. A row is a {@link LinkState.KnownShell} marked {@code drone}.
 * It is put on the list, or brought up to date, whenever an owned drone arrives in a level (placed, or its chunk loaded, so a drone placed
 * before the list knew drones gets one too) and at each save of its level ({@link Outboxes}); it is taken off when the drone is picked up,
 * knocked down to its item or killed, which all end the entity for good. All of this only while the owner is online, since the list is in
 * the player file. Until the takeover can fly a drone, every reader that would act on a shell passes drone rows by
 * ({@link Signal}, {@code ProbeChart}, {@link WreckFinder}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DroneRows {
    private DroneRows() {}

    /** {@code drone} as it stands now. */
    static LinkState.KnownShell seen(HelperDrone drone) {
        return LinkState.KnownShell.drone(drone.getUUID(), Links.place(drone));
    }

    /** {@code state} with {@code drone}'s row up to date, or {@code state} itself if that changes nothing. A shell's entry is never touched. */
    static LinkState noted(LinkState state, HelperDrone drone) {
        Optional<LinkState.KnownShell> known = state.known(drone.getUUID());
        LinkState.KnownShell now = seen(drone);
        if (known.filter(entry -> !entry.drone() || entry.equals(now)).isPresent()) {
            return state;
        }
        return state.withKnown(now);
    }

    /** Puts {@code drone} on its owner's list, or brings its row up to date. */
    public static void note(HelperDrone drone) {
        ServerPlayer owner = owner(drone);
        if (owner != null) {
            LinkState state = Links.state(owner);
            LinkState after = noted(state, drone);
            if (after != state) {
                owner.setData(ModAttachments.LINK, after);
            }
        }
    }

    /** Takes {@code drone}'s row off its owner's list: the drone has ended for good. */
    public static void forget(HelperDrone drone) {
        ServerPlayer owner = owner(drone);
        if (owner != null) {
            LinkState state = Links.state(owner);
            if (state.known(drone.getUUID()).filter(LinkState.KnownShell::drone).isPresent()) {
                owner.setData(ModAttachments.LINK, state.withoutKnown(drone.getUUID()));
            }
        }
    }

    @Nullable
    private static ServerPlayer owner(HelperDrone drone) {
        return drone.owner() == null || drone.level().getServer() == null ? null : drone.level().getServer().getPlayerList().getPlayer(drone.owner());
    }

    /** Last in line, so an arrival another listener cancels says nothing (a cancelled event does not reach this one). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof HelperDrone drone) {
            note(drone);
        }
    }

    /** Only a removal that ends the drone for good: an unload or a change of dimension keeps its row, and the new level's arrival updates it. */
    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (!event.getLevel().isClientSide() && entity instanceof HelperDrone drone && entity.getRemovalReason() != null
                && entity.getRemovalReason().shouldDestroy()) {
            forget(drone);
        }
    }
}
