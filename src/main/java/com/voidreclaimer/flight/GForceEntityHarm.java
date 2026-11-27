package com.voidreclaimer.flight;

import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.event.GForceEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;

/**
 * What G-force does to a mob or a helper drone (G-force, step 3b; docs/design/plans.md, "G-force": "who: your body, a shell while linked,
 * mobs, and helper drones"). The same harm as a player's body takes ({@link GForceHarm}), but plain: a mob has no plating or sections, so a
 * share of its most health is hurt as {@code fly_into_wall}, gathered until it comes to a point; a helper drone, which has no health, counts
 * as one point, so it breaks and drops as its item once the harm owed comes to all of it. With no top speed of its own, how it moved at
 * twice the instant limit takes all its health ({@code crash.atTopSpeed}). A landing is vanilla's fall to charge, so the tick it lands in
 * and the next read no harm at once (a slime block's bounce too); its held load still counts.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class GForceEntityHarm {
    /** What a thing with no health of its own (a helper drone) counts as, in points: one gathered point of harm breaks it. */
    public static final float NO_HEALTH = 1.0f;

    private GForceEntityHarm() {}

    /**
     * One tick of G-force on {@code entity}, a mob or a tagged entity but never a player, after the meter read it ({@code track}). The
     * instant harm reads how it moved ({@link GForceTrack#motion}), as a player's body does; nothing gives a mob a crash's spike.
     */
    public static void feel(Entity entity, GForceTrack track) {
        boolean landed = track.landed();
        if (entity instanceof Player || !entity.isAlive() || entity.level().isClientSide()) {
            return;
        }
        double limit = Config.GFORCE_INSTANT_LIMIT.get();
        double held = GForceHarm.held(track.load(), Config.GFORCE_HELD_LIMIT.get(), Config.GFORCE_HELD_HARM.get());
        double instant = landed ? 0.0 : GForceHarm.instant(track.motion(), limit, limit, Config.CRASH_AT_TOP_SPEED.get());
        if (held + instant > 0.0) {
            GForceEvent event = new GForceEvent(entity, track.reading(), track.load(), held, instant);
            if (!NeoForge.EVENT_BUS.post(event).isCanceled()) {
                track.owe(event.getHarm());
            }
        }
        pay(entity, track);
    }

    /**
     * Takes the harm owed on {@code track} as a hurt once it comes to {@link GForceHarm#LEAST_HURT} and vanilla's grace would not swallow it
     * ({@link GForceHarm#due}); cleared as it is taken, so a hurt something refuses is lost, never charged twice.
     */
    private static void pay(Entity entity, GForceTrack track) {
        double owed = track.owe(0.0);
        if (!(owed > 0.0)) {
            return;
        }
        float damage = GForceHarm.due(owed, health(entity), entity.invulnerableTime);
        if (damage > 0f) {
            track.paid();
            entity.hurt(entity.level().damageSources().flyIntoWall(), damage);
        }
    }

    /** All the health {@code entity} has, in points: a mob's most, and {@link #NO_HEALTH} for a thing that has none. */
    public static float health(Entity entity) {
        return entity instanceof LivingEntity living ? living.getMaxHealth() : NO_HEALTH;
    }

    /** A mob landed: vanilla charges for the fall (or a slime block or water spares it), so the reading of the tick it lands in harms it nothing at once. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onFall(LivingFallEvent event) {
        landed(event.getEntity());
    }

    /**
     * {@code entity} landed from a fall this tick. Also called for the mobs whose own fall never fires the event: horses, donkeys, mules
     * and camels, and llamas ({@code mixin/HorseFallMixin}).
     */
    public static void landed(LivingEntity entity) {
        if (!(entity instanceof Player)) {
            GForceTrack track = GForceMeter.track(entity);
            if (track != null) {
                track.land();
            }
        }
    }
}
