package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.blackhole.BlackHoleGravity;
import com.voidreclaimer.body.GForceBodyHarm;
import com.voidreclaimer.network.GForceStatePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.space.GravityFields;
import com.voidreclaimer.space.ModDimensions;
import com.voidreclaimer.space.ZeroGravity;
import com.voidreclaimer.space.hold.Hold;
import com.voidreclaimer.space.hold.Holds;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The G-force meter (G-force, step 2; docs/design/plans.md, "G-force"): what each living thing and each entity in
 * {@code #void_reclaimer:feels_g_force} feels, read like an accelerometer from where the server has it each tick, less what gravity pulled
 * it by ({@link GForce#reading}), and from its crashes ({@link #impact}), and has it harmed (G-force step 3, {@link GForceBodyHarm}).
 * A body its own client flies or walks is not measured here, since the server hears its moves in uneven bunches and that alone would read
 * several g: its client measures it the same way and says what it read ({@link #heard}, G-force step 2b), held to what its flight can do.
 * One seated or held in a ship's frame is moved by the server and is measured here.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class GForceMeter {
    private GForceMeter() {}

    /** Whether {@code entity} feels G-force: every living thing, and what the tag adds (helper drones). */
    public static boolean feels(Entity entity) {
        return entity instanceof LivingEntity || entity.getType().is(ModTags.FEELS_G_FORCE);
    }

    /** The entity's track, or null where it has none: on a client, or for what feels no G-force. */
    @Nullable
    public static GForceTrack track(Entity entity) {
        return entity.level().isClientSide() || !feels(entity) ? null : entity.getData(ModAttachments.G_FORCE);
    }

    /** A crash that took {@code speedLost} blocks a tick off {@code entity}: this tick reads at least {@link GForce#impact} of it. */
    public static void impact(Entity entity, double speedLost) {
        GForceTrack track = track(entity);
        if (track != null) {
            track.impact(GForce.impact(speedLost));
        }
    }

    /**
     * What {@code player}'s own client read this tick, in g (GForcePayload): heard only while the server does not move the player
     * ({@link #movedHere}), and held to {@link GForce#mostReported} for its body, so a client that reads a wall stop, a landing or
     * a garbled number is not believed past what its flight can do. A crash still comes whole, through BodyCrashPayload.
     */
    public static void heard(ServerPlayer player, double g) {
        GForceTrack track = track(player);
        if (track == null || movedHere(player)) {
            return;
        }
        double most = GForce.mostReported(Handling.of(player), pull(player).length(), ThrusterFlight.weight(player), Config.CLOUD_DRAG.get());
        track.hear(Math.min(g, most));
    }

    /** After everything else has moved the entity this tick. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void afterEntityTick(EntityTickEvent.Post event) {
        long framed = com.voidreclaimer.debug.FrameCost.start();
        afterEntityTickTimed(event);
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.G_FORCE_METER_ON_CLIENT, framed);
    }

    private static void afterEntityTickTimed(EntityTickEvent.Post event) {
        tick(event.getEntity());
    }

    /**
     * One tick of the meter for {@code entity}, on the server: where it is now, and any crash since the last. A player's body is then
     * harmed if that is over a limit (G-force step 3a), and its HUD told what it feels when that changed (GForceStatePayload, step 4); a mob
     * or a helper drone is harmed plainly ({@link GForceEntityHarm}, step 3b).
     * Speed is read only across whole ticks in a row ({@link GForceTrack#at}), and for a player held in a frame only across ticks that
     * each took one move from its client: after a server hitch its moves come bunched, several in a tick and none in the next, and that
     * is no real change of speed. The cost is a held player's meter reads nothing for a few ticks around one.
     */
    public static void tick(Entity entity) {
        if (entity.level().isClientSide() || !feels(entity) || entity.isRemoved()) {
            return;
        }
        GForceTrack track = entity.getData(ModAttachments.G_FORCE);
        boolean here = movedHere(entity);
        track.within(frame(entity));
        track.at(entity.level().getGameTime());
        if (entity instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            int moves = Holds.takeMoves(player);
            if (moves >= 0 && moves != 1) {
                track.jumped();
            }
        }
        track.step(here ? entity.position() : null, pull(entity), GForce.share(Config.GFORCE_RISE_SECONDS.get()),
                GForce.share(Config.GFORCE_FALL_SECONDS.get()));
        if (entity instanceof ServerPlayer player) {
            if (!(player instanceof FakePlayer)) {
                GForceBodyHarm.feel(player, track);
                GForceStatePayload state = GForceStatePayload.of(track, Config.GFORCE_HELD_LIMIT.get(), Config.GFORCE_INSTANT_LIMIT.get());
                if (track.tell(state)) {
                    PacketDistributor.sendToPlayer(player, state);
                }
            }
        } else {
            GForceEntityHarm.feel(entity, track);
        }
    }

    /** A teleport is no flight: whatever made it, the track starts again from where the entity lands ({@link GForceTrack#jumped}). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onTeleport(EntityTeleportEvent event) {
        GForceTrack track = track(event.getEntity());
        if (track != null) {
            track.jumped();
        }
    }

    /** How many ticks after a vessel's jump a move of what was aboard is still the jump's ({@link #carried}). */
    public static final int CARRIED_TICKS = 3;

    /**
     * A vessel whose hull is {@code box} is about to be moved by no flight (a jump drive's jump, {@code debug shipjump}), however short:
     * nothing in it reads the move as G-force, loose, seated or held, for {@link #CARRIED_TICKS} ticks ({@link GForceTrack#carried}).
     * A jump of under {@link GForceTrack#JUMP} blocks read as flight before: 10 blocks in a tick is 125 g, and it killed a pig aboard.
     */
    public static void carried(ServerLevel level, AABB box) {
        long until = level.getGameTime() + CARRIED_TICKS;
        for (Entity entity : level.getEntities((Entity) null, box, GForceMeter::feels)) {
            entity.getData(ModAttachments.G_FORCE).carried(until);
        }
    }

    /** {@link #carried(ServerLevel, AABB)} for {@code entity} alone: it is moved by no flight now. */
    public static void carried(Entity entity) {
        GForceTrack track = track(entity);
        if (track != null) {
            track.carried(entity.level().getGameTime() + CARRIED_TICKS);
        }
    }

    /**
     * Whether the server moves {@code entity}: everything but a player, and a player in a seat or held in a frame; but never what a
     * player's client steers, a mount or a boat, nor whoever rides it (G-force, step 3b). The server hears those moves in uneven bunches,
     * which would read as jolts that never happened; a player's own client measures it there.
     */
    public static boolean movedHere(Entity entity) {
        if (entity.getRootVehicle().getControllingPassenger() instanceof Player) {
            return false;
        }
        return !(entity instanceof Player) || entity.isPassenger() || Holds.isHeld(entity);
    }

    /**
     * What gravity pulled {@code entity} by this tick, in blocks a tick squared: a field's pull in deep space (a spinning ship's throw is no
     * gravity: the deck pushes a body round, which it feels), and the entity's own gravity elsewhere and where it stands under a field, as
     * vanilla then pulls it straight down.
     */
    public static Vec3 pull(Entity entity) {
        Level level = entity.level();
        if (ModDimensions.isDeepSpace(level)) {
            Vec3 fields = GravityFields.fieldsOnly(level, entity.getBoundingBox().getCenter());
            Vec3 hole = blackHole(entity);
            if (!Holds.isHeld(entity) && entity instanceof LivingEntity && ZeroGravity.stands(fields)) {
                return new Vec3(0.0, -entity.getGravity(), 0.0).add(hole);
            }
            return fields.add(hole);
        }
        return new Vec3(0.0, -entity.getGravity(), 0.0);
    }

    /**
     * A black hole's pull on {@code entity}, which is gravity too: a body falling in feels none of it. Only a player's is read here: its
     * flight is pulled by the hole ({@link BlackHoleGravity}), and a player riding a ship that falls falls with it. A vessel is pulled whole
     * ({@code BlackHolePull}), and the loose things {@code #void_reclaimer:pulled_by_black_holes} names (items, XP orbs, falling blocks,
     * storm rocks; {@link BlackHoleGravity#pullLoose}) are none the meter reads.
     */
    private static Vec3 blackHole(Entity entity) {
        return entity instanceof Player ? BlackHoleGravity.perTick(entity) : Vec3.ZERO;
    }

    /** What {@code entity} moves in now, on either side: the client's own track uses it too. */
    public static Frame frame(Entity entity) {
        Hold hold = Holds.of(entity);
        return new Frame(entity.level().dimension(), entity.getVehicle() == null ? null : entity.getVehicle().getUUID(),
                hold == null ? null : hold.ship, movedHere(entity));
    }

    /** What an entity moves in: a change of any of these starts its track again, as it is moved there at once. */
    public record Frame(ResourceKey<Level> level, @Nullable UUID vehicle, @Nullable UUID heldBy, boolean here) {}
}
