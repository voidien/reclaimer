package com.voidreclaimer.space;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Zero gravity for every entity in deep space.
 *
 * <ul>
 *   <li>Living entities (including players) get a transient {@code generic.gravity} modifier that multiplies gravity
 *       to zero. The attribute is synced, so the client-side player movement agrees, and vanilla's "floating too
 *       long" kick is disabled automatically for zero-gravity players.</li>
 *   <li>Other entities (items, XP, projectiles, falling blocks) get the vanilla NoGravity flag plus a tag, so the
 *       flag is only cleared on entities this mod set it on.</li>
 *   <li>Fall damage is cancelled; gravity-affected blocks are held in place by {@code FallingBlockMixin}.</li>
 * </ul>
 * Vanilla's fluids still flow normally; ours keep still where they were poured ({@code machine/PouredFluid}).
 *
 * <p>A Gravity Generator's field brings gravity back ({@link GravityFields}). Where its pull is near world-down
 * ({@link #stands}), this is not zero-G: living things get their {@code generic.gravity} back at the field's strength and stand and walk
 * as on a planet. Any other pull is still zero-G for everything that asks, since standing is always world-upright, and the pull is added
 * to the velocity of mobs, items, XP and parked shells each tick instead; a body on thrusters feels it in {@code ThrusterFlight}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class ZeroGravity {
    public static final ResourceLocation GRAVITY_MODIFIER_ID = VoidReclaimer.id("zero_gravity");
    public static final String NO_GRAVITY_TAG = VoidReclaimer.MOD_ID + ".zero_g";
    private static final AttributeModifier ZERO_GRAVITY = new AttributeModifier(
            GRAVITY_MODIFIER_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);

    private ZeroGravity() {}

    /** Whether there is no world-down gravity at this position: deep space, away from any field whose pull lets things stand. */
    public static boolean isZeroG(Level level, BlockPos pos) {
        return ModDimensions.isDeepSpace(level) && !stands(fieldPull(level, Vec3.atCenterOf(pos)));
    }

    /** Whether {@code entity} has no world-down gravity where it is, read at the middle of its box as {@link #update} reads it. */
    public static boolean isZeroG(Entity entity) {
        return ModDimensions.isDeepSpace(entity.level()) && !stands(pullOn(entity));
    }

    /** A Gravity Generator's pull on {@code entity}, at the middle of its box: one point for everything that asks about a body. */
    public static Vec3 pullOn(Entity entity) {
        return fieldPull(entity.level(), entity.getBoundingBox().getCenter());
    }

    /** A Gravity Generator's pull at {@code at}, in blocks per tick squared: zero away from every field, and anywhere but deep space. */
    public static Vec3 fieldPull(Level level, Vec3 at) {
        return ModDimensions.isDeepSpace(level) ? GravityFields.pull(level, at) : Vec3.ZERO;
    }

    /** Whether a pull lets bodies and mobs stand and walk under it: near enough to world-down (config {@code gravityStandAngle}). */
    public static boolean stands(Vec3 pull) {
        return GravityField.upright(pull, Config.GRAVITY_STAND_ANGLE.get());
    }

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Pre event) {
        long started = com.voidreclaimer.debug.TickCost.start();
        long framed = com.voidreclaimer.debug.FrameCost.start();
        // A field on a ship may take the body into the ship's frame first; a held body's pull is the frame's own (space.hold.Holds).
        com.voidreclaimer.space.hold.Holds.decide(event.getEntity());
        com.voidreclaimer.space.hold.Holds.tickLoose(event.getEntity());
        // A player's side keeps each nearby ship's poses, every tick: a client reads a ship's spin from them (SpinFields.fromPoses).
        if (event.getEntity() instanceof Player player) {
            com.voidreclaimer.body.ShipMotion.watch(player);
        }
        update(event.getEntity());
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.ZERO_GRAVITY, framed);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.ZERO_GRAVITY, started);
    }

    /**
     * One tick of a field's pull on {@code entity}, on either side. A living thing's gravity follows a pull it can stand under, or goes
     * back to zero; mobs pushed by any other pull are pushed on the server, which moves them. Items and XP move on both sides, so both
     * push them. Players on thrusters are left to {@code ThrusterFlight}, and a linked player's own body (a mirror) stays where it is.
     */
    public static void update(Entity entity) {
        Level level = entity.level();
        if (!ModDimensions.isDeepSpace(level) || com.voidreclaimer.space.hold.Holds.isHeld(entity)) {
            return;
        }
        long pulling = com.voidreclaimer.debug.TickCost.start();
        com.voidreclaimer.blackhole.BlackHoleGravity.pullLoose(entity);
        com.voidreclaimer.debug.TickCost.end(com.voidreclaimer.debug.TickCost.PULL_LOOSE, pulling);
        if (entity instanceof LivingEntity living) {
            AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
            if (gravity == null) {
                return;
            }
            Vec3 pull = GravityFields.pull(level, living.getBoundingBox().getCenter());
            boolean stands = stands(pull);
            setGravity(gravity, stands ? pull.length() / GravityField.NORMAL - 1.0 : -1.0);
            if (!stands) {
                // Vanilla counts every move down as falling; where nothing stands, nothing is falling, so a fall starts at the field's edge.
                living.resetFallDistance();
            }
            if (level.isClientSide() || pull.lengthSqr() == 0.0 || living instanceof Player) {
                return;
            }
            if (living instanceof com.voidreclaimer.link.BodyHost host) {
                if (host.role() != com.voidreclaimer.link.HostRole.MIRROR) {
                    host.addDeltaMovement(pull);
                }
            } else if (!stands && !living.isNoGravity()) {
                living.addDeltaMovement(pull);
            }
        } else if (entity.getType().is(com.voidreclaimer.registry.ModTags.PULLED_BY_GRAVITY_FIELDS)) {
            Vec3 pull = GravityFields.pull(level, entity.getBoundingBox().getCenter());
            if (pull.lengthSqr() > 0.0) {
                entity.addDeltaMovement(pull);
            }
        }
    }

    /** Sets the zero-G modifier to {@code amount} (-1 is no gravity at all), touching the attribute only when it changes. */
    private static void setGravity(AttributeInstance gravity, double amount) {
        AttributeModifier now = gravity.getModifier(GRAVITY_MODIFIER_ID);
        if (now != null && Math.abs(now.amount() - amount) < 1.0E-6) {
            return;
        }
        gravity.removeModifier(GRAVITY_MODIFIER_ID);
        gravity.addTransientModifier(amount == -1.0 ? ZERO_GRAVITY
                : new AttributeModifier(GRAVITY_MODIFIER_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    @SubscribeEvent
    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        // Everything in deep space starts weightless; a field's pull is put on each tick by update, on top of that.
        boolean zeroG = ModDimensions.isDeepSpace(event.getLevel());
        if (entity instanceof LivingEntity living) {
            // Applied on both sides so the local player's predicted movement matches before the attribute sync lands.
            AttributeInstance gravity = living.getAttribute(Attributes.GRAVITY);
            if (gravity == null) {
                return;
            }
            if (zeroG && !gravity.hasModifier(GRAVITY_MODIFIER_ID)) {
                gravity.addTransientModifier(ZERO_GRAVITY);
            } else if (!zeroG) {
                gravity.removeModifier(GRAVITY_MODIFIER_ID);
            }
        } else if (!event.getLevel().isClientSide()) {
            if (zeroG && !entity.isNoGravity()) {
                entity.setNoGravity(true);
                entity.addTag(NO_GRAVITY_TAG);
            } else if (!zeroG && entity.getTags().contains(NO_GRAVITY_TAG)) {
                entity.setNoGravity(false);
                entity.removeTag(NO_GRAVITY_TAG);
            }
        }
    }

    /**
     * No fall hurts where nothing stands. Under a field's pull a fall hurts as one from the height that would reach the same speed under
     * normal gravity: the distance times the field's strength, so a weak station field's jumps are soft.
     */
    @SubscribeEvent
    static void onLivingFall(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        // A held body's fall is measured along its frame's down and scaled by its frame's pull already (space.hold.Holds).
        if (!ModDimensions.isDeepSpace(entity.level()) || com.voidreclaimer.space.hold.Holds.isHeld(entity)) {
            return;
        }
        Vec3 pull = pullOn(entity);
        if (!stands(pull)) {
            event.setCanceled(true);
        } else {
            event.setDistance(event.getDistance() * (float) (pull.length() / GravityField.NORMAL));
        }
    }

}
