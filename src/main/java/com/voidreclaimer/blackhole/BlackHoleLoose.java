package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.api.event.BlackHoleCrossedEvent;
import com.voidreclaimer.debug.TickCost;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.ship.Ships;
import com.voidreclaimer.space.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * A black hole's edge takes the loose things that cross it (black holes Phase 2, `docs/design/plans.md`, "Danger"): items, XP, mobs,
 * helper drones, debris, parked shells and wrecks, anything but a player ({@link BlackHoleEdge}) or a vessel ({@link BlackHoleShips}).
 * After each tick of an entity's own in deep space, on the server, the path its middle took that tick is checked against the edge of the
 * black hole nearest it, by the bodies' rules: a move of over {@link BlackHoleEdge#JUMP} blocks is a jump, and only where it lands
 * counts. Whatever is inside, or passed inside, is told of ({@link BlackHoleCrossedEvent}, which an addon can cancel) and taken: a living
 * thing is killed by {@link ModDamageTypes#BLACK_HOLE} and drops nothing, no items and no XP (a parked shell is gone from its owner's
 * list, as PR 4 made it), and anything else is removed, with all it holds. What {@link ModTags#BLACK_HOLE_IGNORES} names, a body's own
 * mirror, one another mod carries, one carrying a player (the player's crossing decides) and one in a ship's plot are left alone, and so
 * is one aboard a vessel ({@link BlackHoleShips#aboard}): the vessel's crossing decides, and a vessel the edge takes takes it too.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleLoose {
    private BlackHoleLoose() {}

    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        long started = TickCost.start();
        long framed = com.voidreclaimer.debug.FrameCost.start();
        edge(event.getEntity());
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.BLACK_HOLE_LOOSE_ON_CLIENT, framed);
        TickCost.end(TickCost.BLACK_HOLE_LOOSE, started);
    }

    private static void edge(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level) || entity instanceof Player || entity.isRemoved() || !ModDimensions.isDeepSpace(level)) {
            return;
        }
        Vec3 now = entity.getBoundingBox().getCenter();
        BlackHoles.Hole hole = BlackHolePull.nearest(level, now.x, now.z);
        // A path is at most a jump long, so one that ends further out than that past the edge never came inside it.
        double near = hole == null ? 0.0 : hole.edge() + BlackHoleEdge.JUMP;
        if (hole == null || now.distanceToSqr(hole.centre()) > near * near) {
            return;
        }
        // Where it was as its tick began: the level keeps it as the old position.
        Vec3 moved = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
        Vec3 from = moved.lengthSqr() <= BlackHoleEdge.JUMP * BlackHoleEdge.JUMP ? now.subtract(moved) : now;
        if (!BlackHoleEdge.crosses(from, now, hole.centre(), hole.edge()) || leftAlone(level, entity, now)) {
            return;
        }
        if (!NeoForge.EVENT_BUS.post(new BlackHoleCrossedEvent(entity, hole.kindId(), hole.centre(), hole.edge())).isCanceled()) {
            take(entity);
        }
    }

    /**
     * What the edge leaves alone: what {@link #ignores} names, one a player rides, one in a ship's plot (in the ship's own coordinates,
     * not where the world has it) and one aboard a vessel, whose own crossing decides for it. Public for the GameTest of the plot case,
     * which asks it directly: a plot lies where Sable puts it, never by a black hole a test can choose (known issue L162).
     */
    public static boolean leftAlone(ServerLevel level, Entity entity, Vec3 now) {
        return ignores(entity)
                || entity.hasPassenger(passenger -> passenger instanceof Player)
                || Ships.shipAt(level, BlockPos.containing(now)) != null
                || BlackHoleShips.aboard(entity);
    }

    /**
     * What the edge leaves alone wherever it is, loose or aboard a vessel it takes: what the tag names, a living thing already dying, a
     * body's mirror (the main body is the player's) and one another mod carries.
     */
    private static boolean ignores(Entity entity) {
        return entity.getType().is(ModTags.BLACK_HOLE_IGNORES)
                || entity instanceof LivingEntity living && living.isDeadOrDying()
                || entity instanceof BodyHost host && host.role() == HostRole.MIRROR
                || CarriedEntities.isCarried(entity);
    }

    /**
     * Takes {@code entity}, which was aboard a vessel the edge has just taken ({@link BlackHoleShips}) and is off it now, wherever it is:
     * told of as a loose thing that crossed, which an addon can still spare (it is then left where it was, with no ship), and left alone
     * by the same rules as one.
     */
    static void takeAboard(Entity entity, BlackHoles.Hole hole) {
        if (entity.isRemoved() || ignores(entity)) {
            return;
        }
        if (!NeoForge.EVENT_BUS.post(new BlackHoleCrossedEvent(entity, hole.kindId(), hole.centre(), hole.edge())).isCanceled()) {
            take(entity);
        }
    }

    /**
     * Takes {@code entity}: a living thing is killed by the black hole, which leaves nothing; anything else, and a living thing that
     * lives through it, is removed with all it holds.
     */
    private static void take(Entity entity) {
        VoidReclaimer.LOGGER.debug("A black hole's edge took {} at {}", entity, entity.position());
        if (entity instanceof LivingEntity living) {
            living.hurt(living.damageSources().source(ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE);
            if (living.isDeadOrDying() || living.isRemoved()) {
                return;
            }
            // Still standing (another mod kept it alive): it is gone for good all the same, and is not hurt again every tick.
        }
        if (entity instanceof Container container) {
            // A chest boat or a minecart with a chest spills what it holds as it is removed: emptied first, it spills nothing.
            container.clearContent();
        }
        // Removed, not hurt: a helper drone hurt would drop itself as an item.
        entity.discard();
    }

    /**
     * What a damage that leaves no wreck kills drops nothing: a mob's loot and gear, a parked body's things. A player's are already gone
     * ({@code Links.loseForGood}), and the Replicator's own handler settles its jobs.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player) && event.getSource().is(ModTags.LEAVES_NO_WRECK)) {
            event.setCanceled(true);
        }
    }

    /**
     * Nor XP, a player's included: a death by a damage that leaves no wreck skips its experience, by vanilla's own switch (the sculk
     * catalyst's). Set as the death begins, since the entity's last damage is only written after its death has played out; last of the
     * death's listeners, so a death another mod calls off keeps its XP.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getSource().is(ModTags.LEAVES_NO_WRECK)) {
            event.getEntity().skipDropExperience();
        }
    }
}
