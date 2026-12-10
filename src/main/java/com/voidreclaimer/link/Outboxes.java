package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.body.IssuedParts;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.registry.ModAttachments;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Keeps the promise of {@link LinkState.Outbox}: a shell put back in the world reaches the disk, or it is built again.
 *
 * <p>Only a crash can lose a shell that was put back, and a crash ends the session, so each outbox gets one look per session: its
 * chunk is held loaded until its entities have been read, and a shell that is not there, or only as an older copy, is rebuilt.
 * Looking again would take a shell that has since moved or been destroyed for a lost one. The copy goes once the shell has been
 * through two saves of its level, and each save updates where the shell is.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Outboxes {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int EVERY_TICKS = 20;
    /** Ends by itself, so a player who leaves mid-look leaves nothing loaded. */
    private static final TicketType<ChunkPos> LOOK = TicketType.create("void_reclaimer_outbox", Comparator.comparingLong(ChunkPos::toLong), 3 * EVERY_TICKS);
    /** Entity-ticking in the middle: {@link ServerLevel#areEntitiesLoaded} needs the chunk's entities read. */
    private static final int LOOK_RADIUS = 2;
    /** Shells that need no look this session. Lives on the server thread. */
    private static final Set<UUID> SETTLED = new HashSet<>();
    /**
     * How the last old copy of each shell seen going this session moved, so a wreck rebuilt in its place moves the same: none for a shell, a
     * still wreck or a helper drone (a flown drone body's id). Kept here because the old copy can go first, at its own check
     * ({@link BodyHost#goIfReplaced}, {@link HelperDrone#goIfReplaced}) or when the level refuses the rebuilt one ({@link BodyHost#restore}
     * discards it all the same). An entry goes once the shell is known to be in the world, so it never speaks for a later rebuild. Lives on
     * the server thread.
     */
    private static final Map<UUID, Vec3> OLD_DRIFT = new HashMap<>();

    private Outboxes() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % EVERY_TICKS == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                check(player);
            }
        }
    }

    @SubscribeEvent
    static void onLevelSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel level) {
            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                saved(player, level);
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SETTLED.clear();
        OLD_DRIFT.clear();
    }

    /** {@code shell} is known to be in the world this session. */
    static void settled(UUID shell) {
        SETTLED.add(shell);
        OLD_DRIFT.remove(shell);
    }

    /** {@code shell} gets a look as if the server had just started: an old copy of it has gone, or a test wants that. */
    public static void lookAgain(UUID shell) {
        SETTLED.remove(shell);
    }

    /**
     * {@code frame}, a docked frame, is leaving the dock (its escape): an old copy seen going while it was docked (its row said gone, so no
     * outbox and no look dropped what it left) does not speak for the wreck a look rebuilds if the level refuses this restore; that wreck
     * drifts, as one the level takes does (the final review of 2026-12-02).
     */
    public static void undocking(UUID frame) {
        OLD_DRIFT.remove(frame);
    }

    /** {@code old}, a copy older than its owner's list says, is going: the shell gets a look, and a wreck rebuilt for it moves as this copy did. */
    static void oldCopyGoes(BodyHost old) {
        remember(old);
        lookAgain(old.getUUID());
    }

    /**
     * {@code drone}, a helper drone older than its owner's list says, is going. A drone never drifts: a wreck rebuilt under its id is a flown
     * drone body's, lost while linked, and stood still as the wake left it.
     */
    public static void oldDroneGoes(UUID drone) {
        OLD_DRIFT.put(drone, Vec3.ZERO);
        lookAgain(drone);
    }

    private static void remember(BodyHost old) {
        OLD_DRIFT.put(old.getUUID(), old.role() == HostRole.WRECK ? old.driftSpeed() : Vec3.ZERO);
    }

    /** Looks at {@code player}'s outboxes now, as the server does once a second: for a test that must fix what comes first. */
    public static void lookNow(ServerPlayer player) {
        check(player);
    }

    private static void check(ServerPlayer player) {
        for (LinkState.Outbox outbox : Links.state(player).outboxes()) {
            ServerLevel level = player.server.getLevel(outbox.at().dimension());
            if (level == null || SETTLED.contains(outbox.shell())) {
                continue;
            }
            ChunkPos chunk = new ChunkPos(BlockPos.containing(outbox.at().position()));
            if (!level.areEntitiesLoaded(chunk.toLong())) {
                level.getChunkSource().addRegionTicket(LOOK, chunk, LOOK_RADIUS, chunk);
            } else if (there(level, outbox) || rebuild(player, level, outbox)) {
                settled(outbox.shell());
            }
        }
    }

    /**
     * One outbox as the server sees it now, for {@code /void_reclaimer link outboxes} (debug/OutboxesReadout). Reading it changes nothing
     * and loads nothing.
     *
     * @param settled       whether the shell needs no look this session
     * @param entitiesLoaded whether its chunk's entities have been read, so a look could tell if the shell is there
     * @param shellEpoch    the epoch of the shell found in the world, or -1 when no loaded entity is that shell
     * @param oldDrift      how the last old copy seen going moved, in blocks a tick, which a wreck rebuilt for it takes ({@link #OLD_DRIFT});
     *                      zero for a still one, null when none is remembered
     */
    public record Row(UUID shell, long epoch, boolean saved, boolean made, String dimension, Vec3 at, boolean settled,
            boolean entitiesLoaded, long shellEpoch, @javax.annotation.Nullable Vec3 oldDrift) {}

    public static java.util.List<Row> rows(ServerPlayer player) {
        java.util.List<Row> rows = new java.util.ArrayList<>();
        for (LinkState.Outbox outbox : Links.state(player).outboxes()) {
            ServerLevel level = player.server.getLevel(outbox.at().dimension());
            boolean loaded = level != null && level.areEntitiesLoaded(new ChunkPos(BlockPos.containing(outbox.at().position())).toLong());
            long found = level == null ? -1 : level.getEntity(outbox.shell()) instanceof BodyHost shell ? shell.epoch()
                    : level.getEntity(outbox.shell()) instanceof HelperDrone drone ? drone.linkEpoch() : -1;
            rows.add(new Row(outbox.shell(), outbox.epoch(), outbox.saved(), outbox.made(), outbox.at().dimension().location().toString(),
                    outbox.at().position(), SETTLED.contains(outbox.shell()), loaded, found, OLD_DRIFT.get(outbox.shell())));
        }
        return rows;
    }

    /** Whether the body the outbox holds is in the level, as new as the outbox: a shell, or a helper drone for a drone's outbox. */
    private static boolean there(ServerLevel level, LinkState.Outbox outbox) {
        if (outbox.drone().isPresent()) {
            return level.getEntity(outbox.shell()) instanceof HelperDrone drone && drone.linkEpoch() >= outbox.epoch();
        }
        return level.getEntity(outbox.shell()) instanceof BodyHost shell && shell.epoch() >= outbox.epoch();
    }

    /** Whether this look is over: false only when the level would not take the shell yet. A throw is an addon's, and it must not take the server down at every start. */
    private static boolean rebuild(ServerPlayer player, ServerLevel level, LinkState.Outbox outbox) {
        if (outbox.drone().isPresent()) {
            return rebuildDrone(level, outbox, outbox.drone().get());
        }
        Optional<BodySnapshot> body = BodySnapshot.load(outbox.body(), player.registryAccess());
        if (body.isEmpty()) {
            LOGGER.error("The copy of shell {} cannot be read: it stays in the outbox", outbox.shell());
            return true;
        }
        // The copy the level still holds is older than the outbox (or there() would have found it), and the restore discards it: what it was
        // tells how the rebuilt wreck moves.
        if (level.getEntity(outbox.shell()) instanceof BodyHost stale) {
            remember(stale);
        } else if (level.getEntity(outbox.shell()) instanceof HelperDrone) {
            // A flown drone body's copy from before the link. The restore cannot discard it, so the level refuses the wreck until the
            // drone removes itself; it may leave some other way meanwhile (its chunk unloading).
            OLD_DRIFT.put(outbox.shell(), Vec3.ZERO);
        }
        try {
            Optional<BodyHost> host = BodyHost.restore(level, outbox.at(), outbox.shell(), outbox.epoch(), body.get(), player.getUUID());
            if (host.isEmpty()) {
                return false;
            }
            Vec3 old = OLD_DRIFT.remove(outbox.shell());
            // What was a wreck when it was last seen is one again: a crash doesn't mend it.
            if (outbox.made()) {
                host.get().setRole(HostRole.WRECK);
                // It moves as its old copy did: a shell scrapped or killed, or a wreck standing still, stays still, and a main body's drifting
                // wreck keeps its way, when that copy is loaded anywhere in this level at the look (or went earlier this session). With no
                // old copy seen it drifts: a main body's wreck or an undocked frame's has most often never reached the disk then. A shell
                // scrapped before any save drifts too, and so does a drifting wreck whose saved copy is not loaded at the look, in a new way
                // (docs/known-issues/L124.md).
                moveAsBefore(host.get(), old);
            } else if (Links.state(player).known(outbox.shell()).filter(LinkState.KnownShell::wrecked).isPresent()) {
                // A main body's wreck and a shell's look the same here, so issued parts stay out of both: a crash never makes parts. A
                // flown drone body's wreck leaves out only its own, as when it was made.
                java.util.function.Predicate<ItemStack> leaveOut = DroneBodies.isDroneBody(body.get().body()) ? DroneBodies::own : IssuedParts::issued;
                Wrecks.make(host.get(), leaveOut);
                // A shell lost while linked left a still wreck, and the old copy is then the shell (or, for a flown drone body, the helper
                // drone) from before the link: still again. A main body's death wreck has a new id, so no old copy, and drifts; so does a
                // lost shell whose copy is not loaded in this level at the look (L124).
                moveAsBefore(host.get(), old);
            }
            LOGGER.info("Shell {} was missing and has been rebuilt from the outbox", outbox.shell());
        } catch (RuntimeException e) {
            LOGGER.error("Shell {} could not be rebuilt: it stays in the outbox", outbox.shell(), e);
        }
        return true;
    }

    /** A rebuilt wreck moves as {@code old}, its old copy's drift, did; with none seen it drifts as a main body's wreck does. */
    private static void moveAsBefore(BodyHost wreck, @javax.annotation.Nullable Vec3 old) {
        if (old == null) {
            Wrecks.setDrifting(wreck);
        } else {
            wreck.setDrift(old);
        }
    }

    /** A helper drone flown and put back, made again from its tag: it was not on disk. Its job goes on from where it is put. */
    private static boolean rebuildDrone(ServerLevel level, LinkState.Outbox outbox, CompoundTag tag) {
        try {
            if (HelperDrone.restore(level, outbox.at(), outbox.shell(), outbox.epoch(), tag).isEmpty()) {
                return false;
            }
            LOGGER.info("Helper Drone {} was missing and has been rebuilt from the outbox", outbox.shell());
        } catch (RuntimeException e) {
            LOGGER.error("Helper Drone {} could not be rebuilt: it stays in the outbox", outbox.shell(), e);
        }
        return true;
    }

    private static void saved(ServerPlayer player, ServerLevel level) {
        LinkState state = Links.state(player);
        LinkState after = state;
        for (LinkState.KnownShell known : state.shells()) {
            if (known.at().dimension() == level.dimension() && level.getEntity(known.shell()) instanceof BodyHost shell) {
                after = Links.noted(after, shell);
            } else if (known.drone() && known.at().dimension() == level.dimension()
                    && level.getEntity(known.shell()) instanceof HelperDrone drone) {
                after = DroneRows.noted(after, drone);
            }
        }
        for (LinkState.Outbox outbox : state.outboxes()) {
            if (outbox.at().dimension() == level.dimension() && there(level, outbox) && outbox.drone().isPresent()) {
                HelperDrone drone = (HelperDrone) level.getEntity(outbox.shell());
                // A drone's outbox ends as a shell's does: through two saves, and its row takes over.
                after = outbox.saved() ? DroneRows.noted(after, drone).withoutOutbox(outbox.shell()) : after.withOutbox(outbox.seenInASave(drone.position()));
            } else if (outbox.at().dimension() == level.dimension() && there(level, outbox)) {
                BodyHost shell = (BodyHost) level.getEntity(outbox.shell());
                Vec3 now = shell.position();
                // A save from before the list has an outbox and no entry: the entry takes over from the outbox here.
                after = outbox.saved() ? Links.noted(after, shell).withoutOutbox(outbox.shell()) : after.withOutbox(outbox.seenInASave(now));
            }
        }
        if (after != state) {
            player.setData(ModAttachments.LINK, after);
        }
    }
}
