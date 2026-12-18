package com.voidreclaimer.core;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.tether.Tether;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Server side of Backup Cores: registering, renaming and charging cores, keeping each owner's
 * {@link BackupCoreList} current, and the respawn at the core picked on the death screen.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BackupCores {
    /**
     * How far past their own reach the owner may be to rename or charge a core, by {@code Player.canInteractWithBlock}, which Sable makes
     * work for a core built into a station: its plot is far off. The screen closes past the same reach.
     */
    public static final double REACH = 4.0;

    /**
     * How long after a listed core's block goes before a waiting core takes its slot. A core that only moved (built into a station, set
     * down again) is a new block that lists itself on its first tick, so it keeps its slot.
     */
    public static final int ADMIT_DELAY_TICKS = 40;

    /** Players whose list may have a free slot, by the server tick to fill it on. Cleared when the server stops. */
    private static final Map<UUID, Integer> ADMIT_AT = new HashMap<>();

    private BackupCores() {}

    public static BackupCoreList list(ServerPlayer player) {
        return player.getData(ModAttachments.BACKUP_CORES);
    }

    private static void store(ServerPlayer player, BackupCoreList list) {
        if (!list.equals(list(player))) {
            player.setData(ModAttachments.BACKUP_CORES, list);
            if (player.isDeadOrDying()) {
                // The client takes a dead player out of its level, where the sync looks for it: the death screen is sent the list itself.
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new com.voidreclaimer.network.DeathCoresPayload(list));
            }
        }
    }

    private static GlobalPos at(ServerLevel level, BlockPos pos) {
        return GlobalPos.of(level.dimension(), pos.immutable());
    }

    private static BackupCoreList.Entry entry(ServerLevel level, BackupCoreBlockEntity core) {
        return new BackupCoreList.Entry(at(level, core.getBlockPos()), core.name(), core.charges(), Optional.of(core.id()));
    }

    /**
     * Its owner places {@code core}: it joins their list under the name its item gave it (an anvil's, or a broken core's), and only an
     * unnamed one is "Core N" ({@code cp-names-kept}).
     */
    static void register(ServerPlayer player, BackupCoreBlockEntity core) {
        BackupCoreList list = list(player);
        String name = core.name().isEmpty()
                ? Component.translatable("block.void_reclaimer.backup_core.default_name", list.cores().size() + 1).getString() : core.name();
        core.setOwner(player.getUUID(), name, !core.name().isEmpty());
        store(player, list.with(entry(player.serverLevel(), core)));
        player.displayClientMessage(Component.translatable("message.void_reclaimer.core.registered").withStyle(ChatFormatting.AQUA), true);
    }

    static void onCoreChanged(ServerLevel level, BackupCoreBlockEntity core) {
        ServerPlayer owner = online(level.getServer(), core.owner());
        if (owner != null) {
            BackupCoreList list = list(owner);
            BackupCoreList.Entry entry = entry(level, core);
            // A waiting core that changes (a sun charge) keeps its place in line: admit lets it in, in turn.
            if (list.has(entry) || !list.isFull() && !list.isWaiting(entry)) {
                store(owner, list.with(entry));
            }
        }
    }

    /**
     * Makes sure the owner's list has {@code core} where it is now, replacing where it was: a core built into a station, set down again
     * or carried through the portal is a new block, and its old place was unlisted or is gone. A core missing from a full list (an old
     * save can hold more than three) waits in line off it, and its owner is told; it joins once a slot frees ({@link #admit}),
     * {@link #ADMIT_DELAY_TICKS} after a listed core's block goes.
     * Returns false while the owner is offline, so it is tried again.
     */
    static boolean relist(ServerLevel level, BackupCoreBlockEntity core) {
        ServerPlayer owner = online(level.getServer(), core.owner());
        if (owner == null) {
            return false;
        }
        core.setChanged();
        BackupCoreList list = list(owner);
        BackupCoreList.Entry entry = entry(level, core);
        if (list.has(entry) || !list.isFull()) {
            store(owner, list.with(entry));
        } else {
            store(owner, list.waiting(entry));
            owner.displayClientMessage(Component.translatable("message.void_reclaimer.core.not_listed", core.name(), BackupCoreList.MAX_CORES)
                    .withStyle(ChatFormatting.GRAY), false);
        }
        return true;
    }

    /**
     * Where {@code core} stands in its owner's line for a slot, counting from 1, or 0 when it is not waiting (it is listed, or has no owner yet); -1 while
     * the owner is offline, when nothing can be said. The core reads it for its goggles and its peripheral.
     */
    public static int placeOf(ServerLevel level, BackupCoreBlockEntity core) {
        ServerPlayer owner = online(level.getServer(), core.owner());
        return owner == null ? -1 : list(owner).place(entry(level, core));
    }

    /** A core's default name, "Core N": N its slot on its owner's list, or the next slot when it is not on it (or its owner is offline: 1). */
    static String defaultName(ServerLevel level, BackupCoreBlockEntity core) {
        ServerPlayer owner = online(level.getServer(), core.owner());
        int number = 1;
        if (owner != null) {
            java.util.List<BackupCoreList.Entry> cores = list(owner).cores();
            BackupCoreList.Entry entry = entry(level, core);
            number = cores.size() + 1;
            for (int i = 0; i < cores.size(); i++) {
                if (cores.get(i).sameCore(entry)) {
                    number = i + 1;
                }
            }
        }
        return Component.translatable("block.void_reclaimer.backup_core.default_name", number).getString();
    }

    /** Whether the owner's list, the one the death screen offers, has {@code core}; false while the owner is offline. */
    public static boolean isListed(ServerLevel level, BackupCoreBlockEntity core) {
        ServerPlayer owner = online(level.getServer(), core.owner());
        return owner != null && list(owner).has(entry(level, core));
    }

    /**
     * Takes the core at {@code pos} off its owner's list, as its block goes: broken, or removed with its ship. An owner who is offline
     * has the place written down ({@link #onCoreLeft}) and loses it at their next login.
     */
    public static void onCoreRemoved(ServerLevel level, BlockPos pos, @Nullable UUID ownerId) {
        ServerPlayer owner = online(level.getServer(), ownerId);
        if (owner != null) {
            store(owner, list(owner).without(at(level, pos)));
            if (!list(owner).waiting().isEmpty()) {
                ADMIT_AT.merge(owner.getUUID(), level.getServer().getTickCount() + ADMIT_DELAY_TICKS, Math::max);
            }
        } else {
            onCoreLeft(level, pos, ownerId);
        }
    }

    /**
     * The core at {@code pos} is gone from there, or will be (a vessel through a portal leaves its plot): for an owner who is offline,
     * writes the place down so their list drops it at login. Nothing for an owner who is online, whose list the caller keeps or changes
     * itself, as a core that only moves must keep its place in the list and the player's choice of it.
     */
    public static void onCoreLeft(ServerLevel level, BlockPos pos, @Nullable UUID ownerId) {
        if (ownerId != null && online(level.getServer(), ownerId) == null) {
            CoresGone.write(level.getServer(), ownerId, at(level, pos));
        }
    }

    /** Takes off {@code player}'s list the cores that went while they were away. They are not told: the list just no longer shows them. */
    static void forgetGone(ServerPlayer player) {
        BackupCoreList list = list(player);
        BackupCoreList next = list;
        for (GlobalPos place : CoresGone.take(player.server, player.getUUID())) {
            next = next.without(place);
        }
        store(player, next);
    }

    /** Ticks until the player's waiting cores are next offered a free slot, or -1 with no admit pending. For the debug readout. */
    public static int ticksToAdmit(ServerPlayer player) {
        Integer at = ADMIT_AT.get(player.getUUID());
        return at == null ? -1 : Math.max(0, at - player.getServer().getTickCount());
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (ADMIT_AT.isEmpty()) {
            return;
        }
        int now = event.getServer().getTickCount();
        List<UUID> due = ADMIT_AT.entrySet().stream().filter(entry -> entry.getValue() <= now).map(Map.Entry::getKey).toList();
        due.forEach(ADMIT_AT::remove);
        for (UUID id : due) {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(id);
            if (player != null) {
                store(player, admit(player, list(player)));
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        ADMIT_AT.clear();
    }

    /**
     * Fills free slots from the waiting line, first come first: a waiting core still there and still the player's joins at once,
     * loading its chunk if it must, and its owner is told; one that is gone leaves the line. One aboard an unloaded ship keeps its
     * place, as a listed one does.
     */
    static BackupCoreList admit(ServerPlayer player, BackupCoreList list) {
        BackupCoreList next = list;
        for (BackupCoreList.Entry waiting : list.waiting()) {
            if (next.isFull()) {
                break;
            }
            ServerLevel level = player.server.getLevel(waiting.pos().dimension());
            if (level != null && onUnloadedShip(level, waiting.pos().pos())) {
                continue;
            }
            BackupCoreBlockEntity core = level == null ? null : core(player, waiting.pos());
            if (core == null) {
                next = next.without(waiting.pos());
            } else {
                next = next.with(entry(level, core));
                player.displayClientMessage(Component.translatable("message.void_reclaimer.core.joined", core.name()).withStyle(ChatFormatting.AQUA), false);
            }
        }
        return next;
    }

    @Nullable
    private static ServerPlayer online(MinecraftServer server, @Nullable UUID id) {
        return id == null ? null : server.getPlayerList().getPlayer(id);
    }

    /** The owner's core at {@code pos}, loading its chunk if needed; null if it is gone or not theirs. */
    @Nullable
    private static BackupCoreBlockEntity core(ServerPlayer player, GlobalPos pos) {
        ServerLevel level = player.server.getLevel(pos.dimension());
        if (level == null || onUnloadedShip(level, pos.pos())) {
            return null;
        }
        level.getChunk(pos.pos());
        return level.getBlockEntity(pos.pos()) instanceof BackupCoreBlockEntity core && core.isOwnedBy(player.getUUID()) ? core : null;
    }

    /** A core aboard a ship is listed by the ship's own coordinates, and an unloaded ship has nothing there to read. */
    private static boolean onUnloadedShip(ServerLevel level, BlockPos pos) {
        return com.voidreclaimer.ship.Ships.inPlots(level, pos) && com.voidreclaimer.ship.Ships.shipAt(level, pos) == null;
    }

    /** Re-reads every listed core: updates names and charges, and drops cores that no longer exist. One aboard an unloaded ship stays as listed. */
    public static void refresh(ServerPlayer player) {
        BackupCoreList list = list(player);
        BackupCoreList updated = list;
        for (BackupCoreList.Entry entry : list.cores()) {
            ServerLevel level = player.server.getLevel(entry.pos().dimension());
            if (level != null && onUnloadedShip(level, entry.pos().pos())) {
                continue;
            }
            BackupCoreBlockEntity core = core(player, entry.pos());
            updated = core == null ? updated.without(entry.pos()) : updated.with(entry(level, core));
        }
        store(player, admit(player, updated));
    }

    public static boolean rename(ServerPlayer player, BlockPos pos, String name) {
        BackupCoreBlockEntity core = usable(player, pos);
        if (core == null) {
            return false;
        }
        String clean = BackupCoreBlockEntity.cleanName(name);
        if (!clean.isEmpty()) {
            // The one path every rename takes, so BlockRenameEvent hears it (block-names-api).
            com.voidreclaimer.control.BlockNames.rename(core, clean, player);
        }
        return true;
    }

    /** Spends dust for one instant charge. */
    public static boolean charge(ServerPlayer player, BlockPos pos) {
        BackupCoreBlockEntity core = usable(player, pos);
        if (core == null) {
            return false;
        }
        if (core.charges() >= CoreCharging.MAX_CHARGES) {
            reply(player, "message.void_reclaimer.core.full");
            return false;
        }
        DustData dust = player.getData(ModAttachments.DUST);
        if (!CoreCharging.CHARGE_COST.canAfford(dust)) {
            reply(player, "message.void_reclaimer.replicator.not_enough_dust");
            return false;
        }
        player.setData(ModAttachments.DUST, CoreCharging.CHARGE_COST.takeFrom(dust));
        core.setCharges(core.charges() + 1);
        return true;
    }

    /** Fills every core the player owns (debug command). Returns how many cores were found. */
    public static int fillAll(ServerPlayer player) {
        refresh(player);
        int count = 0;
        for (BackupCoreList.Entry entry : list(player).cores()) {
            BackupCoreBlockEntity core = core(player, entry.pos());
            if (core != null) {
                core.setCharges(CoreCharging.MAX_CHARGES);
                count++;
            }
        }
        return count;
    }

    /** The owner's core at {@code pos} within reach: where it is in the world, through its ship's pose when it is built into one. */
    @Nullable
    private static BackupCoreBlockEntity usable(ServerPlayer player, BlockPos pos) {
        if (player.canInteractWithBlock(pos, REACH) && player.level().getBlockEntity(pos) instanceof BackupCoreBlockEntity core
                && core.isOwnedBy(player.getUUID())) {
            return core;
        }
        return null;
    }

    /** The death screen choice: a listed core, or empty for the free deep space spawn. */
    public static void select(ServerPlayer player, Optional<GlobalPos> pos) {
        store(player, list(player).withSelected(pos));
    }

    /**
     * Where to respawn if the player picked a core: it must still exist and hold a charge, which is spent. Returns
     * null for the default (free) deep space spawn. Clears the choice either way.
     */
    @Nullable
    public static DimensionTransition respawnAtSelectedCore(ServerPlayer player) {
        BackupCoreList list = list(player);
        Optional<GlobalPos> selected = list.selected();
        if (selected.isEmpty()) {
            return null;
        }
        store(player, list.withSelected(Optional.empty()));
        BackupCoreBlockEntity core = core(player, selected.get());
        ServerLevel level = player.server.getLevel(selected.get().dimension());
        BlockPos spot = core == null || level == null ? null : Tether.freeSpotNear(level, core.getBlockPos(), player);
        if (core == null || core.charges() <= 0 || spot == null) {
            reply(player, "message.void_reclaimer.core.unavailable");
            return null;
        }
        core.setCharges(core.charges() - 1);
        return new DimensionTransition(level, inWorld(level, core, spot), Vec3.ZERO, player.getYRot(), 0f, DimensionTransition.DO_NOTHING);
    }

    /** A core built into a station is addressed in the ship's own coordinates: this is where the ship has carried {@code spot}. */
    private static Vec3 inWorld(ServerLevel level, BackupCoreBlockEntity core, BlockPos spot) {
        Vec3 where = Vec3.atBottomCenterOf(spot);
        dev.ryanhcode.sable.sublevel.ServerSubLevel ship = com.voidreclaimer.ship.Ships.shipAt(level, core.getBlockPos());
        return ship == null ? where : ship.logicalPose().transformPosition(where);
    }

    /** Where {@code player}'s listed cores could put them now. Reading this spends nothing: a mind going home is not a death. */
    public static List<LinkState.Place> wakePlaces(ServerPlayer player) {
        List<LinkState.Place> places = new ArrayList<>();
        for (BackupCoreList.Entry entry : list(player).cores()) {
            BackupCoreBlockEntity core = core(player, entry.pos());
            ServerLevel level = player.server.getLevel(entry.pos().dimension());
            BlockPos spot = core == null || level == null ? null : Tether.freeSpotNear(level, core.getBlockPos(), player);
            if (spot != null) {
                places.add(new LinkState.Place(level.dimension(), inWorld(level, core, spot), player.getYRot(), 0f));
            }
        }
        return places;
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // First the cores that went while the owner was away, which refresh cannot tell from one aboard an unloaded ship.
            forgetGone(player);
            refresh(player);
        }
    }

    /** Fresh charges and names for the death screen list. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            store(player, list(player).withSelected(Optional.empty()));
            refresh(player);
        }
    }

    private static void reply(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }
}
