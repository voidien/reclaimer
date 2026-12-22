package com.voidreclaimer.link;

import com.mojang.logging.LogUtils;
import com.voidreclaimer.Config;
import com.voidreclaimer.body.BodySplit;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.api.event.BodySeparationEvent;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.MainBodyWreckedEvent;
import com.voidreclaimer.api.event.ShellLinkEvent;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.core.BackupCores;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.mixin.MinecraftServerStorageAccessor;
import com.voidreclaimer.core.DeathMarker;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.BlockPos;
import java.util.HashMap;
import java.util.Map;
import com.voidreclaimer.network.DeathShellsPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.station.StationMath;
import com.voidreclaimer.tether.TetherData;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.helper.DroneIndex;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorLogic;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.SpawnHandler;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

/**
 * Moves a mind between bodies. This is a swap, not a remote camera: flight, tools and the HUD all need the player to be the body,
 * so the player goes to the shell and takes it on.
 *
 * <p>Each move is one transaction, and at every step each body is somewhere that survives. Everything that can refuse is asked
 * before anything changes. The main body is on record in {@link LinkState} before the player's own copy is overwritten, and a
 * shell is on record in the outbox before it is put back. If wearing a body throws, which an addon's listener can make it do, the
 * move is undone. It ends by saving the player file, the one store of record while linked.
 *
 * <p>Asked for from a command or a packet, a move runs between ticks ({@link #onServerTick}), never inside an entity's own tick.
 * A request holds ids, not objects: by the time it runs the player may have logged out or died.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Links {
    /** How a move ended. Only {@link #LINKED} (a hop's too), {@link #WOKEN} and {@link #NEW_SHELL} changed anything. */
    public enum Result {
        LINKED, WOKEN,
        /**
         * The body flown was lost while the main body in the link can't be read: it is a wreck (or gone for good), and the player goes on,
         * still linked, in a new starter shell beside it (the owner's answer on row n1121b-lost-unreadable-home, 2026-12-03).
         */
        NEW_SHELL,
        /** Already in a shell: wake first. */
        ALREADY_LINKED,
        NOT_LINKED,
        /** A body came apart: its other half is a shell now. */
        SEPARATED,
        /** The two halves of a body are one again. */
        REJOINED,
        /** A body of a kind that doesn't come apart. */
        NO_HALF,
        /** The other half is too far off to join. */
        NO_HALF_NEAR,
        /** A part fitted while the halves were apart is where the other half goes. */
        PARTS_IN_THE_WAY,
        /** The whole body would not fit where the other half stands parked, so they stay apart. */
        NO_ROOM,
        /** Gone, dying, or not a shell at all. */
        NOT_A_SHELL,
        /**
         * A helper drone carrying a stack that can't be read (a gone mod's item): a body has no slot to put it in, so it stays a drone
         * (the owner's idea n1117e-drone-results; it said {@link #NOT_A_SHELL} before).
         */
        CARGO_UNREADABLE,
        NOT_YOURS,
        /** The player may not go there, for instance a locked dimension. */
        CANNOT_REACH,
        /** The main body's tag cannot be read: the player stays in the shell and the tag stays in the player file. */
        HOME_UNREADABLE,
        /** The player logged out or died before the move ran. */
        PLAYER_GONE,
        /** Its chunks were read, and it is not where the list says. */
        NOT_FOUND,
        /** Its chunks took too long to load. */
        TIMED_OUT,
        /** A link is on its way already. */
        WAITING,
        /** A wake is on its way already (a Leave Shell, a lost signal, a lost body), so a hop is refused. */
        WAKING,
        /** The seat's signal does not reach the shell. */
        OUT_OF_RANGE,
        /** A hop needs a link from a seat that stands at a station (a Station Core, or an Anchor's share). */
        NOT_AT_STATION,
        /** A hop to the shell the player is in already. */
        SAME_SHELL,
        /** A body docked into its parked frame as its core (the modular body, {@link Docks}). */
        DOCKED,
        /** A docked body left its frame, which is a parked shell again. */
        UNDOCKED,
        /** Nothing is docked in this body. */
        NOT_DOCKED,
        /** That frame does not take a body of this kind as its core ({@code Chassis.docks}). */
        WRONG_FRAME,
        /** The frame is too far off to dock into ({@code link.dockReach}, box to box), or in another level. */
        FRAME_TOO_FAR,
        /** The body moves too fast against its frame to dock ({@code link.dockMostSpeed}). */
        SPEEDS_DIFFER,
        /** The body's core can't run the frame's parts (the Modular Body page, row {@code n1119k-body-tier}). */
        CORE_TOO_WEAK,
        /**
         * One body docks into one frame for now: the frame holds a docked body already (one that can't be read too), or this body does. The
         * save holds chains (a Drone in a Mech in a Frigate); docking them is not built yet.
         */
        ONE_DOCK,
        /** The player climbed out of the main body into this one, which is the main body now ({@link Climbs}). */
        CLIMBED,
        /** Something is docked in one of the two bodies, and a frame left behind would lose what its dock keeps for it. */
        BODY_DOCKED,
        /** The player sits in or on something: a body can't be left in a seat. */
        RIDING,
        /** The body is too far off to climb into ({@code link.dockReach}, box to box), or in another level. */
        BODY_TOO_FAR,
        /** The two bodies move too fast against each other to climb ({@code link.dockMostSpeed}). */
        BODY_MOVING,
        /** Aboard a moving ship with nothing to hold the body left behind ({@link Climbs}): the ship would fly on without it. */
        WOULD_DRIFT_OFF,
        /** An addon said no ({@link ShellLinkEvent.Pre}, {@code BodyDockEvent}, {@code BodySwapEvent.Pre}). */
        CANCELLED,
        /** Something threw part way, and the move was undone. */
        FAILED;

        /** What the player reads of it, {@code link.void_reclaimer.result.<name>}. */
        public Component text() {
            return Component.translatable("link.void_reclaimer.result." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    /**
     * A link or a wake to make at the end of the tick. No shell means a wake, and {@code end} says why; {@code gone} for a shell lost for
     * good, which leaves no wreck. {@code hop} goes to the shell from the one the player is in ({@link #hop}). A loss names the body it
     * is for ({@code lostShell} at link number {@code lostEpoch}): one that finds the player in another body by then does nothing.
     */
    private record Move(UUID player, @Nullable ResourceKey<Level> shellLevel, @Nullable UUID shell, @Nullable UUID seat, ShellLinkEvent.Reason end, boolean gone, boolean hop,
                        @Nullable UUID lostShell, long lostEpoch, Consumer<Result> then) {
        Move(UUID player, @Nullable ResourceKey<Level> shellLevel, @Nullable UUID shell, @Nullable UUID seat, ShellLinkEvent.Reason end, boolean gone, boolean hop,
             Consumer<Result> then) {
            this(player, shellLevel, shell, seat, end, gone, hop, null, 0L, then);
        }
    }

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Queue<Move> MOVES = new ArrayDeque<>();
    /** The shells whose failed wake has been logged, so one that dies every tick is one line. */
    private static final LostShellLog LOST_LOGGED = new LostShellLog();
    /** Who picked a shell on the death screen. Lives on the server thread. */
    private static final Map<UUID, UUID> WAKE_CHOICES = new HashMap<>();
    /** The link number of a wreck that has never been a shell. */
    static final long FIRST_EPOCH = 1L;

    private Links() {}

    public static LinkState state(ServerPlayer player) {
        return player.getData(ModAttachments.LINK);
    }

    /** Whether a link of {@code player}'s is on its way: its shell is being looked for, or it runs at the end of this tick. */
    static boolean linkOnItsWay(ServerPlayer player) {
        return ShellReach.linking(player) || MOVES.stream().anyMatch(move -> move.player().equals(player.getUUID()) && move.shell() != null);
    }

    /** Asks for {@link #link} at the end of this tick; {@code then} hears how it went. */
    public static void requestLink(ServerPlayer player, BodyHost shell, Consumer<Result> then) {
        requestLink(player, shell, null, then);
    }

    /** {@link #requestLink(ServerPlayer, BodyHost, Consumer)} from the Uplink Seat with id {@code seat}, if any. */
    static void requestLink(ServerPlayer player, BodyHost shell, @Nullable UUID seat, Consumer<Result> then) {
        MOVES.add(new Move(player.getUUID(), shell.level().dimension(), shell.getUUID(), seat, ShellLinkEvent.Reason.LEFT, false, false, then));
    }

    /** Asks for a link to one of the player's helper drones at the end of this tick (drone takeover): see {@link #link(ServerPlayer, HelperDrone)}. */
    public static void requestLink(ServerPlayer player, HelperDrone drone, Consumer<Result> then) {
        requestLink(player, drone, null, then);
    }

    /** {@link #requestLink(ServerPlayer, HelperDrone, Consumer)} from the Uplink Seat with id {@code seat}, if any. */
    static void requestLink(ServerPlayer player, HelperDrone drone, @Nullable UUID seat, Consumer<Result> then) {
        MOVES.add(new Move(player.getUUID(), drone.level().dimension(), drone.getUUID(), seat, ShellLinkEvent.Reason.LEFT, false, false, then));
    }

    /** Asks for {@link #hop} at the end of this tick; {@code then} hears how it went. */
    static void requestHop(ServerPlayer player, BodyHost shell, Consumer<Result> then) {
        MOVES.add(new Move(player.getUUID(), shell.level().dimension(), shell.getUUID(), null, ShellLinkEvent.Reason.LEFT, false, true, then));
    }

    /** Asks for {@link #hop(ServerPlayer, HelperDrone)} at the end of this tick; {@code then} hears how it went. */
    static void requestHop(ServerPlayer player, HelperDrone drone, Consumer<Result> then) {
        MOVES.add(new Move(player.getUUID(), drone.level().dimension(), drone.getUUID(), null, ShellLinkEvent.Reason.LEFT, false, true, then));
    }

    /** Asks for {@link #hop} to a shell anywhere, by the player's list of shells, from the shell they are in: see {@link ShellReach}. */
    public static void requestHop(ServerPlayer player, UUID shell, Consumer<Result> then) {
        ShellReach.requestHop(player, shell, then);
    }

    /** Asks for {@link #link} to a shell anywhere, by the player's list of shells: see {@link ShellReach}. */
    public static void requestLink(ServerPlayer player, UUID shell, Consumer<Result> then) {
        ShellReach.request(player, shell, then);
    }

    /** {@link #requestLink(ServerPlayer, UUID, Consumer)} from the Uplink Seat with id {@code seat}. */
    static void requestLink(ServerPlayer player, UUID shell, UUID seat, Consumer<Result> then) {
        ShellReach.request(player, shell, seat, then);
    }

    /** Asks for {@link #wake} at the end of this tick; {@code then} hears how it went. */
    public static void requestWake(ServerPlayer player, Consumer<Result> then) {
        requestWake(player, ShellLinkEvent.Reason.LEFT, then);
    }

    /** {@link #requestWake(ServerPlayer, Consumer)} for {@code why}, which {@link ShellLinkEvent.Ended} reports. */
    static void requestWake(ServerPlayer player, ShellLinkEvent.Reason why, Consumer<Result> then) {
        MOVES.add(new Move(player.getUUID(), null, null, null, why, false, false, then));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        for (Move move = MOVES.poll(); move != null; move = MOVES.poll()) {
            move.then().accept(run(event.getServer(), move));
        }
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.LINK_MOVES, started);
    }

    /**
     * Two copies of a shell meet: a crash left one on disk from before a link, and both chunks have loaded. A level holds one entity
     * per id and refuses the second with only a warning, and the chunk of a refused copy then saves without it. So the older copy
     * has to give way here, whichever came first. An older arrival needs nothing: the level refuses it. This asks nothing of the
     * owner, who may be away. Last in line, because a listener after this one could cancel the arrival with the older copy already
     * gone. A copy in a chunk on its way out cannot be seen here; see {@link #replaced} for why that costs a rollback at worst.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof BodyHost arriving && event.getLevel() instanceof ServerLevel level
                && level.getEntity(arriving.getUUID()) instanceof BodyHost held && held != arriving && arriving.epoch() > held.epoch()) {
            LOGGER.info("Shell {}: the copy with link number {} gives way to the one with {}", held.getUUID(), held.epoch(), arriving.epoch());
            held.discard();
        }
    }

    /**
     * A body dying around the player is not the player dying: the mind goes home, and the shell becomes a wreck, or is gone for good
     * when what killed it leaves none ({@code #void_reclaimer:leaves_no_wreck}, a black hole's edge). Cancelled at HIGH, before the
     * mod's other listeners (an addon at HIGHEST hears it first and may stop it), so no items fall, no death marker is set and
     * no Backup Core charge is spent. The move waits for the end of the tick,
     * as every move does, and the health keeps the body standing until then. With a main body in the link that can't be read, the mind
     * goes on in a new starter shell instead of home ({@link Result#NEW_SHELL}), so a body is never left standing at 1 health.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && state(player).linked()) {
            event.setCanceled(true);
            player.setHealth(1f);
            boolean gone = event.getSource().is(ModTags.LEAVES_NO_WRECK);
            LinkState.Link flown = state(player).link().orElseThrow();
            UUID shell = flown.shell();
            // For the body hit now: a second loss queued this tick (two lethal hits, or a black hole's damage, which passes the cooldown)
            // finds the player gone on in a new starter shell, and must not lose that one too.
            MOVES.add(new Move(player.getUUID(), null, null, null, ShellLinkEvent.Reason.BODY_LOST, gone, false, shell, flown.epoch(), result -> {
                if (result == Result.WOKEN) {
                    LOST_LOGGED.forget(player.getUUID());
                    player.displayClientMessage(Component.translatable(gone ? "message.void_reclaimer.link.gone" : "message.void_reclaimer.link.lost"), false);
                } else if (result == Result.NEW_SHELL) {
                    LOST_LOGGED.forget(player.getUUID());
                    player.displayClientMessage(Component.translatable(gone ? GONE_NEW_SHELL : besideWreck(player, shell) ? LOST_NEW_SHELL : LOST_NEW_SHELL_AWAY), false);
                } else if (result != Result.NOT_LINKED && LOST_LOGGED.first(player.getUUID(), shell)) {
                    // Still in the shell, so whatever killed it kills it again next tick (a black hole's edge): one line for the shell.
                    LOGGER.warn("{} lost shell {} and could not wake: {} (said once for this shell)", player.getScoreboardName(), shell, result);
                }
            }));
        }
    }

    /**
     * Last in line, so a mod that cancels the death loses nothing. With the game rule that keeps inventories, the body is kept too.
     * What kills it the way a black hole's edge does ({@code #void_reclaimer:leaves_no_wreck}) leaves no wreck.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onMainBodyDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isSpectator()) {
            boolean gone = false;
            int wreckStacks = 0;
            if (!player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
                if (event.getSource().is(ModTags.LEAVES_NO_WRECK)) {
                    loseForGood(player);
                    gone = true;
                } else {
                    wreckStacks = leaveWreck(player);
                }
            }
            WAKE_CHOICES.remove(player.getUUID());
            // The new body is on the player by now (startOver), so its slots are what the way back to the wreck is flown with.
            PacketDistributor.sendToPlayer(player, new DeathShellsPayload(deathRows(player), gone, wreckStacks,
                    com.voidreclaimer.body.InventoryLock.openSlots(player)));
        }
    }

    /**
     * The shells the death screen offers to wake in: shells only, no wreck and no old copy. A drone is left out (the owner's answer
     * {@code n1117g-drone-death-list}): a tiny body with one slot and no tools, far from home, is a trap; a seat or the Uplink key offers it.
     */
    public static List<ShellRow> deathRows(ServerPlayer player) {
        return Signal.rowsWakingAt(player, shellWakePlace(player)).stream()
                .filter(row -> !row.drone() && !ShellRow.WRECK.equals(row.status()) && !row.recoverable()).toList();
    }

    /**
     * Where a shell chosen on the death screen starts its link from: the deep space spawn the player wakes at with no Backup Core chosen
     * ({@link SpawnHandler}), their own respawn point there if they have one, else the world's. A shell out of reach from there is not woken
     * in ({@link #onRespawn}), so the death screen reads each shell's reach from here, not from where the body died.
     */
    static LinkState.Place shellWakePlace(ServerPlayer player) {
        BlockPos own = player.getRespawnPosition();
        Vec3 at = own != null && player.getRespawnDimension() == ModDimensions.DEEP_SPACE ? Vec3.atBottomCenterOf(own) : SpawnHandler.spawnPosition();
        return new LinkState.Place(ModDimensions.DEEP_SPACE, at, 0f, 0f);
    }

    /**
     * The death screen's choice: wake in this shell, or nowhere special. It only lasts until the respawn, so it isn't saved. A drone is
     * not a choice there ({@link #deathRows}), so one a client names counts as none.
     */
    public static void chooseWake(ServerPlayer player, Optional<UUID> shell) {
        shell.filter(id -> state(player).known(id).filter(known -> !known.drone()).isPresent())
                .ifPresentOrElse(id -> WAKE_CHOICES.put(player.getUUID(), id), () -> WAKE_CHOICES.remove(player.getUUID()));
    }

    /** The shell {@code player} chose on the death screen to wake in, if any, until the respawn takes it. */
    public static Optional<UUID> wakeChoice(ServerPlayer player) {
        return Optional.ofNullable(WAKE_CHOICES.get(player.getUUID()));
    }

    /**
     * A shell is a link like any other, so the player has a body to come back to: the new one, where it respawned. Like any other link it
     * needs the signal: a shell out of the network's range from where the player woke stays where it is, or dying would be a free trip
     * to any shell. The new body is no seat, so it gets no seat's charge while away.
     */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        UUID shell = WAKE_CHOICES.remove(event.getEntity().getUUID());
        if (shell != null && event.getEntity() instanceof ServerPlayer player) {
            Optional<LinkState.Place> at = state(player).known(shell).map(LinkState.KnownShell::at);
            if (at.isPresent() && !Signal.read(player.server, place(player), at.get()).reachable()) {
                player.displayClientMessage(Component.translatable("message.void_reclaimer.respawn.shell_out_of_range"), false);
                return;
            }
            requestLink(player, shell, result -> {
                if (result != Result.LINKED) {
                    LOGGER.warn("{} chose to wake in shell {} and could not: {}", player.getScoreboardName(), shell, result);
                    player.displayClientMessage(Component.translatable("message.void_reclaimer.respawn.shell_failed"), false);
                }
            });
        }
    }

    /**
     * The main body stays where it died as a wreck, with everything it carried and was built from, and what it paid into the Replicator
     * queue. The player goes on in a new starter body. The order is {@link #wake}'s, and for the same reason: the player file and the
     * chunk save apart, so the body is in the outbox before it leaves the player, and a crash at any point leaves it in one place.
     *
     * @return the stacks the wreck holds, for the death screen's line; 0 when the body could not be saved or its wreck is not in the world yet
     */
    private static int leaveWreck(ServerPlayer player) {
        LinkState state = state(player);
        // A dead player's open menu throws its crafting grid on the floor, and a living one's puts it back in the inventory.
        player.setHealth(1f);
        BodySnapshot taken = BodySnapshot.take(player);
        player.setHealth(0f);
        ReplicatorLogic.Lost queued = Replicator.leftBy(player, Optional.empty());
        BodySnapshot body = taken.withPending(queued.items());
        CompoundTag tag = saved(body, player);
        if (tag == null) {
            return 0;
        }
        UUID id = UUID.randomUUID();
        LinkState.Place at = inWorld(player.serverLevel(), place(player));
        player.setData(ModAttachments.LINK, state.withOutbox(new LinkState.Outbox(id, FIRST_EPOCH, tag, at, false))
                .withKnown(new LinkState.KnownShell(id, FIRST_EPOCH, at, true, false)));
        Optional<BodyHost> wreck = restored(player.serverLevel(), at, id, FIRST_EPOCH, body, player);
        wreck.ifPresent(host -> {
            Outboxes.settled(id);
            Wrecks.make(host, true);
            Wrecks.setDrifting(host);
        });
        DeathMarker.point(player, id, GlobalPos.of(at.dimension(), BlockPos.containing(at.position())));
        Replicator.settle(player, queued);
        startOver(player);
        saveNow(player.server);
        tell(new MainBodyWreckedEvent(player, id));
        return wreck.map(host -> host.items().size()).orElse(0);
    }

    /**
     * The main body is gone for good, with everything it carried and was built from: no wreck, no outbox, no new death marker. What it
     * paid into the Replicator queue goes with it, and the dust comes back as at any death. Nothing goes anywhere, so there is no save
     * order to keep: a crash before the save below is a death that did not happen yet, as in vanilla.
     */
    private static void loseForGood(ServerPlayer player) {
        // A dead player's open menu throws its crafting grid on the floor, and a living one's puts it back in the inventory, to go with the
        // rest. A full inventory would still drop what doesn't fit, so vanilla's grids are emptied first; another mod's grid comes back.
        player.setHealth(1f);
        player.containerMenu.setCarried(net.minecraft.world.item.ItemStack.EMPTY);
        player.inventoryMenu.clearCraftingContent();
        if (player.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu crafting) {
            crafting.clearCraftingContent();
        }
        player.closeContainer();
        player.setHealth(0f);
        Replicator.settle(player, Replicator.leftBy(player, Optional.empty()));
        startOver(player);
        saveNow(player.server);
        tell(new com.voidreclaimer.api.event.MainBodyGoneEvent(player));
    }

    /** The player goes on in a new starter body, with an empty inventory, no tether and a full charge, and nothing docked. */
    private static void startOver(ServerPlayer player) {
        player.getInventory().clearContent();
        player.setData(ModAttachments.LINK, state(player).withoutDocks());
        player.setData(ModAttachments.TETHER, TetherData.NONE);
        // The wreck has the dust that waited in the old body, and its name.
        LeftDust.set(player, com.voidreclaimer.dust.DustData.EMPTY);
        player.removeData(ModAttachments.BODY_NAME);
        // A new starter body, under the next issue number: parts of the old one put away before this don't fit it (body.IssuedParts).
        com.voidreclaimer.body.IssuedParts.issueStarter(player);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
    }

    /**
     * The separation key. A whole body comes apart, and the half that leaves is an ordinary shell with no item, there on the spot. A body
     * with its half near joins it, from either side: from the half that is flown, the mind goes home first.
     */
    public static Result separate(ServerPlayer player) {
        if (!present(player)) {
            return Result.PLAYER_GONE;
        }
        LinkState state = state(player);
        if (state.linked()) {
            return joinFromTheHalf(player, state.link().get());
        }
        BodyData body = Bodies.data(player);
        Optional<Chassis> half = Bodies.half(player.registryAccess(), body);
        if (half.isEmpty()) {
            return Result.NO_HALF;
        }
        if (BodySplit.canSplit(body, half.get())) {
            return split(player, state, half.get());
        }
        return nearestHalf(player, half.get()).map(shell -> join(player, shell)).orElse(Result.NO_HALF_NEAR);
    }

    /**
     * The same order as {@link #leaveWreck}, and for the same reason: the half is in the outbox before it leaves the player, so a crash at
     * any point leaves it in one place. The half goes out with no items: the cargo stays with the player, in slots that stay locked if the
     * storage left with the half. Health and energy are shared out so that joining up again gives back what there was.
     */
    private static Result split(ServerPlayer player, LinkState state, Chassis half) {
        if (NeoForge.EVENT_BUS.post(new BodySeparationEvent.Apart(player)).isCanceled()) {
            return Result.CANCELLED;
        }
        BodySnapshot.take(player);
        BodySplit.Parts parts = BodySplit.split(Bodies.data(player), half);
        var stats = Bodies.preview(parts.half(), player.registryAccess()).stats();
        float healthShare = player.getHealth() / player.getMaxHealth();
        float energy = player.getData(ModAttachments.ENERGY).energy();
        // Each half's share of the charge is its share of the stores: with a core on each half (a Titan's neck has its own), what each core held.
        float kept = Bodies.preview(parts.rest(), player.registryAccess()).stats().energyCapacity();
        float stores = kept + stats.energyCapacity();
        float given = stores > 0f ? energy * stats.energyCapacity() / stores : 0f;
        BodySnapshot leaving = new BodySnapshot(parts.half(), new EnergyData(given, stats.energyCapacity(), false), TetherData.NONE, new net.minecraft.nbt.ListTag(), 0,
                healthShare * stats.maxHealth(), new net.minecraft.nbt.ListTag());
        CompoundTag tag = saved(leaving, player);
        if (tag == null) {
            return Result.FAILED;
        }
        UUID id = UUID.randomUUID();
        com.voidreclaimer.body.BodyHeading heading = com.voidreclaimer.body.BodyTurning.of(player);
        LinkState.Place here = place(player);
        LinkState.Place at = inWorld(player.serverLevel(), new LinkState.Place(here.dimension(), here.position(), heading.yaw(), heading.pitch()));
        player.setData(ModAttachments.LINK, state.withOutbox(new LinkState.Outbox(id, FIRST_EPOCH, tag, at, false))
                .withKnown(new LinkState.KnownShell(id, FIRST_EPOCH, at, false, false).withRelays(RangeModule.carries(leaving) && Energy.canPowerSystems(player))));
        restored(player.serverLevel(), at, id, FIRST_EPOCH, leaving, player).ifPresent(host -> Outboxes.settled(id));
        Bodies.store(player, parts.rest());
        player.setHealth(healthShare * player.getMaxHealth());
        EnergyData left = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(Math.min(left.energy(), energy - given), left.capacity(), left.lowPower()), true);
        saveNow(player.server);
        return Result.SEPARATED;
    }

    /** The nearest half of {@code player}'s that fits {@code half}'s place, in reach. */
    private static Optional<BodyHost> nearestHalf(ServerPlayer player, Chassis half) {
        double range = Config.LINK_REJOIN_RANGE.get();
        return player.serverLevel().getEntitiesOfClass(BodyHost.class, player.getBoundingBox().inflate(range), host -> host.role() == HostRole.SHELL
                        && player.getUUID().equals(host.owner()) && !host.isDeadOrDying() && !stale(host) && Bodies.view(host).chassis().equals(half) && host.distanceTo(player) <= range)
                .stream().min(java.util.Comparator.comparingDouble(host -> host.distanceToSqr(player)));
    }

    /** {@code player} flies a half: home, if the rest of the body is in reach, and then together. */
    private static Result joinFromTheHalf(ServerPlayer player, LinkState.Link link) {
        Chassis half = Bodies.view(player).chassis();
        if (half.halfOf().isEmpty()) {
            return Result.ALREADY_LINKED;
        }
        // All before the wake: a key that can't join must leave the player flying.
        Optional<BodySnapshot> home = BodySnapshot.load(link.home(), player.registryAccess());
        boolean near = link.from().dimension().equals(player.level().dimension()) && link.from().position().distanceTo(player.position()) <= Config.LINK_REJOIN_RANGE.get();
        if (!near || home.flatMap(body -> Bodies.half(player.registryAccess(), body.body())).filter(half::equals).isEmpty()) {
            return Result.NO_HALF_NEAR;
        }
        if (!BodySplit.canJoin(home.get().body(), Bodies.data(player))) {
            return Result.PARTS_IN_THE_WAY;
        }
        Result woken = wake(player);
        if (woken != Result.WOKEN) {
            return woken;
        }
        return player.serverLevel().getEntity(link.shell()) instanceof BodyHost shell ? join(player, shell) : Result.NOT_FOUND;
    }

    /**
     * Takes {@code shell} back into the body. The list says the shell is gone in the same write that puts its parts on the player, and the
     * player's file is saved first, so an old copy of the shell left on disk by a crash gives way ({@link #replaced}). What the half carried
     * waits among the body's parts. A half parked on a deck gives the whole its place there, still parked (the owner's answer
     * {@code n1117f-titan-join-place}); where the whole wouldn't fit, they stay apart.
     */
    private static Result join(ServerPlayer player, BodyHost shell) {
        BodySnapshot half = BodySnapshot.of(shell);
        if (!BodySplit.canJoin(Bodies.data(player), half.body())) {
            return Result.PARTS_IN_THE_WAY;
        }
        // A frame with a body docked in it runs on the docked core, which must run the half's parts too, as at a dock (Docks.dock).
        BodyData whole = BodySplit.join(Bodies.data(player), half.body());
        if (whole.docked() != null && !com.voidreclaimer.body.BodyRules.coreRuns(Bodies.preview(whole, player.registryAccess()).stats().coreTier(), whole)) {
            return Result.CORE_TOO_WEAK;
        }
        com.voidreclaimer.space.hold.Hold halfHold = com.voidreclaimer.space.hold.Holds.of(shell);
        Vec3 spot = null;
        if (halfHold != null && halfHold.big()) {
            spot = com.voidreclaimer.space.hold.Holds.parkSpotFor(shell,
                    Bodies.preview(BodySplit.join(Bodies.data(player), half.body()), player.registryAccess()));
            if (spot == null) {
                return Result.NO_ROOM;
            }
        }
        if (NeoForge.EVENT_BUS.post(new BodySeparationEvent.Together(player, shell.getUUID())).isCanceled()) {
            return Result.CANCELLED;
        }
        BodySnapshot.take(player);
        com.voidreclaimer.registry.ModCodecs.Kept<net.minecraft.world.item.ItemStack> carried = half.stacks(player.registryAccess());
        BodyData joined = BodySplit.join(Bodies.data(player), half.body()).plusPending(carried.read()).plusUnreadPending(carried.unread());
        float health = player.getHealth() + half.health();
        LinkState state = state(player);
        LinkState.KnownShell known = state.known(shell.getUUID()).orElseGet(() -> seen(shell));
        player.setData(ModAttachments.LINK, state.withoutOutbox(shell.getUUID()).withKnown(known.destroyed()));
        Bodies.store(player, joined);
        LeftDust.set(player, LeftDust.in(player).plus(half.leftDust()));
        LeftDust.pour(player, player);
        player.setHealth(Math.min(health, player.getMaxHealth()));
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(Math.min(energy.capacity(), energy.energy() + half.energy().energy()), energy.capacity(), energy.lowPower()), true);
        if (spot != null) {
            // Before the half goes, whose hold it takes; and before the save, so the player file has the whole where it stands.
            parkInPlaceOf(player, shell, spot);
        }
        shell.discard();
        saveNow(player.server);
        return Result.REJOINED;
    }

    /**
     * {@link com.voidreclaimer.space.hold.Holds#parkInPlaceOf} for a dock, an undock or a join, no faster over the deck than a dock's
     * speeds may differ ({@code link.dockMostSpeed}). It tells addons in the middle of the move, with the list and the outbox written and
     * the bodies not yet settled, so a hold listener that throws counts as one that refuses (as {@link #restored} contains a throw): logged,
     * and {@code entity} is left free where the throw found it. Let through, it left the move half done: a frame in the world and the
     * outbox while the player still wore it, and the next undock made a second one (the reviewer of {@code undock-moving-deck}).
     */
    static boolean parkInPlaceOf(Entity entity, Entity parked, Vec3 spot) {
        try {
            return com.voidreclaimer.space.hold.Holds.parkInPlaceOf(entity, parked, spot, Config.LINK_DOCK_MOST_SPEED.get() / 20.0);
        } catch (RuntimeException e) {
            LOGGER.error("A hold listener threw as {} was parked in the place of {}", entity.getUUID(), parked.getUUID(), e);
            return false;
        }
    }

    /** {@code place}, or the nearest spot in the world if a body fell out of the bottom of it: a wreck has to be somewhere it can be reached. */
    static LinkState.Place inWorld(ServerLevel level, LinkState.Place place) {
        Vec3 at = place.position();
        return at.y >= level.getMinBuildHeight() ? place : new LinkState.Place(place.dimension(), new Vec3(at.x, level.getMinBuildHeight(), at.z), place.yaw(), place.pitch());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        MOVES.clear();
        WAKE_CHOICES.clear();
        LOST_LOGGED.clear();
    }

    private static Result run(MinecraftServer server, Move move) {
        ServerPlayer player = server.getPlayerList().getPlayer(move.player());
        if (player == null) {
            return Result.PLAYER_GONE;
        }
        if (move.shell() == null) {
            return wake(player, move.end(), move.gone(), move.lostShell(), move.lostEpoch());
        }
        ServerLevel level = server.getLevel(move.shellLevel());
        Entity body = level == null ? null : level.getEntity(move.shell());
        if (body instanceof HelperDrone drone) {
            return move.hop() ? hop(player, drone) : link(player, drone, move.seat());
        }
        if (!(body instanceof BodyHost shell)) {
            return Result.NOT_A_SHELL;
        }
        return move.hop() ? hop(player, shell) : link(player, shell, move.seat());
    }

    /** Puts {@code player} in {@code shell}. The main body goes into the player file and the shell leaves the world. */
    public static Result link(ServerPlayer player, BodyHost shell) {
        return link(player, shell, null);
    }

    private static Result link(ServerPlayer player, BodyHost shell, @Nullable UUID seat) {
        LinkState state = state(player);
        if (!present(player)) {
            return Result.PLAYER_GONE;
        }
        if (state.linked()) {
            return Result.ALREADY_LINKED;
        }
        if (shell.isRemoved() || shell.isDeadOrDying() || shell.role() != HostRole.SHELL || stale(shell)) {
            return Result.NOT_A_SHELL;
        }
        if (!player.getUUID().equals(shell.owner())) {
            return Result.NOT_YOURS;
        }
        ServerLevel there = (ServerLevel) shell.level();
        if (!mayEnter(player, there)) {
            return Result.CANNOT_REACH;
        }
        if (refused(player, shell.getUUID(), false)) {
            return Result.CANCELLED;
        }
        // A listener that linked the player meanwhile put the main body in that link: this one must not write over it.
        if (state(player).linked()) {
            return Result.ALREADY_LINKED;
        }
        LinkState.Place from = place(player);
        ServerLevel here = player.serverLevel();
        float homeDust = Bodies.stats(player).dustCapacity();
        BodySnapshot home = BodySnapshot.take(player);
        CompoundTag homeTag = saved(home, player);
        if (homeTag == null) {
            return Result.FAILED;
        }
        BodySnapshot body = BodySnapshot.of(shell);
        if (!arrive(player, there, shell.position(), shell.getYRot(), shell.getXRot())) {
            return Result.CANNOT_REACH;
        }
        // Read again: a listener of an event on the way (the travel event, ShellLinkEvent.Pre, the teleport's own) may have changed the
        // list since, freeing a clip an outbox's body held, and the write below must not undo it (as Docks.part reads again). The
        // bodies' snapshots were taken before the teleport, so a change the teleport's event makes to them is not read (known issue
        // link-teleport-second-travel-event).
        state = state(player);
        // An old copy can be linked to when the outbox cannot be read, and the list must not go back with it.
        long epoch = Math.max(shell.epoch(), state.known(shell.getUUID()).map(LinkState.KnownShell::epoch).orElse(0L)) + 1;
        player.setData(ModAttachments.LINK, state.withoutOutbox(shell.getUUID()).withLink(new LinkState.Link(shell.getUUID(), epoch, homeTag, from, Optional.ofNullable(seat), player.server.overworld().getGameTime()))
                .withKnown(new LinkState.KnownShell(shell.getUUID(), epoch, place(shell), false, false)));
        if (!wear(player, body)) {
            boolean restored = wear(player, home);
            arrive(player, here, from.position(), from.yaw(), from.pitch());
            if (restored) {
                player.setData(ModAttachments.LINK, state);
            } else {
                // The link stays, so the main body is not lost, and so does the shell: it must not count as a copy left from before it.
                shell.setEpoch(epoch);
            }
            return Result.FAILED;
        }
        setHomeDust(player, homeDust);
        UUID id = shell.getUUID();
        HeldOn heldOn = HeldOn.of(shell);
        shell.discard();
        settle(player);
        standOnItsShip(player, heldOn);
        saveNow(player.server);
        tell(new ShellLinkEvent.Started(player, id, false));
        return Result.LINKED;
    }

    /**
     * Puts {@code player} in one of their helper drones (drone takeover; the owner's answer {@code n1117d-drone-entity}): a link as to a
     * shell, the drone's body worn ({@link DroneBodies}) and its whole tag in the link, which every way out makes it again from. The drone
     * leaves the world, so its job waits. The row and the link take a new number first, so the drone's own end keeps the row, and a copy
     * a crash leaves on disk gives way ({@link DroneRows#replaced}).
     */
    public static Result link(ServerPlayer player, HelperDrone drone) {
        return link(player, drone, null);
    }

    private static Result link(ServerPlayer player, HelperDrone drone, @Nullable UUID seat) {
        LinkState state = state(player);
        if (!present(player)) {
            return Result.PLAYER_GONE;
        }
        if (state.linked()) {
            return Result.ALREADY_LINKED;
        }
        if (drone.isRemoved() || DroneRows.stale(drone)) {
            return Result.NOT_A_SHELL;
        }
        // A stack that can't be read has no slot in a body to go in: such a drone stays a drone.
        if (drone.unreadCargo().isPresent()) {
            return Result.CARGO_UNREADABLE;
        }
        if (!player.getUUID().equals(drone.owner())) {
            return Result.NOT_YOURS;
        }
        ServerLevel there = (ServerLevel) drone.level();
        if (!mayEnter(player, there)) {
            return Result.CANNOT_REACH;
        }
        UUID id = drone.getUUID();
        if (refused(player, id, true)) {
            return Result.CANCELLED;
        }
        // As for a shell: a listener that linked the player meanwhile holds the main body in that link.
        if (state(player).linked()) {
            return Result.ALREADY_LINKED;
        }
        LinkState.Place from = place(player);
        ServerLevel here = player.serverLevel();
        float homeDust = Bodies.stats(player).dustCapacity();
        BodySnapshot home = BodySnapshot.take(player);
        CompoundTag homeTag = saved(home, player);
        if (homeTag == null) {
            return Result.FAILED;
        }
        BodySnapshot body = DroneBodies.of(drone, player.registryAccess());
        CompoundTag droneTag = drone.saveWithoutId(new CompoundTag());
        // Its stack is in slot 0 now, and every way out reads it from there: a second copy here would only be counted twice.
        droneTag.remove("carried");
        LinkState.Place at = place(drone);
        if (!arrive(player, there, drone.position(), drone.getYRot(), drone.getXRot())) {
            return Result.CANNOT_REACH;
        }
        // Read again, as for a shell: a listener on the way may have changed the list since.
        state = state(player);
        long epoch = Math.max(drone.linkEpoch(), state.known(id).map(LinkState.KnownShell::epoch).orElse(0L)) + 1;
        player.setData(ModAttachments.LINK, state.withoutOutbox(id).withLink(new LinkState.Link(id, epoch, homeTag, from, Optional.ofNullable(seat),
                player.server.overworld().getGameTime(), false, 0L, Optional.of(droneTag))).withKnown(LinkState.KnownShell.drone(id, epoch, at)));
        if (!wear(player, body)) {
            boolean restored = wear(player, home);
            arrive(player, here, from.position(), from.yaw(), from.pitch());
            if (restored) {
                player.setData(ModAttachments.LINK, state);
            } else {
                // The link stays, so the main body is not lost, and its tag is the drone's copy of record: the wake makes it again.
                drone.discard();
            }
            return Result.FAILED;
        }
        setHomeDust(player, homeDust);
        drone.discard();
        settle(player);
        saveNow(player.server);
        tell(new ShellLinkEvent.Started(player, id, true));
        return Result.LINKED;
    }

    /** Whether {@code link} may hop: it came from a seat, the seat still stands, and it is at a station (a Station Core, or an Anchor's share). */
    static boolean mayHop(MinecraftServer server, LinkState.Link link) {
        return link.seat().isPresent() && link.seatEnd() == 0L && stationShare(server, link.from()) > 0.0;
    }

    /**
     * Takes {@code player} straight from the shell they are in to {@code shell}, without waking: a perk of a seat at a station (the owner's
     * picks of 2026-11-16, the Antenna page). It costs nothing. One move: the shell left is put back where it was, dormant, with a wake's
     * save order (on record in the outbox before it is in the world), and the new one is taken with a link's. The main body stays in the
     * seat, so the link keeps its start, seat and charge. Its signal is read from the seat, as every link's is.
     *
     * <p>A drone body left (drone takeover 2c) is put back as a drone, as a wake puts it back ({@link DroneBodies#back}): its stack in
     * slot 0 and the energy left go into the drone, its outbox holds the drone's tag, and anything else it held goes into the main body
     * in the link, as pending items, in the same player-file save. When that main body can't be read, anything else goes into the shell
     * taken instead, as its pending items (the owner's answer of 2026-11-19, row {@code n1117h-stuck-drone-body}: a player in a drone body
     * could neither wake nor hop out, and the body's locked slots kept them from dropping what it held); the main body's tag is kept as it
     * was. A hop on to another drone is still refused then: a drone body has no room for them.
     */
    public static Result hop(ServerPlayer player, BodyHost shell) {
        return hop(player, shell, null);
    }

    /**
     * {@link #hop(ServerPlayer, BodyHost)} to one of the player's helper drones (drone takeover 2c): the drone is taken as a link takes it
     * ({@link #link(ServerPlayer, HelperDrone)}), its whole tag in the link, its body worn and its row at a new number.
     */
    public static Result hop(ServerPlayer player, HelperDrone drone) {
        return hop(player, null, drone);
    }

    /** The hop to {@code shell} or to {@code drone}, whichever is given. */
    private static Result hop(ServerPlayer player, @Nullable BodyHost shell, @Nullable HelperDrone drone) {
        Entity target = shell != null ? shell : drone;
        UUID id = target.getUUID();
        LinkState state = state(player);
        if (!present(player)) {
            return Result.PLAYER_GONE;
        }
        Optional<LinkState.Link> found = state.link();
        if (found.isEmpty()) {
            return Result.NOT_LINKED;
        }
        LinkState.Link asked = found.get();
        if (asked.shell().equals(id)) {
            return Result.SAME_SHELL;
        }
        if (!mayHop(player.server, asked)) {
            return Result.NOT_AT_STATION;
        }
        // A wake waiting behind this move is for the shell the player is in now: a lost body's above all, which must not land on the next one.
        if (MOVES.stream().anyMatch(move -> move.player().equals(player.getUUID()) && move.shell() == null)) {
            return Result.WAKING;
        }
        if (shell != null ? shell.isRemoved() || shell.isDeadOrDying() || shell.role() != HostRole.SHELL || stale(shell)
                : drone.isRemoved() || DroneRows.stale(drone)) {
            return Result.NOT_A_SHELL;
        }
        // A drone whose stack can't be read has no slot in a body to put it in, as for a link.
        if (drone != null && drone.unreadCargo().isPresent()) {
            return Result.CARGO_UNREADABLE;
        }
        if (!player.getUUID().equals(shell != null ? shell.owner() : drone.owner())) {
            return Result.NOT_YOURS;
        }
        ServerLevel there = (ServerLevel) target.level();
        if (!mayEnter(player, there)) {
            return Result.CANNOT_REACH;
        }
        // The list first, so a body carried off since the level last saved passes the signal on from where it is, not where it was.
        if (shell != null) {
            note(shell);
        } else {
            DroneRows.note(drone);
        }
        if (!Signal.read(player.server, asked.from(), place(target)).reachable()) {
            return Result.OUT_OF_RANGE;
        }
        // From a drone body, what else it held goes into the main body in the link. One that can't be read sends it into the shell taken
        // instead (n1117h-stuck-drone-body); to another drone, which has no room for it, the hop is refused here, before anyone is asked
        // or anything changes, as the wake is.
        Optional<BodySnapshot> homeBody = asked.flyingADrone() ? BodySnapshot.load(asked.home(), player.registryAccess()) : Optional.empty();
        boolean homeUnread = asked.flyingADrone() && homeBody.isEmpty();
        if (homeUnread && shell == null) {
            return Result.HOME_UNREADABLE;
        }
        if (refused(player, id, drone != null)) {
            return Result.CANCELLED;
        }
        // Read again, the link with it: a listener of an event on the way may have changed the list since, or freed a clip in the main
        // body's tag, and the writes below must not undo it (as Docks.part reads again). One that ended or replaced the link refuses the
        // hop, before anything moves.
        state = state(player);
        LinkState.Link link = state.link().filter(now -> now.shell().equals(asked.shell()) && now.epoch() == asked.epoch()).orElse(null);
        if (link == null) {
            return Result.CANCELLED;
        }
        // And what the listener may have changed of the rest: the seat (broken, its end set) and a wake asked meanwhile (a body it
        // killed), as at the start.
        if (!mayHop(player.server, link)) {
            return Result.NOT_AT_STATION;
        }
        if (MOVES.stream().anyMatch(move -> move.player().equals(player.getUUID()) && move.shell() == null)) {
            return Result.WAKING;
        }
        if (!link.home().equals(asked.home())) {
            homeBody = link.flyingADrone() ? BodySnapshot.load(link.home(), player.registryAccess()) : Optional.empty();
            homeUnread = link.flyingADrone() && homeBody.isEmpty();
            if (homeUnread && shell == null) {
                return Result.HOME_UNREADABLE;
            }
        }
        LinkState.Place at = place(player);
        ServerLevel left = player.serverLevel();
        HeldOn leftOn = HeldOn.of(player);
        BodySnapshot taken = BodySnapshot.take(player);
        DroneBodies.Back back = link.drone().map(tag -> DroneBodies.back(tag, taken, link.epoch(), at.dimension(), player.registryAccess())).orElse(null);
        // A drone's outbox holds the drone's tag, and what else its body held goes to the main body: its body would be a second copy of those.
        CompoundTag takenTag = back != null ? new CompoundTag() : saved(taken, player);
        if (takenTag == null) {
            return Result.FAILED;
        }
        CompoundTag home = link.home();
        if (back != null && homeBody.isPresent() && !(back.home().isEmpty() && back.homeUnread().isEmpty())) {
            home = saved(homeBody.get().withPending(back.home()).withUnreadPending(back.homeUnread()), player);
            if (home == null) {
                return Result.FAILED;
            }
        }
        BodySnapshot body;
        Optional<CompoundTag> droneTag = Optional.empty();
        if (shell != null) {
            body = BodySnapshot.of(shell);
            if (back != null && homeUnread) {
                body = body.withPending(back.home()).withUnreadPending(back.homeUnread());
            }
        } else {
            body = DroneBodies.of(drone, player.registryAccess());
            CompoundTag tag = drone.saveWithoutId(new CompoundTag());
            // Its stack is in slot 0 now, and every way out reads it from there, as for a link.
            tag.remove("carried");
            droneTag = Optional.of(tag);
        }
        LinkState.Place targetAt = place(target);
        if (!arrive(player, there, target.position(), target.getYRot(), target.getXRot())) {
            return Result.CANNOT_REACH;
        }
        LinkState.Outbox outbox = new LinkState.Outbox(link.shell(), link.epoch(), takenTag, at, false, false,
                back == null ? Optional.empty() : Optional.of(back.drone()));
        player.setData(ModAttachments.LINK, state.withOutbox(outbox));
        Optional<BodyHost> put = Optional.empty();
        Optional<HelperDrone> putDrone = Optional.empty();
        if (back != null) {
            putDrone = droneBack(left, at, link, back.drone());
        } else {
            put = putBack(left, at, link, taken, player);
        }
        if (put.isEmpty() && putDrone.isEmpty()) {
            LOGGER.warn("Body {} could not be put back in the world yet: it stays in the outbox", link.shell());
        }
        // An old copy can be linked to when the outbox cannot be read, and the list must not go back with it.
        long epoch = Math.max(shell != null ? shell.epoch() : drone.linkEpoch(), state.known(id).map(LinkState.KnownShell::epoch).orElse(0L)) + 1;
        LinkState.KnownShell leftRow = back != null ? LinkState.KnownShell.drone(link.shell(), link.epoch(), at)
                : new LinkState.KnownShell(link.shell(), link.epoch(), at, false, false).withRelays(RangeModule.carries(taken));
        LinkState.KnownShell takenRow = shell != null ? new LinkState.KnownShell(id, epoch, targetAt, false, false) : LinkState.KnownShell.drone(id, epoch, targetAt);
        player.setData(ModAttachments.LINK, state.withOutbox(outbox).withoutOutbox(id).withLink(link.withShell(id, epoch, home, droneTag))
                .withKnown(leftRow).withKnown(takenRow));
        if (!wear(player, body)) {
            put.ifPresent(BodyHost::discard);
            putDrone.ifPresent(HelperDrone::discard);
            wear(player, taken);
            arrive(player, left, at.position(), at.yaw(), at.pitch());
            player.setData(ModAttachments.LINK, state);
            return Result.FAILED;
        }
        put.ifPresent(host -> Outboxes.settled(host.getUUID()));
        put.ifPresent(host -> movesWithItsShip(host, leftOn));
        putDrone.ifPresent(again -> Outboxes.settled(again.getUUID()));
        // The row and the link have the new number, so a drone's end here keeps its row ({@link DroneRows#forget}).
        HeldOn heldOn = HeldOn.of(target);
        target.discard();
        settle(player);
        standOnItsShip(player, heldOn);
        saveNow(player.server);
        tell(new ShellLinkEvent.Hopped(player, id, drone != null, link.shell(), link.flyingADrone()));
        return Result.LINKED;
    }

    /** Brings {@code player} back to the main body, and puts the shell back in the world where they were. */
    public static Result wake(ServerPlayer player) {
        return wake(player, ShellLinkEvent.Reason.LEFT, false, null, 0L);
    }

    /**
     * Wakes the main body. A shell lost ({@code BODY_LOST}) becomes a wreck where it was, with what it carried; one lost for good
     * ({@code gone}) is not put back at all, and the list marks it gone, so an old copy of it on the disk is left over too.
     *
     * <p>A body lost while the main body in the link can't be read goes the same way, but the mind does not go home: it goes on, still
     * linked, in a new starter shell ({@link Result#NEW_SHELL}; the owner's answer on row n1121b-lost-unreadable-home, 2026-12-03). Beside
     * the wreck, where the body was lost; one gone for good leaves no wreck, and what took it would take the new shell too, so that one
     * (and one whose wreck lies in a black hole's reach) starts where a wake would have gone, the first such place outside every black hole's reach ({@link #clearOfBlackHoles}), and a
     * second new shell within a second of the last starts at the spawn: neither can be taken again and again. Before this the death was
     * cancelled and the wake refused, so the body stood at 1 health and every hit did it again. The main body's tag stays in the link as
     * it was, for a wake once it is mended. A loss for a body the player is no longer in ({@code lostShell} at {@code lostEpoch}, from
     * {@link #onDeath}) does nothing.
     */
    private static Result wake(ServerPlayer player, ShellLinkEvent.Reason why, boolean gone, @Nullable UUID lostShell, long lostEpoch) {
        boolean lost = why == ShellLinkEvent.Reason.BODY_LOST || gone;
        LinkState state = state(player);
        if (!present(player)) {
            return Result.PLAYER_GONE;
        }
        Optional<LinkState.Link> found = state.link();
        if (found.isEmpty()) {
            return Result.NOT_LINKED;
        }
        LinkState.Link asked = found.get();
        if (lostShell != null && (!asked.shell().equals(lostShell) || asked.epoch() != lostEpoch)) {
            // Lost already: the player went on in another body (a new starter shell), or home, by an earlier move this tick.
            return Result.NOT_LINKED;
        }
        Optional<BodySnapshot> home = BodySnapshot.load(asked.home(), player.registryAccess());
        boolean starter = lost && home.isEmpty();
        if (home.isEmpty() && !starter) {
            return Result.HOME_UNREADABLE;
        }
        Long lastStarter = STARTERS_MADE.get(player.getUUID());
        boolean again = starter && lastStarter != null && player.server.getTickCount() - lastStarter < STARTER_AGAIN_TICKS;
        // A starter shell stands beside its wreck unless that spot lies in a black hole's reach, where it could not climb out.
        LinkState.Place lostAt = starter ? inWorld(player.serverLevel(), place(player)) : null;
        LinkState.Place point = !starter ? wakePoint(player, asked, home.get())
                : again ? reachableSpawn(player)
                : gone || !clearOfBlackHoles(player.server, lostAt) ? clearOfBlackHoles(player, asked)
                : lostAt;
        if (point == null) {
            return Result.CANNOT_REACH;
        }
        // Read again, the link with it: the travel event a wake to another level asks may have a listener that changed the list, or freed
        // a clip in the main body's tag, and neither the body worn nor the writes below may undo it (as Docks.part reads again). One that
        // ended the link has woken the player already; one that replaced it leaves the player where they are.
        state = state(player);
        LinkState.Link link = state.link().filter(now -> now.shell().equals(asked.shell()) && now.epoch() == asked.epoch()).orElse(null);
        if (link == null) {
            return state.linked() ? Result.FAILED : Result.NOT_LINKED;
        }
        if (!link.home().equals(asked.home())) {
            home = BodySnapshot.load(link.home(), player.registryAccess());
            // One that can be read now still goes on in the new shell, as asked: the wake is there once that is done.
            if (home.isEmpty() && !starter) {
                return Result.HOME_UNREADABLE;
            }
        }
        ServerLevel target = player.server.getLevel(point.dimension());
        // A starter shell beside the wreck and the wreck stand together, both raised to the world's bottom if the body fell out of it.
        LinkState.Place at = starter ? lostAt : place(player);
        ServerLevel shellLevel = player.serverLevel();
        HeldOn leftOn = starter ? null : HeldOn.of(player);
        BodySnapshot taken = BodySnapshot.take(player);
        // A lost shell keeps what it paid into the Replicator queue. They go in its snapshot, so they are in the outbox before the job
        // ends: a crash at any point leaves them in one place or the other. The job ends with the wake, below.
        ReplicatorLogic.Lost queued = lost ? Replicator.leftBy(player, Optional.of(link.shell())) : ReplicatorLogic.Lost.nothing(Replicator.data(player), player.getData(ModAttachments.DUST));
        BodySnapshot body = taken.withPending(queued.items());
        // A drone body leaves its drone, all else it held going home with the player; one lost leaves a wreck holding the drone instead.
        Optional<CompoundTag> droneTag = link.drone();
        DroneBodies.Back back = droneTag.isPresent() && !lost
                ? DroneBodies.back(droneTag.get(), body, link.epoch(), at.dimension(), player.registryAccess()) : null;
        if (droneTag.isPresent() && lost && !gone) {
            body = DroneBodies.wreck(droneTag.get(), body, link.epoch(), shellLevel);
        }
        // A shell gone for good has no copy to keep: nothing is put back, so nothing needs saving. A drone's outbox holds the drone's tag,
        // and what else its body held goes home: its body would be a second copy of those.
        CompoundTag bodyTag = gone ? null : back != null ? new CompoundTag() : saved(body, player);
        if (bodyTag == null && !gone) {
            return Result.FAILED;
        }
        if (!arrive(player, target, point.position(), point.yaw(), point.pitch())) {
            return Result.CANNOT_REACH;
        }
        LinkState.Outbox outbox = gone ? null : new LinkState.Outbox(link.shell(), link.epoch(), bodyTag, at, false, false,
                back == null ? Optional.empty() : Optional.of(back.drone()));
        Optional<BodyHost> shell = Optional.empty();
        Optional<HelperDrone> drone = Optional.empty();
        if (outbox != null) {
            player.setData(ModAttachments.LINK, state.withOutbox(outbox));
            if (back != null) {
                drone = droneBack(shellLevel, at, link, back.drone());
            } else {
                shell = putBack(shellLevel, at, link, body, player);
            }
            if (shell.isEmpty() && drone.isEmpty()) {
                LOGGER.warn("Body {} could not be put back in the world yet: it stays in the outbox", link.shell());
            }
        }
        BodySnapshot homeBody = starter ? starterShell(player) : charged(player, home.get(), link);
        if (back != null) {
            homeBody = homeBody.withPending(back.home()).withUnreadPending(back.homeUnread());
        }
        if (!wear(player, homeBody)) {
            shell.ifPresent(BodyHost::discard);
            drone.ifPresent(HelperDrone::discard);
            wear(player, taken);
            arrive(player, shellLevel, at.position(), at.yaw(), at.pitch());
            player.setData(ModAttachments.LINK, state);
            return Result.FAILED;
        }
        shell.ifPresent(host -> {
            Outboxes.settled(host.getUUID());
            if (!lost) {
                movesWithItsShip(host, leftOn);
            }
            if (lost) {
                // A drone body's own parts are only its look: its wreck leaves them out, and keeps all it held. A new starter shell's
                // own parts go too, whatever the body: Wrecks.make leaves out what is built of IssuedParts.ofStarterShell.
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> leaveOut = droneTag.isPresent() ? DroneBodies::own : null;
                Wrecks.make(host, leaveOut);
            }
        });
        drone.ifPresent(put -> Outboxes.settled(put.getUUID()));
        if (droneTag.isPresent() && lost) {
            // A drone body lost or gone ends the drone for good: its wreck holds it as an item, and no entity with its id comes back.
            DroneIndex.forget(player.server, link.shell(), link.epoch());
        }
        Replicator.settle(player, queued);
        LinkState after;
        if (outbox == null) {
            DeathMarker.clear(player, link.shell());
            after = state.withoutOutbox(link.shell()).withoutLink()
                    .withKnown(new LinkState.KnownShell(link.shell(), link.epoch(), at, false, true, Optional.empty(), false, false, droneTag.isPresent()));
        } else if (back != null) {
            after = state.withOutbox(outbox).withoutLink().withKnown(LinkState.KnownShell.drone(link.shell(), link.epoch(), at));
        } else if (droneTag.isPresent()) {
            // A lost drone body's wreck is a wreck on the list, even one the level would not take yet: the outbox brings it back as one.
            after = state.withOutbox(outbox).withoutLink().withKnown(new LinkState.KnownShell(link.shell(), link.epoch(), at, true, false));
        } else {
            // A lost shell that the level would not take comes back from the outbox as a shell, not a wreck.
            boolean wrecked = lost && shell.isPresent();
            after = state.withOutbox(outbox).withoutLink()
                    .withKnown(new LinkState.KnownShell(link.shell(), link.epoch(), at, wrecked, false).withRelays(RangeModule.carries(body)));
        }
        if (starter) {
            // The link goes on from the same seat with the same main body's tag, to the new shell, which is on the list as any shell is.
            UUID fresh = UUID.randomUUID();
            player.setData(ModAttachments.LINK, after.withLink(link.withShell(fresh, FIRST_EPOCH, link.home(), Optional.empty()))
                    .withKnown(new LinkState.KnownShell(fresh, FIRST_EPOCH, place(player), false, false)));
            settle(player);
            saveNow(player.server);
            STARTERS_MADE.put(player.getUUID(), (long) player.server.getTickCount());
            HomeReadout.refresh(player);
            tell(new ShellLinkEvent.Hopped(player, fresh, false, link.shell(), link.flyingADrone(), true, gone));
            return Result.NEW_SHELL;
        }
        player.setData(ModAttachments.LINK, after);
        setHomeDust(player, DustData.NOT_LINKED);
        settle(player);
        saveNow(player.server);
        toldSeatLost(player, link);
        tell(new ShellLinkEvent.Ended(player, link.shell(), why, gone, link.flyingADrone()));
        // Last: it asks the hold event, and a listener that throws must not stop the save or the end being told. A hold writes no level data.
        BodyUplink.standAboard(player, link);
        return Result.WOKEN;
    }

    /**
     * Where the main body wakes: where it was left, which a seat aboard a ship keeps current; else a listed Backup Core, with no
     * charge spent, because this is not a death; else the spawn. A dimension that is gone or locked gets past the first, and so does a
     * place a black hole would take the body from ({@link #mayWakeAtStart}); a core inside a black hole's edge is passed over too
     * ({@link #insideAnEdge}). The spawn lies clear of every black hole (none is placed within its clearance), so it stays the last resort,
     * as a respawn's is: nothing the player owns is lost to a wake, and a wake never leaves the player with nowhere to go. The edge is
     * read at the main body's middle as well as its feet ({@code home}'s size), as {@code BlackHoleEdge} reads it.
     */
    @Nullable
    private static LinkState.Place wakePoint(ServerPlayer player, LinkState.Link link, BodySnapshot home) {
        double middle = Bodies.preview(home.body(), player.registryAccess()).stats().scale() * MIDDLE_PER_SCALE;
        if (reachable(player, link.from()) && mayWakeAtStart(player.server, link, middle)) {
            return link.from();
        }
        for (LinkState.Place core : BackupCores.wakePlaces(player)) {
            if (reachable(player, core) && !insideAnEdge(player.server, core, middle)) {
                return core;
            }
        }
        return reachableSpawn(player);
    }

    /** How far a body's middle is above its feet for each unit of its scale ({@code generic.scale}): half a player's height. */
    private static final double MIDDLE_PER_SCALE = 0.9;

    /**
     * How far round the main body's start a vessel is looked for ({@link #heldStill}): a seat's start is the free spot beside the seat
     * ({@code Tether.freeSpotNear}), which can lie just past its vessel's box.
     */
    private static final double VESSEL_NEAR = 3.0;

    /**
     * Whether the main body may wake where it was left ({@code link.from()}): never inside a black hole's edge, which takes it at its first
     * tick, gone for good ({@code BlackHoleEdge}; feet or middle, {@code middle} blocks over them); and inside a black hole's reach only while
     * the seat it was left at still stands and nothing there moves under it ({@link #heldStill}): a station worked beside a black hole, which
     * the player parked there and its Anchor holds. With no seat, or one lost (broken, torn off by the inner band, or aboard a vessel the
     * edge took, which {@code BlackHoleShips} tells it), nothing holds it there: a seat aboard a ship the edge took leaves its last place at
     * the edge, where the pull would drag a body woken at rest in at once. A seat aboard a vessel no Anchor holds, falling through the
     * pull, still stands, but the vessel can cross the edge a tick after the wake with the body standing on it. The wake goes on to a
     * Backup Core or the spawn instead (the owner's answer for a new starter shell on L123 leaned on; row n1203s-wake-reach).
     */
    static boolean mayWakeAtStart(MinecraftServer server, LinkState.Link link, double middle) {
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = nearestHole(server, link.from());
        if (hole == null) {
            return true;
        }
        if (insideEdge(hole, link.from().position(), middle)) {
            return false;
        }
        return hole.centre().distanceTo(link.from().position()) > hole.reach()
                || link.seat().isPresent() && link.seatEnd() == 0L && heldStill(server.getLevel(link.from().dimension()), link);
    }

    /**
     * Whether nothing moves under the main body where it was left: no vessel at its start, and the vessel it was left aboard through its own
     * Uplink, if loaded, are any but vessels a Station Anchor holds this second, every stop paid in full (what counts as held round a black
     * hole, the owner's answer n1129d-bh5-held-partial). A seat on blocks of the world stands still; a vessel not loaded can't be read and is
     * taken as it was left.
     */
    private static boolean heldStill(@Nullable ServerLevel level, LinkState.Link link) {
        if (level == null) {
            return true;
        }
        List<dev.ryanhcode.sable.sublevel.SubLevel> vessels = new ArrayList<>();
        link.aboard().map(aboard -> com.voidreclaimer.space.hold.Holds.ship(level, aboard.ship())).ifPresent(vessels::add);
        Vec3 at = link.from().position();
        var container = dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        if (container != null) {
            for (dev.ryanhcode.sable.sublevel.ServerSubLevel vessel : container.getAllSubLevels()) {
                if (under(vessel, at)) {
                    vessels.add(vessel);
                }
            }
        }
        for (dev.ryanhcode.sable.sublevel.SubLevel vessel : vessels) {
            if (vessel instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel ship && !ship.isRemoved()
                    && !(com.voidreclaimer.station.AnchorHold.holdsNow(level, ship) && com.voidreclaimer.station.AnchorHold.paidInFull(level, ship))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether {@code at} lies within {@link #VESSEL_NEAR} of {@code vessel}'s blocks, read in its own coordinates from its plot's box (set
     * as it is made, where its box in the world is first worked out at its next physics step).
     */
    private static boolean under(dev.ryanhcode.sable.sublevel.SubLevel vessel, Vec3 at) {
        Vec3 local = vessel.logicalPose().transformPositionInverse(at);
        dev.ryanhcode.sable.companion.math.BoundingBox3ic box = vessel.getPlot().getBoundingBox();
        return local.x >= box.minX() - VESSEL_NEAR && local.x <= box.maxX() + 1 + VESSEL_NEAR
                && local.y >= box.minY() - VESSEL_NEAR && local.y <= box.maxY() + 1 + VESSEL_NEAR
                && local.z >= box.minZ() - VESSEL_NEAR && local.z <= box.maxZ() + 1 + VESSEL_NEAR;
    }

    /** Whether {@code place} lies inside the edge of the black hole nearest it, feet or middle ({@code middle} blocks over them), where a body is taken at its first tick. */
    static boolean insideAnEdge(MinecraftServer server, LinkState.Place place, double middle) {
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = nearestHole(server, place);
        return hole != null && insideEdge(hole, place.position(), middle);
    }

    private static boolean insideEdge(com.voidreclaimer.blackhole.BlackHoles.Hole hole, Vec3 feet, double middle) {
        return Math.min(hole.centre().distanceTo(feet), hole.centre().distanceTo(feet.add(0.0, middle, 0.0))) <= hole.edge();
    }

    /** The black hole nearest {@code place}, or null: none there, or its level is gone. */
    @Nullable
    private static com.voidreclaimer.blackhole.BlackHoles.Hole nearestHole(MinecraftServer server, LinkState.Place place) {
        ServerLevel level = server.getLevel(place.dimension());
        Vec3 at = place.position();
        return level == null ? null : com.voidreclaimer.blackhole.BlackHolePull.nearest(level, at.x, at.z);
    }

    /** The main body after its time in a seat. It is not in the world to tick, so this is worked out from the time it took. */
    private static BodySnapshot charged(ServerPlayer player, BodySnapshot home, LinkState.Link link) {
        if (link.seat().isEmpty()) {
            return home;
        }
        double perSecond = seatChargePerSecond(player.server, link);
        long ticks = SeatCharge.ticks(link.since(), link.seatEnd(), player.server.overworld().getGameTime());
        return home.withEnergy(SeatCharge.after(home.energy(), ticks, perSecond));
    }

    /**
     * When each player last went on in a new starter shell, in server ticks: a second within {@link #STARTER_AGAIN_TICKS} starts at the
     * spawn, so what took the last one (a hazard where it stood) cannot take a new one every tick.
     */
    private static final com.voidreclaimer.network.PlayerCache<Long> STARTERS_MADE = com.voidreclaimer.network.PlayerCache.create("new starter shell");
    /** About a second. */
    static final int STARTER_AGAIN_TICKS = 20;

    /** The spawn, where a wake ends when nothing else can be reached, or null when even that can't be. */
    @Nullable
    private static LinkState.Place reachableSpawn(ServerPlayer player) {
        LinkState.Place spawn = new LinkState.Place(ModDimensions.DEEP_SPACE, SpawnHandler.spawnPosition(), 0f, 0f);
        return reachable(player, spawn) ? spawn : null;
    }

    /**
     * Where a new starter shell starts for a body gone for good: the first place a wake would go (the link's start, a listed Backup Core,
     * the spawn) that lies outside every black hole's reach, or null. What took the body may stand at the start (a seat aboard a ship a
     * black hole took), and would take the new shell there at once, and the next, with no end.
     */
    @Nullable
    private static LinkState.Place clearOfBlackHoles(ServerPlayer player, LinkState.Link link) {
        List<LinkState.Place> places = new ArrayList<>();
        places.add(link.from());
        places.addAll(BackupCores.wakePlaces(player));
        places.add(new LinkState.Place(ModDimensions.DEEP_SPACE, SpawnHandler.spawnPosition(), 0f, 0f));
        for (LinkState.Place place : places) {
            if (reachable(player, place) && clearOfBlackHoles(player.server, place)) {
                return place;
            }
        }
        return null;
    }

    /** Whether {@code place} lies outside the reach of the black hole nearest it, or there is none. */
    static boolean clearOfBlackHoles(MinecraftServer server, LinkState.Place place) {
        com.voidreclaimer.blackhole.BlackHoles.Hole hole = nearestHole(server, place);
        return hole == null || hole.centre().distanceTo(place.position()) > hole.reach();
    }

    /** The chat lines for a body lost, or gone for good, while the main body in the link can't be read ({@link Result#NEW_SHELL}). */
    static final String LOST_NEW_SHELL = "message.void_reclaimer.link.lost_new_shell";
    static final String GONE_NEW_SHELL = "message.void_reclaimer.link.gone_new_shell";
    /** The line for a body lost whose new starter shell starts away from the wreck: its spot lay in a black hole's reach, or a second within a second. */
    static final String LOST_NEW_SHELL_AWAY = "message.void_reclaimer.link.lost_new_shell_away";

    /** Whether {@code player} stands on the spot of the wreck {@code lost} left, as its list row has it. */
    static boolean besideWreck(ServerPlayer player, UUID lost) {
        return state(player).known(lost).map(LinkState.KnownShell::at)
                .filter(at -> at.dimension().equals(player.level().dimension()) && at.position().distanceTo(player.position()) < 1.0).isPresent();
    }

    /**
     * A new starter shell, for a mind whose body was lost while its main body can't be read: the starter Drone, full health and charge, an
     * empty hold, no tether. Its parts are issued under the starter issue the player is on now, not a new one: the main body still waiting
     * in the link is of this issue, and its parts must go on fitting it once it is mended ({@code body.IssuedParts}). Each is marked the
     * shell's own ({@link Bodies#starterShell}): when it is lost, they go with it (the owner, 2026-12-03).
     */
    private static BodySnapshot starterShell(ServerPlayer player) {
        com.voidreclaimer.body.BodyData body = Bodies.starterShell(com.voidreclaimer.body.IssuedParts.current(player));
        float capacity = Bodies.preview(body, player.registryAccess()).stats().energyCapacity();
        return new BodySnapshot(body, new EnergyData(capacity, capacity, false), TetherData.NONE, new net.minecraft.nbt.ListTag(), 0, Float.MAX_VALUE,
                new net.minecraft.nbt.ListTag());
    }

    /** The chat line a wake gives when the link's seat was lost while the mind was away (L125). */
    static final String SEAT_LOST = "message.void_reclaimer.link.seat_lost";

    /**
     * The line instead for a body left aboard a vessel through its own Uplink, whose vessel was lost (a black hole's edge took it,
     * {@code BodyUplink.vesselGone}): it had no seat to lose (wake-clear-of-holes-2).
     */
    static final String VESSEL_LOST = "message.void_reclaimer.link.vessel_lost";

    /**
     * Tells {@code player}, woken, that the seat {@code link} was made from went while they were away, and with it the main body's charge
     * ({@link #charged}). Not at the loss itself: a seat a ship takes along is lost and found again within a second ({@link #seatFound}),
     * and so not for a loss that young at the wake either ({@link SeatCharge#toldLost}).
     */
    private static void toldSeatLost(ServerPlayer player, LinkState.Link link) {
        if (link.seat().isPresent() && SeatCharge.toldLost(link.seatEnd(), player.server.overworld().getGameTime())) {
            // A body's own Uplink records the player as its seat (BodyUplink).
            player.displayClientMessage(Component.translatable(link.seat().get().equals(player.getUUID()) ? VESSEL_LOST : SEAT_LOST), false);
        }
    }

    /** The energy a second the seat {@code link} is made from gives its main body: the config's, faster at a station (debug/SeatLinkReadout reads it too). */
    public static double seatChargePerSecond(MinecraftServer server, LinkState.Link link) {
        return Config.LINK_SEAT_CHARGE.get() * StationMath.scaled(Config.LINK_STATION_CHARGE.get(), stationShare(server, link.from()));
    }

    /** How much of a station's seat perks a seat at {@code place} has, 0 to 1: all at a Station Core, a share at an Anchor, none away from one. */
    static double stationShare(MinecraftServer server, LinkState.Place place) {
        ServerLevel level = server.getLevel(place.dimension());
        return level == null ? 0.0 : level.getData(ModAttachments.STATIONS).seatShare(place.position(), Config.STATION_RANGE.get());
    }

    private static boolean reachable(ServerPlayer player, LinkState.Place place) {
        ServerLevel level = player.server.getLevel(place.dimension());
        return level != null && mayEnter(player, level);
    }

    /**
     * The main body has been carried along by a ship, in the level it was left in, and turned with it to {@code yaw} and {@code pitch} (an
     * Uplink's ride, {@link BodyUplink}).
     */
    static void homeCarriedTo(ServerPlayer player, Vec3 position, float yaw, float pitch) {
        LinkState state = state(player);
        state.link().ifPresent(link -> player.setData(ModAttachments.LINK, state.withLink(link.carriedTo(link.from().dimension(), position, yaw, pitch))));
    }

    /**
     * A seat aboard a ship has been carried along, and the main body with it, maybe into another level (the Atmospheric Portal), turned to
     * {@code yaw} and {@code pitch} as the ship turned ({@link UplinkSeatBlockEntity}).
     */
    static void homeCarriedTo(ServerPlayer player, ResourceKey<Level> dimension, Vec3 position, float yaw, float pitch) {
        LinkState state = state(player);
        state.link().ifPresent(link -> player.setData(ModAttachments.LINK, state.withLink(link.carriedTo(dimension, position, yaw, pitch))));
    }

    /** The main body was left on a ship through its own Uplink, at {@code aboard}: from now on the ship carries it ({@link BodyUplink}). */
    static void leftAboard(ServerPlayer player, LinkState.Aboard aboard) {
        LinkState state = state(player);
        state.link().ifPresent(link -> player.setData(ModAttachments.LINK, state.withLink(link.withAboard(Optional.of(aboard)))));
    }

    /** Whether an addon refuses this link. One that throws refuses it: nothing has changed yet, so that costs nothing. */
    private static boolean refused(ServerPlayer player, UUID shell, boolean drone) {
        try {
            return NeoForge.EVENT_BUS.post(new ShellLinkEvent.Pre(player, shell, drone)).isCanceled();
        } catch (RuntimeException e) {
            LOGGER.error("A listener threw before {} could link", player.getScoreboardName(), e);
            return true;
        }
    }

    /** The move is done and saved: an addon that throws now must not take the server down with it. */
    static void tell(net.neoforged.bus.api.Event event) {
        try {
            NeoForge.EVENT_BUS.post(event);
        } catch (RuntimeException e) {
            LOGGER.error("A listener threw after a link changed", e);
        }
    }

    /** A flown drone made again where its body was, from {@code tag}, or empty if the level won't take it or an addon throws: it stays in the outbox then. */
    private static Optional<HelperDrone> droneBack(ServerLevel level, LinkState.Place at, LinkState.Link link, CompoundTag tag) {
        try {
            return HelperDrone.restore(level, at, link.shell(), link.epoch(), tag);
        } catch (RuntimeException e) {
            LOGGER.error("Helper Drone {} could not be put in the world", link.shell(), e);
            return Optional.empty();
        }
    }

    /** A throw is an addon's. The outbox already holds the shell, so a wake goes on without it, as when the level will not take it. */
    private static Optional<BodyHost> putBack(ServerLevel level, LinkState.Place at, LinkState.Link link, BodySnapshot body, ServerPlayer player) {
        return restored(level, at, link.shell(), link.epoch(), body, player);
    }

    /** A body back in the world, or empty if the level won't take it or an addon throws: it stays in the outbox then, and comes back from there. */
    static Optional<BodyHost> restored(ServerLevel level, LinkState.Place at, UUID id, long epoch, BodySnapshot body, ServerPlayer player) {
        try {
            return BodyHost.restore(level, at, id, epoch, body, player.getUUID());
        } catch (RuntimeException e) {
            LOGGER.error("Body {} could not be put in the world", id, e);
            return Optional.empty();
        }
    }

    private static void setHomeDust(ServerPlayer player, float capacity) {
        player.setData(ModAttachments.HOME_DUST_CAPACITY, capacity);
    }

    /** What ends a move: the player's state on disk, in both places a server reads it from. */
    /** Writes {@code level}'s saved data and waits until it is on the disk: a save alone only queues it. For something rare that must not be lost. */
    public static void saveLevelDataNow(ServerLevel level) {
        level.getDataStorage().save();
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
    }

    /** Writes every player's file now, and singleplayer's owner in level.dat too: for a change to a link that must outlive a crash. */
    public static void saveNow(MinecraftServer server) {
        server.getPlayerList().saveAll();
        // Singleplayer loads its owner from level.dat, which only an autosave or a quit writes, not the player file.
        CompoundTag host = server.getPlayerList().getSingleplayerData();
        if (host != null) {
            ((MinecraftServerStorageAccessor) server).void_reclaimer$storageSource().saveDataTag(server.registryAccess(), server.getWorldData(), host);
        }
    }

    /**
     * The seat {@code player} is linked from has gone from its place (broken, or taken by a ship, which a seat that is found again
     * undoes within a second): the main body stops charging as of now. A body uplink's link loses its seat (the player's own id) when the
     * vessel it was left aboard is gone ({@link BodyUplink#vesselGone}). Time 0 means the seat stands, so a loss at the very first tick is
     * put at 1. Whether a link was changed: the caller saves it when it must outlive a crash.
     */
    static boolean seatLost(ServerPlayer player) {
        return seatLostAt(player, SeatCharge.lostAt(player.server.overworld().getGameTime()));
    }

    /**
     * {@link #seatLost} at game time {@code at} (not 0), for a player away when the seat went, told at their login ({@link SeatsAway}).
     * Whether a link was changed.
     */
    static boolean seatLostAt(ServerPlayer player, long at) {
        LinkState state = state(player);
        Optional<LinkState.Link> link = state.link().filter(found -> found.seat().isPresent());
        link.ifPresent(found -> player.setData(ModAttachments.LINK, state.withLink(found.withSeatEnd(at))));
        return link.isPresent();
    }

    /** The seat {@code player} is linked from stands: if it was thought lost it was only moved, and its charge goes on as if it never left. */
    static void seatFound(ServerPlayer player) {
        LinkState state = state(player);
        state.link().filter(link -> link.seatEnd() != 0L)
                .ifPresent(link -> player.setData(ModAttachments.LINK, state.withLink(link.withSeatEnd(0L))));
    }

    /** What the seat {@code player} is linked from says of its Ion Shield Upgrade. A seat that has unloaded stays as it last said. */
    static void seatShielded(ServerPlayer player, boolean shielded) {
        LinkState state = state(player);
        state.link().filter(link -> link.shielded() != shielded)
                .ifPresent(link -> player.setData(ModAttachments.LINK, state.withLink(link.withShielded(shielded))));
    }

    /**
     * {@code wreck} has been salvaged in part. The items that left are in a player file, which is saved now, and the wreck's chunk is not, so a
     * crash would bring back a copy with them still in it, whether from the outbox or from the chunk's last save. So a salvage makes a new
     * generation of the wreck: a chunk's copy is older than the outbox, and the outbox holds what's left. The body stays with it, for the size
     * and the look, marked as made, or making a wreck of it again would count the parts twice. A shell scrapped by its owner is the same
     * case the other way round: the list that says wreck is saved at once, and the chunk still holds the shell.
     */
    static void salvaged(BodyHost wreck) {
        ServerPlayer owner = owner(wreck);
        if (owner == null) {
            return;
        }
        wreck.setEpoch(wreck.epoch() + 1);
        CompoundTag tag = saved(BodySnapshot.of(wreck), owner, "A wreck could not be saved, so {}'s outbox does not hold it as a wreck");
        if (tag != null) {
            owner.setData(ModAttachments.LINK, state(owner).withOutbox(new LinkState.Outbox(wreck.getUUID(), wreck.epoch(), tag, place(wreck), false, true)).withKnown(seen(wreck)));
            Outboxes.settled(wreck.getUUID());
        }
    }

    /**
     * A shell put in the world from no one's hand: its copy goes in the outbox, on the disk, so that it comes back if a crash takes the world's copy.
     * The owner has to be here for that. It takes the link's own promise, so it needs no look this session.
     */
    public static void landed(BodyHost shell) {
        ServerPlayer owner = owner(shell);
        if (owner == null) {
            return;
        }
        CompoundTag tag = saved(BodySnapshot.of(shell), owner, "A shell could not be saved, so {}'s new shell has no copy in the outbox");
        if (tag != null) {
            owner.setData(ModAttachments.LINK, state(owner).withOutbox(new LinkState.Outbox(shell.getUUID(), shell.epoch(), tag, place(shell), false)));
            Outboxes.settled(shell.getUUID());
            saveNow(owner.server);
        }
    }

    /** A shell destroyed for good: nothing is to bring it back. An old copy is not the shell, so its end changes nothing. */
    static void destroyed(BodyHost shell) {
        ServerPlayer owner = owner(shell);
        if (owner != null && !older(state(owner), shell)) {
            DeathMarker.clear(owner, shell.getUUID());
            LinkState state = state(owner);
            LinkState.KnownShell known = state.known(shell.getUUID()).orElseGet(() -> seen(shell));
            owner.setData(ModAttachments.LINK, state.withoutOutbox(shell.getUUID()).withKnown(known.destroyed()));
        }
    }

    /** Whether a newer link number than this copy's is on record: the link, the outbox or the list. */
    private static boolean older(LinkState state, BodyHost shell) {
        UUID id = shell.getUUID();
        return state.link().filter(link -> link.shell().equals(id) && link.epoch() > shell.epoch()).isPresent()
                || state.outbox(id).filter(outbox -> outbox.epoch() > shell.epoch()).isPresent()
                || state.known(id).filter(known -> known.epoch() > shell.epoch()).isPresent();
    }

    /** {@code shell} as it stands now, passing the signal on if it is a shell wearing a powered Range Module. */
    static LinkState.KnownShell seen(BodyHost shell) {
        return new LinkState.KnownShell(shell.getUUID(), shell.epoch(), place(shell), shell.role() == HostRole.WRECK, false).withRelays(RangeModule.carries(shell));
    }

    /** Puts {@code shell} on its owner's list, or brings its entry up to date. An old copy says nothing, and neither does a shell that is gone. */
    static void note(BodyHost shell) {
        ServerPlayer owner = owner(shell);
        if (owner != null) {
            LinkState state = state(owner);
            LinkState after = noted(state, shell);
            if (after != state) {
                owner.setData(ModAttachments.LINK, after);
            }
        }
    }

    /** {@code copy} stands refused, so its owner's list says where: if the newer copy is lost, the picker can offer this one. */
    static void noteOldCopy(BodyHost copy) {
        ServerPlayer owner = owner(copy);
        if (owner != null) {
            LinkState state = state(owner);
            Optional<LinkState.Place> here = Optional.of(place(copy));
            state.known(copy.getUUID()).filter(known -> !here.equals(known.oldCopy()))
                    .ifPresent(known -> owner.setData(ModAttachments.LINK, state.withKnown(known.withOldCopy(here))));
        }
    }

    /** A link looked where the list said, and the shell was not there. Recovery is offered only after this, so a healthy shell stays pickable. */
    static void noteMissing(ServerPlayer player, UUID shell) {
        LinkState state = state(player);
        state.known(shell).filter(known -> known.oldCopy().isPresent())
                .ifPresent(known -> player.setData(ModAttachments.LINK, state.withKnown(known.withMissing(true))));
    }

    static void forgetOldCopy(ServerPlayer player, UUID shell) {
        forgetOldCopy(player, shell, false);
    }

    /** The same; {@code lost}: neither copy was found, so it passes the signal on from nowhere. */
    static void forgetOldCopy(ServerPlayer player, UUID shell, boolean lost) {
        LinkState state = state(player);
        state.known(shell).ifPresent(known -> player.setData(ModAttachments.LINK, state.withKnown(known.withOldCopy(Optional.empty()).withMissing(false)
                .withRelays(known.relays() && !lost))));
    }

    /** {@code copy} is the shell now. A number above {@code newest} makes it so, and a lost copy that ever turns up gives way to it. */
    static void recover(ServerPlayer player, BodyHost copy, long newest) {
        copy.setEpoch(newest + 1);
        player.setData(ModAttachments.LINK, state(player).withKnown(seen(copy)));
        saveNow(player.server);
    }

    /** {@code state} with {@code shell} up to date, or {@code state} itself if that changes nothing. */
    static LinkState noted(LinkState state, BodyHost shell) {
        Optional<LinkState.KnownShell> known = state.known(shell.getUUID());
        LinkState.KnownShell now = seen(shell);
        if (known.filter(entry -> entry.gone() || entry.epoch() > shell.epoch() || entry.equals(now)).isPresent()) {
            return state;
        }
        return state.withKnown(now);
    }

    @Nullable
    static ServerPlayer owner(BodyHost shell) {
        return shell.owner() == null ? null : shell.level().getServer().getPlayerList().getPlayer(shell.owner());
    }

    /**
     * Whether this copy of a shell is left over, so it takes no link and gives up nothing: {@link #replaced}, or the outbox has ended
     * and the list says the shell is newer than this. Only a crash leaves such a copy, on disk from before the link. An outbox nobody
     * can read decides alone, because this copy is then the only readable one. With its owner away nobody can tell, and nobody can
     * use it either.
     */
    public static boolean stale(BodyHost shell) {
        ServerPlayer owner = owner(shell);
        if (owner == null) {
            return false;
        }
        LinkState state = state(owner);
        UUID id = shell.getUUID();
        return replaced(owner, state, shell)
                || state.outbox(id).isEmpty() && state.known(id).filter(known -> known.epoch() > shell.epoch()).isPresent();
    }

    /**
     * Whether this copy may remove itself: the newer body is known to exist, or the shell is gone. A list that only says a newer
     * number was seen does not prove that copy still exists: the level refuses a copy it cannot see beside one in an unloading chunk,
     * and that copy is lost at its chunk's next save. So such a copy stays, refused, and gives way when the newer one turns up in its
     * level ({@link #onEntityJoin}). The worst case is then a rollback, not an empty world.
     */
    public static boolean replaced(BodyHost shell) {
        ServerPlayer owner = owner(shell);
        return owner != null && replaced(owner, state(owner), shell);
    }

    private static boolean replaced(ServerPlayer owner, LinkState state, BodyHost shell) {
        UUID id = shell.getUUID();
        if (state.link().filter(link -> link.shell().equals(id) && link.epoch() > shell.epoch()).isPresent()) {
            return true;
        }
        Optional<LinkState.Outbox> outbox = state.outbox(id);
        if (outbox.isPresent()) {
            return outbox.get().epoch() > shell.epoch() && BodySnapshot.load(outbox.get().body(), owner.registryAccess()).isPresent();
        }
        return state.known(id).filter(LinkState.KnownShell::gone).isPresent();
    }

    /** Whether there is still a living player here to move: a stale object or a corpse would take a body with it. */
    static boolean present(ServerPlayer player) {
        return !player.isRemoved() && !player.hasDisconnected() && player.isAlive();
    }

    /** Asked before anything changes. A move inside one dimension needs no one's leave. */
    private static boolean mayEnter(ServerPlayer player, ServerLevel target) {
        return target == player.serverLevel() || CommonHooks.onTravelToDimension(player, target.dimension());
    }

    /** A body as its tag, or null when it can't be saved, which a move stops on: the player stays where they are. */
    @Nullable
    static CompoundTag saved(BodySnapshot body, ServerPlayer player) {
        return saved(body, player, "A body could not be saved, so {} stays where they are");
    }

    /** The same, logging {@code failure} (one {@code {}} for the player's name) for a save that moves no one, such as a scrap. */
    @Nullable
    private static CompoundTag saved(BodySnapshot body, ServerPlayer player, String failure) {
        try {
            return body.save(player.registryAccess());
        } catch (RuntimeException e) {
            LOGGER.error(failure, player.getScoreboardName(), e);
            return null;
        }
    }

    /** Takes the player there; false if they did not get there. A move out of a Helm seat is part of this. */
    static boolean arrive(ServerPlayer player, ServerLevel level, Vec3 position, float yaw, float pitch) {
        player.teleportTo(level, position.x, position.y, position.z, Set.of(), yaw, pitch);
        return player.serverLevel() == level;
    }

    /** Puts a body on the player. An addon's listener can throw from in there, and a move has to survive that. */
    static boolean wear(ServerPlayer player, BodySnapshot body) {
        try {
            body.applyTo(player);
            return true;
        } catch (RuntimeException e) {
            LOGGER.error("A body could not be put on {}", player.getScoreboardName(), e);
            return false;
        }
    }

    static LinkState.Place place(Entity entity) {
        return new LinkState.Place(entity.level().dimension(), entity.position(), entity.getYRot(), entity.getXRot());
    }

    /**
     * What belongs to neither body starts fresh: the speed check, a held recall, a fall. A body arrives at rest: flight runs on the
     * client, so the server has no speed to hand over. Held keys stay, because the client only reports a change.
     */
    static void settle(ServerPlayer player) {
        player.getData(ModAttachments.FLIGHT_TRACKER).clear();
        player.removeData(ModAttachments.RECALL_STATE);
        player.resetFallDistance();
        player.setDeltaMovement(Vec3.ZERO);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    /** The ship and face a body taken over was held on, read before it leaves the world; null for one held by no ship. */
    record HeldOn(UUID ship, net.minecraft.core.Direction up) {
        @Nullable
        static HeldOn of(Entity body) {
            com.voidreclaimer.space.hold.Hold hold = com.voidreclaimer.space.hold.Holds.of(body);
            return hold == null || com.voidreclaimer.space.hold.Holds.isWorld(hold.ship) ? null : new HeldOn(hold.ship, hold.up);
        }
    }

    /**
     * A body taken over (a link or a hop) where a ship held it, by a field or the ship's spin, stands on that ship as it was held, at rest
     * in the ship's frame, as a wake onto a deck does ({@link BodyUplink#standOn}): settled at rest in the world, a moving deck's hold rule
     * took it in at the deck's speed backwards and it slid off (known issue {@code orbit-scene-aboard}). After the body is worn and settled,
     * before the save, so the player file has it held where it stands and the client hears its speed and hold word with no save between
     * them. Where nothing holds it there now (its thrusters engaged, say), it goes on at the ship's speed. A ship not loaded here, or a
     * body held by none, leaves it settled. A hold listener that throws counts as one that refuses: logged, the body left free, and the
     * link goes on (as {@link #parkInPlaceOf}).
     */
    /**
     * A shell put back where the player left it (a hop, a wake or an undock), where a ship held them, is given the ship's speed at its spot
     * ({@code ShipMotion.speedAt}, what a hold reads as the ship's): the rule's next pass takes it at rest on the deck, not at the deck's
     * speed backwards so that it slid along the deck and off (known issue {@code shell-takeover-on-deck}). A ship not loaded here leaves it
     * at rest, as before.
     */
    static void movesWithItsShip(BodyHost body, @Nullable HeldOn heldOn) {
        if (heldOn == null) {
            return;
        }
        dev.ryanhcode.sable.sublevel.SubLevel ship = com.voidreclaimer.space.hold.Holds.ship(body.level(), heldOn.ship());
        if (ship != null) {
            body.setDeltaMovement(com.voidreclaimer.body.ShipMotion.speedAt(body.level(), ship, body.position()));
        }
    }

    static void standOnItsShip(ServerPlayer player, @Nullable HeldOn heldOn) {
        if (heldOn == null) {
            return;
        }
        dev.ryanhcode.sable.sublevel.SubLevel ship = com.voidreclaimer.space.hold.Holds.ship(player.serverLevel(), heldOn.ship());
        if (ship == null) {
            return;
        }
        try {
            BodyUplink.standOn(player, ship, heldOn.up(), player.position());
        } catch (RuntimeException e) {
            LOGGER.error("A hold listener threw as {} was stood on the ship {} that held the body it took over", player.getUUID(), heldOn.ship(), e);
        }
    }
}
