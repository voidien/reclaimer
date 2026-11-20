package com.voidreclaimer.ship.jump;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.ShipJumpEvent;
import com.voidreclaimer.asteroid.AsteroidTugBlockEntity;
import com.voidreclaimer.blackhole.BlackHolePull;
import com.voidreclaimer.blackhole.BlackHoles;
import com.voidreclaimer.dyson.DysonSphereData;
import com.voidreclaimer.link.SignalMath;
import com.voidreclaimer.ship.MagClampBlockEntity;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A vessel's jump (jump drive PR 4; the Jump Drive page, rows {@code n1119l-jump-*}): started for a place, the vessel spools for config
 * {@code jump.spoolTicks} while the far end is loaded round the place, then arrives at the first clear spot found there, turned and moving as
 * it was ({@code n1119l-jump-motion}), its drives paying {@link JumpMath#cost} for the way it went. Sable carries what it holds and what sits
 * in its seats; loose things inside the hull's box (items, mobs, players, drones) are moved with it here. A flash and a sound at both ends.
 *
 * <p>Refused, before it spools and again each look while it does, by {@link JumpRules}: deep space only; a drive aboard; range; a Mag Clamp
 * or a tug holding something; a black hole's pull at either end; the pooled charge. A spool is not saved: a restart ends it, and nothing is
 * paid before the jump itself. Server thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class Jumps {
    /** Ticks a far end's chunks stay loaded once the spool stops renewing them. */
    private static final int TICKET_TICKS = 60;
    private static final TicketType<ChunkPos> FAR_END = TicketType.create("void_reclaimer_jump", Comparator.comparingLong(ChunkPos::toLong), TICKET_TICKS);
    /** Ticks between a spool's looks: its rules, its ticket, the far end. */
    private static final int LOOK_TICKS = 10;
    /** Every vessel spooling now, by its id, in the order they started. */
    private static final Map<UUID, Spool> SPOOLS = new LinkedHashMap<>();

    private Jumps() {}

    /**
     * A vessel spooling for a jump.
     *
     * @param ship      the vessel, by Sable's id
     * @param level     its level
     * @param target    where its middle is to arrive, before a clear spot is looked for round it
     * @param place     the place's name, as the pilot chose it
     * @param pilot     who started it, or null for a computer or the server
     * @param jumpsAt   the game tick it jumps on, once the far end is loaded and clear
     * @param givesUpAt the game tick it stops waiting for the far end
     */
    public record Spool(UUID ship, ResourceKey<Level> level, Vec3 target, String place, @Nullable UUID pilot, long jumpsAt, long givesUpAt) {
        /** Ticks to the jump from {@code now}; 0 once it waits only for the far end. */
        public long ticksLeft(long now) {
            return Math.max(0L, jumpsAt - now);
        }
    }

    /** The spool of {@code ship}, or null when it is not spooling. */
    @Nullable
    public static Spool spooling(UUID ship) {
        return SPOOLS.get(ship);
    }

    /**
     * Starts {@code pilot}'s jump to the place they know by {@code name} (a mark or a known place), with the vessel they are held in or
     * seated at the Helm of. The pilot is told what came of it. Null when it spools.
     */
    @Nullable
    public static JumpRefusal startFor(ServerPlayer pilot, String name) {
        ServerSubLevel ship = JumpMarks.aboard(pilot);
        JumpRefusal refusal;
        if (ship == null) {
            refusal = JumpRefusal.NO_VESSEL;
        } else {
            Optional<JumpPlaces.Target> target = JumpMarks.of(pilot).named(name);
            refusal = target.isEmpty() ? JumpRefusal.UNKNOWN_PLACE
                    : start(pilot.serverLevel(), ship, target.get().dimension(), target.get().at(), target.get().name(), pilot);
        }
        if (refusal != null) {
            pilot.displayClientMessage(refused(refusal), true);
        }
        return refusal;
    }

    /**
     * Starts {@code ship}'s jump to {@code target} in {@code dimension}, named {@code place}: fires {@link ShipJumpEvent.Pre}, checks the
     * rules for the target it leaves, and spools. Null when it spools; the pilot, if any, is told it spools.
     */
    @Nullable
    public static JumpRefusal start(ServerLevel level, ServerSubLevel ship, ResourceKey<Level> dimension, Vec3 target, String place,
                                    @Nullable ServerPlayer pilot) {
        if (ship.isRemoved()) {
            return JumpRefusal.NO_VESSEL;
        }
        UUID id = ship.getUniqueId();
        if (SPOOLS.containsKey(id)) {
            return JumpRefusal.SPOOLING;
        }
        Vec3 from = middle(ship);
        ShipJumpEvent.Pre pre = new ShipJumpEvent.Pre(level, id, pilot, from, target, place);
        if (NeoForge.EVENT_BUS.post(pre).isCanceled()) {
            return JumpRefusal.CANCELLED;
        }
        Vec3 to = pre.getTarget();
        JumpRefusal refusal = JumpRules.refusal(facts(level, ship, dimension, to, false));
        if (refusal != null) {
            return refusal;
        }
        long now = level.getGameTime();
        long jumpsAt = now + Config.JUMP_SPOOL_TICKS.get();
        Spool spool = new Spool(id, level.dimension(), to, place, pilot == null ? null : pilot.getUUID(), jumpsAt, jumpsAt + Config.JUMP_FAR_END_TICKS.get());
        SPOOLS.put(id, spool);
        holdFarEnd(level, to);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 4.0f, 0.6f);
        if (pilot != null) {
            pilot.displayClientMessage(Component.translatable("message.void_reclaimer.jump.spool_started", place, Math.round(from.distanceTo(to)),
                    cost(ship, from.distanceTo(to)), (int) Math.ceil(Config.JUMP_SPOOL_TICKS.get() / 20.0)), true);
        }
        return null;
    }

    /** Stops {@code ship}'s spool; nothing was paid. Whether it was spooling. */
    public static boolean cancel(MinecraftServer server, UUID ship) {
        Spool spool = SPOOLS.remove(ship);
        if (spool == null) {
            return false;
        }
        tell(server, spool, refused(JumpRefusal.CANCELLED));
        return true;
    }

    /**
     * What a jump of {@code ship} to {@code target} in {@code dimension} would meet now: for {@link JumpRules#refusal}. {@code ownSpool} asks
     * again for a vessel's own spool, so its spooling breaks no rule.
     */
    public static JumpRules.Facts facts(ServerLevel level, ServerSubLevel ship, ResourceKey<Level> dimension, Vec3 target, boolean ownSpool) {
        Vec3 from = middle(ship);
        List<JumpDriveBlockEntity> drives = JumpDrives.aboard(level, ship);
        long stored = 0L;
        for (JumpDriveBlockEntity drive : drives) {
            stored = saturatedAdd(stored, drive.stored());
        }
        double distance = from.distanceTo(target);
        double range = JumpMath.fromConfig().range(SignalMath.fromConfig(), DysonSphereData.of(level.getServer()).tier());
        return new JumpRules.Facts(level.dimension().equals(ModDimensions.DEEP_SPACE), dimension.equals(level.dimension()),
                !ownSpool && SPOOLS.containsKey(ship.getUniqueId()), drives.size(), distance, range, holding(level, ship),
                inPull(level, from), inPull(level, target), stored, cost(ship, distance));
    }

    /** What {@code ship} pays to jump {@code distance} blocks, at its mass now. */
    public static long cost(ServerSubLevel ship, double distance) {
        double mass = ship.getMassTracker() == null ? 0.0 : ship.getMassTracker().getMass();
        return JumpMath.fromConfig().cost(mass, distance);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (SPOOLS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (Spool spool : List.copyOf(SPOOLS.values())) {
            ServerLevel level = server.getLevel(spool.level());
            if (level == null || (level.getGameTime() - spool.jumpsAt()) % LOOK_TICKS != 0) {
                continue;
            }
            JumpRefusal refusal = look(level, spool);
            if (refusal != null) {
                SPOOLS.remove(spool.ship());
                tell(server, spool, refused(refusal));
            }
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SPOOLS.clear();
    }

    /** A spool's look: its rules again, its far end held, and the jump once it is due and the far end has a clear spot. */
    @Nullable
    private static JumpRefusal look(ServerLevel level, Spool spool) {
        if (!(SubLevelContainer.getContainer(level).getSubLevel(spool.ship()) instanceof ServerSubLevel ship) || ship.isRemoved()) {
            return JumpRefusal.NO_VESSEL;
        }
        JumpRefusal refusal = JumpRules.refusal(facts(level, ship, spool.level(), spool.target(), true));
        if (refusal != null) {
            return refusal;
        }
        holdFarEnd(level, spool.target());
        long now = level.getGameTime();
        if (now < spool.jumpsAt()) {
            return null;
        }
        boolean late = now >= spool.givesUpAt();
        if (!level.hasChunkAt(BlockPos.containing(spool.target()))) {
            return late ? JumpRefusal.FAR_END_NOT_LOADED : null;
        }
        Vec3 from = middle(ship);
        AABB box = box(ship.boundingBox());
        Vec3 spot = JumpClear.find(level, ship, box, from, spool.target(), Config.JUMP_CLEAR_MARGIN.get(), Config.JUMP_CLEAR_REACH.get());
        if (spot == null) {
            return late ? JumpRefusal.NO_CLEAR_SPOT : null;
        }
        long cost = cost(ship, from.distanceTo(spot));
        List<JumpDriveBlockEntity> drives = JumpDrives.aboard(level, ship);
        long stored = 0L;
        for (JumpDriveBlockEntity drive : drives) {
            stored = saturatedAdd(stored, drive.stored());
        }
        if (stored < cost) {
            return JumpRefusal.NOT_CHARGED;
        }
        SPOOLS.remove(spool.ship());
        long owed = cost;
        for (JumpDriveBlockEntity drive : drives) {
            owed -= drive.spend(owed);
        }
        int riders = jump(level, ship, box, from, spot);
        ServerPlayer pilot = spool.pilot() == null ? null : level.getServer().getPlayerList().getPlayer(spool.pilot());
        NeoForge.EVENT_BUS.post(new ShipJumpEvent.Post(level, spool.ship(), pilot, from, spot, cost, riders));
        tell(level.getServer(), spool, Component.translatable("message.void_reclaimer.jump.jumped", Math.round(from.distanceTo(spot)), spool.place()));
        return null;
    }

    /**
     * Moves {@code ship} so its middle is at {@code to}, turned and moving as it was, and with it every loose thing inside its hull's
     * {@code box}: what Sable does not carry. A flash and a sound at both ends. How many loose things went with it.
     */
    private static int jump(ServerLevel level, ServerSubLevel ship, AABB box, Vec3 from, Vec3 to) {
        List<Entity> riders = level.getEntities((Entity) null, box, entity -> loose(entity, ship.getUniqueId()));
        Vec3 by = to.subtract(from);
        RigidBodyHandle handle = RigidBodyHandle.of(ship);
        handle.teleport(new Vector3d(to.x, to.y, to.z), new Quaterniond(ship.logicalPose().orientation()));
        for (Entity rider : riders) {
            move(rider, by);
        }
        flash(level, from);
        flash(level, to);
        holdFarEnd(level, to);
        return riders.size();
    }

    /**
     * Whether {@code entity} is a loose thing a jump of {@code ship} moves itself: alive, riding nothing, and not held to that ship (a held
     * body Sable carries with it). Seated riders and the seats live in the ship's plot, never in its box.
     */
    private static boolean loose(Entity entity, UUID ship) {
        if (!entity.isAlive() || entity.isPassenger()) {
            return false;
        }
        Hold hold = Holds.of(entity);
        return hold == null || !hold.ship.equals(ship);
    }

    /** Moves {@code entity} by {@code by}, keeping its speed and the way it faces; a player's own client is moved relative, so it keeps its drift. */
    private static void move(Entity entity, Vec3 by) {
        Vec3 speed = entity.getDeltaMovement();
        if (entity instanceof ServerPlayer player) {
            player.connection.teleport(by.x, by.y, by.z, 0f, 0f, EnumSet.allOf(RelativeMovement.class));
        } else {
            entity.teleportTo(entity.getX() + by.x, entity.getY() + by.y, entity.getZ() + by.z);
            entity.setDeltaMovement(speed);
            if (entity.level() instanceof ServerLevel server) {
                server.getChunkSource().broadcast(entity, new ClientboundSetEntityMotionPacket(entity));
            }
        }
    }

    private static void flash(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 6.0f, 0.5f);
    }

    /** Keeps the chunks round {@code at} loaded a little longer: config {@code jump.farChunks} each way. */
    private static void holdFarEnd(ServerLevel level, Vec3 at) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(at));
        level.getChunkSource().addRegionTicket(FAR_END, chunk, Config.JUMP_FAR_CHUNKS.get(), chunk);
    }

    /** Whether {@code ship} carries a Mag Clamp locked to something, or a tug holding a rock. */
    private static boolean holding(ServerLevel level, ServerSubLevel ship) {
        for (BlockPos pos : Ships.blocksOf(level, ship)) {
            var entity = level.getBlockEntity(pos);
            if (entity instanceof MagClampBlockEntity clamp && clamp.isLocked() || entity instanceof AsteroidTugBlockEntity tug && tug.isHolding()) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code at} lies inside the pull of the black hole nearest it. */
    static boolean inPull(ServerLevel level, Vec3 at) {
        BlackHoles.Hole hole = BlackHolePull.nearest(level, at.x, at.z);
        return hole != null && at.distanceTo(hole.centre()) <= hole.reach();
    }

    private static Vec3 middle(ServerSubLevel ship) {
        Vector3dc at = ship.logicalPose().position();
        return new Vec3(at.x(), at.y(), at.z());
    }

    private static AABB box(BoundingBox3dc box) {
        return new AABB(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ());
    }

    private static Component refused(JumpRefusal refusal) {
        return Component.translatable("message.void_reclaimer.jump." + refusal.key());
    }

    private static void tell(MinecraftServer server, Spool spool, Component message) {
        ServerPlayer pilot = spool.pilot() == null ? null : server.getPlayerList().getPlayer(spool.pilot());
        if (pilot != null) {
            pilot.displayClientMessage(message, true);
        }
    }

    private static long saturatedAdd(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }
}
