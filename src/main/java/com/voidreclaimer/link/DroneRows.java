package com.voidreclaimer.link;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.registry.ModAttachments;
import com.mojang.logging.LogUtils;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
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
 * the player file. A working drone's row follows it from chunk to chunk ({@link #moved}). The seat's picker and the Uplink key list a
 * drone among the shells, under one numbering ({@link Signal#rows}); every reader that would act on a shell passes drone rows by
 * ({@code ProbeChart}, {@link WreckFinder}, the death screen's {@link Links#deathRows}).
 *
 * <p>A drone has a link number as a shell has ({@link HelperDrone#linkEpoch}, PR 2a): taking it over will end it in the world while its
 * tag rides in the link, and a crash before its chunk saves leaves the old copy on disk. So, as for a shell ({@link Links#stale}), a copy
 * older than its owner's link, outbox or row is left over: one the link or a readable outbox has replaced, or whose row is gone, removes
 * itself; one only the row is newer than stays, does nothing and gives nothing up, since the newer copy may be lost. An old copy never
 * brings the row back to itself, and its removal never takes the row off.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class DroneRows {
    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    private DroneRows() {}

    /** {@code drone} as it stands now. */
    static LinkState.KnownShell seen(HelperDrone drone) {
        return LinkState.KnownShell.drone(drone.getUUID(), drone.linkEpoch(), Links.place(drone));
    }

    /**
     * {@code state} with {@code drone}'s row up to date, or {@code state} itself if that changes nothing. A shell's entry is never touched,
     * nor a row that is gone or newer than this copy.
     */
    static LinkState noted(LinkState state, HelperDrone drone) {
        Optional<LinkState.KnownShell> known = state.known(drone.getUUID());
        LinkState.KnownShell now = seen(drone);
        if (known.filter(entry -> !entry.drone() || entry.gone() || entry.epoch() > drone.linkEpoch() || entry.equals(now)).isPresent()) {
            return state;
        }
        return state.withKnown(now);
    }

    /** Puts {@code drone} on its owner's list, or brings its row up to date. An old copy is not listed. */
    public static void note(HelperDrone drone) {
        ServerPlayer owner = owner(drone);
        if (owner != null) {
            LinkState state = Links.state(owner);
            LinkState after = noted(state, drone);
            if (after != state && !stale(state, drone)) {
                owner.setData(ModAttachments.LINK, after);
            }
        }
    }

    /** Takes {@code drone}'s row off its owner's list: the drone has ended for good. An old copy's end leaves the row to the newer one. */
    public static void forget(HelperDrone drone) {
        ServerPlayer owner = owner(drone);
        if (owner == null) {
            // Written down for their next login, or the outbox would make it again then.
            BodiesAway.gone(drone);
        }
        if (owner != null) {
            LinkState state = Links.state(owner);
            UUID id = drone.getUUID();
            LinkState after = state;
            if (state.known(id).filter(row -> row.drone() && !row.gone() && row.epoch() <= drone.linkEpoch()).isPresent()) {
                after = after.withoutKnown(id);
            }
            // Its outbox too, as a shell's ends when the shell does: left, it would make the drone again at the next start.
            if (state.outbox(id).filter(outbox -> outbox.drone().isPresent() && outbox.epoch() <= drone.linkEpoch()).isPresent()) {
                after = after.withoutOutbox(id);
            }
            if (after != state) {
                owner.setData(ModAttachments.LINK, after);
            }
        }
    }

    /**
     * Keeps a drone's row, and a put-back drone's outbox, where the drone is. A shell put back stays where it was left, but a drone goes on
     * with its job at once. The outbox's one look a session would not find it at a place it has left: it would make the drone again there,
     * beside itself. And a link or hop looks for it only in the chunks round its row's place ({@link ShellReach}), so a row left behind
     * would lose it. Called once a second from the drone's tick and when its chunk unloads. Only the copy the outbox or the row holds moves
     * either, and an old copy moves neither.
     */
    public static void moved(HelperDrone drone) {
        moved(drone, false);
    }

    /**
     * {@link #moved}, but where {@code exact}, the row and the outbox are written at the drone's very place even within their chunk: an
     * unload's write, the last place it will have until it loads again (drone-index-3).
     */
    private static void moved(HelperDrone drone, boolean exact) {
        ServerPlayer owner = owner(drone);
        if (owner == null) {
            // Their file is not written while they are away: written down for their next login.
            BodiesAway.note(drone, exact);
            return;
        }
        LinkState state = Links.state(owner);
        if (stale(state, drone)) {
            return;
        }
        LinkState after = state;
        Optional<LinkState.Outbox> outbox = state.outbox(drone.getUUID())
                .filter(found -> found.drone().isPresent() && found.epoch() <= drone.linkEpoch() && found.at().dimension() == drone.level().dimension());
        if (outbox.isPresent() && !(exact ? !at(outbox.get().at(), drone) : elsewhere(outbox.get().at(), drone))) {
            outbox = Optional.empty();
        }
        if (outbox.isPresent()) {
            after = after.withOutbox(outbox.get().movedTo(drone.position()));
        }
        if (state.known(drone.getUUID()).filter(row -> row.drone() && (exact ? !at(row.at(), drone) : elsewhere(row.at(), drone))).isPresent()) {
            after = noted(after, drone);
        }
        if (after != state) {
            owner.setData(ModAttachments.LINK, after);
        }
    }

    /** Whether {@code place} is exactly where {@code drone} is, in its level. */
    private static boolean at(LinkState.Place place, HelperDrone drone) {
        return place.dimension() == drone.level().dimension() && place.position().equals(drone.position());
    }

    /** Whether {@code drone} is out of the chunk {@code place} is in, or in another level. */
    private static boolean elsewhere(LinkState.Place place, HelperDrone drone) {
        return place.dimension() != drone.level().dimension()
                || !new net.minecraft.world.level.ChunkPos(net.minecraft.core.BlockPos.containing(place.position())).equals(drone.chunkPosition());
    }

    /**
     * Whether this copy of a drone is left over, so it does no work and gives nothing up: {@link #replaced}, or no outbox holds it and
     * its row is newer, or is no longer a drone's (a drone body lost leaves a wreck under its id). With its owner away nobody can tell.
     */
    public static boolean stale(HelperDrone drone) {
        ServerPlayer owner = owner(drone);
        return owner != null && stale(Links.state(owner), drone);
    }

    private static boolean stale(LinkState state, HelperDrone drone) {
        UUID id = drone.getUUID();
        return replaced(state, drone)
                || state.outbox(id).isEmpty() && state.known(id).filter(row -> !row.drone() || row.epoch() > drone.linkEpoch()).isPresent();
    }

    /**
     * Whether this copy may remove itself: the link holds a newer one, an outbox holds a newer one that can be made again (a drone's tag,
     * or a body that reads), or the row says it is gone. A row only newer proves nothing, as for a shell ({@link Links#replaced}).
     */
    public static boolean replaced(HelperDrone drone) {
        ServerPlayer owner = owner(drone);
        return owner != null && replaced(Links.state(owner), drone);
    }

    private static boolean replaced(LinkState state, HelperDrone drone) {
        UUID id = drone.getUUID();
        if (state.link().filter(link -> link.shell().equals(id) && link.epoch() > drone.linkEpoch()).isPresent()) {
            return true;
        }
        Optional<LinkState.Outbox> outbox = state.outbox(id);
        if (outbox.isPresent()) {
            return outbox.get().epoch() > drone.linkEpoch()
                    && (outbox.get().drone().isPresent() || BodySnapshot.load(outbox.get().body(), drone.registryAccess()).isPresent());
        }
        return state.known(id).filter(LinkState.KnownShell::gone).isPresent();
    }

    /** Whether {@code player} is linked to the drone {@code id} or has it in an outbox: it is no entity then, but it has not ended. */
    public static boolean holds(ServerPlayer player, UUID id) {
        LinkState state = Links.state(player);
        return state.link().filter(link -> link.shell().equals(id)).isPresent() || state.outbox(id).isPresent();
    }

    /** Whether {@code drone}'s owner is in the game, so its row and outbox can be written. */
    static boolean owned(HelperDrone drone) {
        return owner(drone) != null;
    }

    @Nullable
    static ServerPlayer owner(HelperDrone drone) {
        return drone.owner() == null || drone.level().getServer() == null ? null : drone.level().getServer().getPlayerList().getPlayer(drone.owner());
    }

    /**
     * Last in line, so an arrival another listener cancels says nothing (a cancelled event does not reach this one). A newer copy arriving
     * where an older one is held takes its place, as a shell's does ({@link Links#onEntityJoin}).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof HelperDrone drone) {
            if (level.getEntity(drone.getUUID()) instanceof HelperDrone held && held != drone && drone.linkEpoch() > held.linkEpoch()) {
                LOGGER.info("Helper Drone {}: the copy with link number {} gives way to the one with {}", held.getUUID(), held.linkEpoch(), drone.linkEpoch());
                held.discard();
            }
            note(drone);
        }
    }

    /**
     * Only a removal that ends the drone for good: an unload or a change of dimension keeps its row, and the new level's arrival updates
     * it. An unload writes the row at the drone's last place: a real chunk unload makes it leave with no removal reason yet (the chunk
     * stops being visible first; {@code UNLOADED_TO_CHUNK} comes after), as {@code DroneIndex} reads it too (drone-index-3).
     */
    @SubscribeEvent
    static void onEntityLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        if (!event.getLevel().isClientSide() && entity instanceof HelperDrone drone) {
            Entity.RemovalReason reason = entity.getRemovalReason();
            if (reason != null && reason.shouldDestroy()) {
                forget(drone);
            } else if (reason == null || reason == Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                moved(drone, true);
            }
        }
    }
}
