package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.helper.HelperLinks;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;

/**
 * Takes a parked shell, its owner's wreck or a Helper Drone into another level, aboard a ship that goes there ({@code earth/PortalRiders}), so that it is there
 * exactly once whatever crashes: the two levels' chunks and its owner's file are written at different times. The move is a new generation
 * of it, as a link and a wake make: its crash-safe copy goes in its owner's outbox with the next link number and its new place, then the old
 * one ends, then the new one is made. A copy an old save still holds is then older than the outbox and removes itself, and a new one that
 * never reached the disk is made again from the outbox ({@link Outboxes}). The caller calls {@link Links#saveNow} once all are over.
 */
public final class Crossings {
    private static final Logger LOGGER = LogUtils.getLogger();

    private Crossings() {}

    /**
     * Whether {@code entity}, a shell, a wreck or a Helper Drone, may be taken into another level: its owner is in the game, since its record and
     * its crash-safe copy are in the owner's file; it is not an old copy a crash left; and, for a shell or a wreck, its body can be saved and read back.
     */
    public static boolean may(Entity entity) {
        if (entity instanceof HelperDrone drone) {
            return DroneRows.owned(drone) && !DroneRows.stale(drone);
        }
        if (!(entity instanceof BodyHost shell) || shell.role() == HostRole.MIRROR) {
            return false;
        }
        ServerPlayer owner = Links.owner(shell);
        if (owner == null || Links.stale(shell)) {
            return false;
        }
        CompoundTag body = copy(shell, owner);
        return body != null && BodySnapshot.load(body, shell.registryAccess()).isPresent();
    }

    @javax.annotation.Nullable
    private static CompoundTag copy(BodyHost shell, ServerPlayer owner) {
        return Links.saved(BodySnapshot.of(shell), owner, "A shell of {}'s could not be saved, so it stays where it is");
    }

    /** Takes {@code shell}, or a wreck, which {@link #may} go, to {@code at} in {@code to}: the one made there, or empty when the outbox holds it until the level takes it. */
    public static Optional<BodyHost> take(BodyHost shell, ServerLevel to, LinkState.Place at) {
        ServerPlayer owner = Links.owner(shell);
        CompoundTag body = owner == null ? null : copy(shell, owner);
        if (body == null) {
            return Optional.empty();
        }
        UUID id = shell.getUUID();
        long epoch = shell.epoch() + 1;
        float health = shell.getHealth();
        CompoundTag whole = shell.saveWithoutId(new CompoundTag());
        // A wreck stays one: it is made again as it stands, and its owner's list still says so.
        boolean wreck = shell.role() == HostRole.WRECK;
        LinkState state = Links.state(owner);
        boolean droneBody = state.known(id).filter(LinkState.KnownShell::drone).isPresent();
        owner.setData(ModAttachments.LINK, state.withOutbox(new LinkState.Outbox(id, epoch, body, at, false, wreck))
                .withKnown(new LinkState.KnownShell(id, epoch, at, wreck, false, Optional.empty(), false, !wreck && RangeModule.carries(shell), wreck && droneBody)));
        if (wreck) {
            DeathMarker.follow(owner, id, GlobalPos.of(to.dimension(), BlockPos.containing(at.position())));
        }
        shell.discard();
        return made(id, () -> BodyHost.again(to, at, id, epoch, whole, health));
    }

    /** {@link #take(BodyHost, ServerLevel, LinkState.Place)} for a drone, with {@code links} as its links there ({@link HelperLinks#crossed}) and {@code ride} as its spot on its ship there. */
    public static Optional<HelperDrone> take(HelperDrone drone, ServerLevel to, LinkState.Place at, HelperLinks links,
            @javax.annotation.Nullable HelperDrone.Ride ride) {
        ServerPlayer owner = DroneRows.owner(drone);
        if (owner == null) {
            return Optional.empty();
        }
        UUID id = drone.getUUID();
        long epoch = drone.linkEpoch() + 1;
        CompoundTag whole = drone.tagWith(links, ride);
        owner.setData(ModAttachments.LINK, Links.state(owner)
                .withOutbox(new LinkState.Outbox(id, epoch, new CompoundTag(), at, false, false, Optional.of(whole)))
                .withKnown(LinkState.KnownShell.drone(id, epoch, at)));
        drone.discard();
        return made(id, () -> HelperDrone.restore(to, at, id, epoch, whole));
    }

    /** What {@code make} makes, known to be in the world; a level that refuses it or an addon that throws leaves it to the outbox's next look. */
    private static <T extends Entity> Optional<T> made(UUID id, Supplier<Optional<T>> make) {
        Optional<T> there;
        try {
            there = make.get();
        } catch (RuntimeException e) {
            LOGGER.error("Body {} could not be put on the far side", id, e);
            there = Optional.empty();
        }
        if (there.isPresent()) {
            Outboxes.settled(id);
        } else {
            LOGGER.warn("Body {} was not taken on the far side yet: it stays in the outbox", id);
            Outboxes.lookAgain(id);
        }
        return there;
    }
}
