package com.voidreclaimer.earth;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.railgun.CargoCrate;
import com.voidreclaimer.railgun.CrateList;
import com.voidreclaimer.railgun.RailgunFlights;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Takes a loose thing nobody owns (an item, a crate, an animal, a wreck with no owner) into another level aboard its ship
 * ({@link PortalRiders}), so that it is there exactly once whatever crashes: the two levels' chunks are written at different times. A body with
 * an owner has its owner's file for that ({@link com.voidreclaimer.link.Crossings}); these have this list, saved with the overworld. Each
 * crossing gives a thing the next number, kept in its own saved data; its whole tag is written here with that number, the old one ends and
 * the new one is made, and the caller writes the list to the disk in the same tick ({@link #saveNow}). An old copy a save still holds is
 * dropped as it loads; a new one that never reached the disk is made again where it was last seen ({@link PortalLedger}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PortalLoads extends SavedData {
    private static final String NAME = VoidReclaimer.MOD_ID + "_portal_loads";
    /** Where an entity keeps the number of its last crossing, in its own persistent data. */
    public static final String NUMBER = VoidReclaimer.MOD_ID + ":portal_crossing";
    private static final int EVERY_TICKS = 20;
    /** Ends by itself; the radius of an outbox's look, for the same reason ({@code link/Outboxes}). */
    private static final TicketType<ChunkPos> LOOK = TicketType.create("void_reclaimer_portal_load", Comparator.comparingLong(ChunkPos::toLong), 3 * EVERY_TICKS);
    private static final int LOOK_RADIUS = 2;

    private final MinecraftServer server;
    private final PortalLedger ledger;
    /** The list is to be written soon: something it depends on has been. */
    private boolean write;

    private PortalLoads(MinecraftServer server, PortalLedger ledger) {
        this.server = server;
        this.ledger = ledger;
    }

    private static Factory<PortalLoads> factory(MinecraftServer server) {
        return new Factory<>(() -> new PortalLoads(server, new PortalLedger()), (tag, registries) -> new PortalLoads(server, PortalLedger.load(tag)), null);
    }

    private static PortalLoads of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(factory(server), NAME);
    }

    /** The list if there is one, without making one. */
    @javax.annotation.Nullable
    private static PortalLoads existing(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld == null ? null : overworld.getDataStorage().get(factory(server), NAME);
    }

    /**
     * Takes {@code entity} alone, not what rides it, to {@code at} in {@code to}, at rest, its lead tied to the fence that is now at {@code knot} if
     * that isn't null. Empty when the level won't have it yet: then it is tried again.
     */
    static Optional<Entity> take(Entity entity, ServerLevel to, LinkState.Place at, @javax.annotation.Nullable BlockPos knot) {
        PortalLoads loads = of(to.getServer());
        CompoundTag tag = read(entity);
        if (knot != null) {
            tag.put("leash", NbtUtils.writeBlockPos(knot));
        }
        PortalLedger.Row row = loads.ledger.crosses(entity.getUUID(), number(entity), name(entity.level().dimension()), name(to.dimension()), at.position(), tag);
        // At once: a level that refuses it leaves no living row, and the list must be written all the same.
        loads.setDirty();
        if (entity instanceof CargoCrate) {
            // The railgun flight that brought it is read back from the disk as still on its way, and would bring it again: this list keeps it now.
            for (ServerLevel level : to.getServer().getAllLevels()) {
                if (RailgunFlights.of(level).stream().anyMatch(flight -> flight.id().equals(entity.getUUID()))) {
                    RailgunFlights.forget(level, entity.getUUID());
                }
            }
        }
        if (entity instanceof Leashable leashed) {
            // Its tag holds the leash: it is tied again to a holder who came too, or drops the lead there.
            leashed.dropLeash(true, false);
        }
        // Not a discard: that empties a chest cart's chest on the deck.
        entity.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        Optional<Entity> there = loads.make(row, to, at.yaw(), at.pitch());
        if (there.isEmpty()) {
            VoidReclaimer.LOGGER.warn("{} was not taken on the far side yet: it is tried again", entity);
        }
        return there;
    }

    /** Writes the list to the disk and waits for it: after a crossing, before any chunk is written without what went. */
    static void saveNow(MinecraftServer server) {
        Links.saveLevelDataNow(server.overworld());
    }

    /**
     * {@link #saveNow(MinecraftServer)}, and with a crate among what went the data of both levels too: its railgun flight is in one of their
     * lists on the disk ({@link #take} took it off), a relay's in the one it was bound for. This list first, so a crash between loses nothing.
     */
    static void saveNow(ServerLevel from, ServerLevel to, boolean crate) {
        saveNow(to.getServer());
        if (crate) {
            Links.saveLevelDataNow(from);
            Links.saveLevelDataNow(to);
        }
    }

    private Optional<Entity> make(PortalLedger.Row row, ServerLevel to, float yaw, float pitch) {
        row.tries++;
        try {
            CompoundTag tag = row.tag.copy();
            Entity made = EntityType.loadEntityRecursive(tag, to, entity -> entity);
            if (made == null) {
                return Optional.empty();
            }
            made.moveTo(row.at.x, row.at.y, row.at.z, yaw, pitch);
            if (made instanceof LivingEntity living) {
                living.setYBodyRot(yaw);
                living.setYHeadRot(yaw);
            }
            made.setDeltaMovement(Vec3.ZERO);
            made.getPersistentData().putLong(NUMBER, row.number);
            if (!to.addFreshEntity(made)) {
                return Optional.empty();
            }
            if (made instanceof LivingEntity living && tag.contains("Health")) {
                // A wreck's own health limit is put back only as it joins.
                living.setHealth(Math.min(tag.getFloat("Health"), living.getMaxHealth()));
            }
            ledger.seen(row, made.position(), read(made));
            return Optional.of(made);
        } catch (RuntimeException e) {
            VoidReclaimer.LOGGER.error("What crossed the portal as {} could not be put on the far side", row.id, e);
            return Optional.empty();
        }
    }

    private static CompoundTag read(Entity entity) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", EntityType.getKey(entity.getType()).toString());
        entity.saveWithoutId(tag);
        tag.remove("Passengers");
        return tag;
    }

    static long number(Entity entity) {
        return entity.getPersistentData().getLong(NUMBER);
    }

    private static String name(ResourceKey<net.minecraft.world.level.Level> level) {
        return level.location().toString();
    }

    @javax.annotation.Nullable
    private ServerLevel level(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        return id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    @Override
    public boolean isDirty() {
        return super.isDirty() || !ledger.living().isEmpty();
    }

    /** Written with each thing as it is now, so one made again after a crash is what the last save knew. */
    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        for (PortalLedger.Row row : ledger.living()) {
            ServerLevel level = level(row.to);
            Entity entity = level == null ? null : level.getEntity(row.id);
            if (entity != null && number(entity) == row.number) {
                ledger.seen(row, entity.position(), read(entity));
            }
        }
        return ledger.save().merge(tag);
    }

    /** Looks at what a crash may have lost: found where it was, or made again. */
    private void look() {
        for (PortalLedger.Row row : ledger.due()) {
            ServerLevel level = level(row.to);
            if (level == null) {
                continue;
            }
            ChunkPos chunk = new ChunkPos(BlockPos.containing(row.at));
            if (!level.areEntitiesLoaded(chunk.toLong())) {
                level.getChunkSource().addRegionTicket(LOOK, chunk, LOOK_RADIUS, chunk);
                continue;
            }
            Entity there = level.getEntity(row.id);
            if (there != null && number(there) >= row.number) {
                ledger.found(row);
            } else {
                // Under a new number: the lost one may still be in some chunk it moved to.
                row.number++;
                var turned = row.tag.getList("Rotation", net.minecraft.nbt.Tag.TAG_FLOAT);
                make(row, level, turned.getFloat(0), turned.getFloat(1))
                        .ifPresent(made -> VoidReclaimer.LOGGER.info("{} crossed the portal and was lost in a crash: made again", made));
            }
            // Its new number is on the disk before a chunk can be written with it.
            write = true;
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        PortalLoads loads = existing(server);
        if (loads == null || loads.ledger.isEmpty() && !loads.write) {
            return;
        }
        if (server.getTickCount() % EVERY_TICKS == 0) {
            loads.look();
        }
        if (loads.write) {
            loads.write = false;
            loads.setDirty();
            saveNow(server);
        }
    }

    /** An old save's copy of something that has crossed since is dropped as it loads. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Entity entity = event.getEntity();
        PortalLoads loads = existing(level.getServer());
        if (loads != null && loads.ledger.isOld(entity.getUUID(), number(entity))) {
            event.setCanceled(true);
            if (entity instanceof CargoCrate) {
                CrateList.forget(level, entity.getUUID());
            }
            VoidReclaimer.LOGGER.info("An old copy of {} was dropped: it has crossed the portal", entity);
        }
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        PortalLoads loads = existing(level.getServer());
        Entity entity = event.getEntity();
        PortalLedger.Row row = loads == null ? null : loads.ledger.current(entity.getUUID(), number(entity), name(level.dimension()));
        if (row == null || row.tag == null) {
            return;
        }
        Entity.RemovalReason why = entity.getRemovalReason();
        if (why == null || why.shouldSave()) {
            // Its chunk unloads, and is written with it where it is now.
            loads.ledger.seen(row, entity.position(), read(entity));
            loads.write = true;
        } else {
            loads.ledger.ended(row);
        }
        loads.setDirty();
    }

    /** A player's file is written: what they picked up since is in it, so the list must know it ended. */
    @SubscribeEvent
    static void onPlayerSave(PlayerEvent.SaveToFile event) {
        MinecraftServer server = event.getEntity().getServer();
        PortalLoads loads = server == null ? null : existing(server);
        if (loads != null && !loads.ledger.isEmpty()) {
            loads.write = true;
        }
    }

    @SubscribeEvent
    static void onLevelSave(LevelEvent.Save event) {
        if (event.getLevel() instanceof ServerLevel level) {
            PortalLoads loads = existing(level.getServer());
            if (loads != null && loads.ledger.saved(name(level.dimension()))) {
                loads.write = true;
            }
        }
    }

    /** What the list holds, to be read ({@code debug portal loads}): with no list there is none made. */
    public static List<PortalLedger.Entry> entries(MinecraftServer server) {
        PortalLoads loads = existing(server);
        return loads == null ? List.of() : loads.ledger.entries();
    }

    /** Whether the list holds that very copy of {@code entity}, to make it again after a crash: for a test. */
    public static boolean holds(MinecraftServer server, Entity entity) {
        PortalLoads loads = existing(server);
        PortalLedger.Row row = loads == null ? null : loads.ledger.current(entity.getUUID(), number(entity), name(entity.level().dimension()));
        return row != null && row.tag != null;
    }

    /** Puts the list as {@code saved} says, as a server that starts after a crash reads it: for a test. */
    public static void reread(MinecraftServer server, CompoundTag saved) {
        server.overworld().getDataStorage().set(NAME, new PortalLoads(server, PortalLedger.load(saved)));
    }

    /** What the list writes now: for a test. */
    public static CompoundTag written(MinecraftServer server) {
        return of(server).save(new CompoundTag(), server.registryAccess()).copy();
    }
}
