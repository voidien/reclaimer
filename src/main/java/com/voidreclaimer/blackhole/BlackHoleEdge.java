package com.voidreclaimer.blackhole;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.network.PlayerCache;
import com.voidreclaimer.api.CarriedEntities;
import com.voidreclaimer.api.event.BlackHoleCrossedEvent;
import com.voidreclaimer.core.DeathMarker;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.registry.ModDamageTypes;
import com.voidreclaimer.space.ModDimensions;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A black hole's edge takes a body that crosses it (black holes Phase 2, `docs/design/plans.md`, "Danger"): each tick of a player's own,
 * on the server, the path its middle took since the last tick is checked against the edge of the black hole nearest it, so a fast body
 * cannot skip over the edge between two ticks. Whatever is inside, or passed inside, is killed by {@link ModDamageTypes#BLACK_HOLE},
 * which leaves no wreck: the main body is gone for good, its death marker pointing at the black hole ({@link DeathMarker#losing}), and a
 * shell being flown is gone while the mind goes home ({@code link/Links}).
 * An addon can cancel it ({@link BlackHoleCrossedEvent}). Creative and spectating bodies, one another mod carries and one outside deep
 * space are left alone, and one aboard a vessel is left to the vessel's crossing ({@link BlackHoleShips}), which takes its crew with it. This tick runs before the end of the server's tick, where a shell's wake is made, so a shell is taken once, and
 * the main body it wakes in starts a path of its own: a body waiting near a black hole is not taken for the shell's crossing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class BlackHoleEdge {
    /**
     * A move longer than this in one tick, in blocks, is a jump (a teleport, a wake, a respawn), not flight: only where it lands counts.
     * Over three times the fastest a ship may go (200 blocks a second), and far past any body's top speed.
     */
    public static final double JUMP = 32.0;

    /**
     * Where a player's middle was at their last tick, and in what: the level, the entity (a respawn makes a new one) and the shell they
     * flew, if any. A path is only drawn within one of each, so a link, a wake or a respawn is never a path from the old body to the new.
     */
    private record Last(ResourceKey<Level> dimension, int entity, @Nullable UUID shell, Vec3 at) {
        boolean sameBody(Last other) {
            return dimension.equals(other.dimension) && entity == other.entity && Objects.equals(shell, other.shell);
        }
    }

    /** Where each player's middle was at their last tick. Server thread only. */
    private static final PlayerCache<Last> LAST = PlayerCache.create("black hole edge");

    private BlackHoleEdge() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Vec3 now = player.getBoundingBox().getCenter();
        Last here = new Last(player.level().dimension(), player.getId(), Links.state(player).link().map(LinkState.Link::shell).orElse(null), now);
        Last last = LAST.put(player.getUUID(), here);
        if (leftAlone(player) || BlackHoleShips.aboard(player)) {
            return;
        }
        Vec3 from = last != null && last.sameBody(here) && last.at().distanceToSqr(now) <= JUMP * JUMP ? last.at() : now;
        BlackHoles.Hole hole = BlackHolePull.nearest(player.serverLevel(), now.x, now.z);
        if (hole != null && crosses(from, now, hole.centre(), hole.edge())) {
            take(player, hole);
        }
    }

    /** Creative and spectating bodies, one another mod carries, one outside deep space and one already dying are not the edge's. */
    private static boolean leftAlone(ServerPlayer player) {
        return !ModDimensions.isDeepSpace(player.level()) || player.isCreative() || player.isSpectator() || player.isDeadOrDying()
                || CarriedEntities.isCarried(player);
    }

    /**
     * Takes {@code player}'s body for {@code hole}, unless it is left alone or an addon cancels the crossing: for a body that crossed, and
     * for one aboard a vessel the edge takes ({@link BlackHoleShips}).
     */
    static void take(ServerPlayer player, BlackHoles.Hole hole) {
        take(player, hole.kindId(), hole.centre(), hole.edge(), hole.reach());
    }

    /**
     * Takes {@code player}'s body for the black hole of kind {@code kind} at {@code centre}, with an edge of {@code edge} and a reach of
     * {@code reach}, as {@link #take(ServerPlayer, BlackHoles.Hole)} does: also for one back after a black hole took the vessel they
     * logged out aboard ({@link CrewAway}), by the black hole as it was then. Whether it was taken: false when it is left alone or an
     * addon cancels the crossing.
     */
    static boolean take(ServerPlayer player, ResourceLocation kind, Vec3 centre, double edge, double reach) {
        if (leftAlone(player) || NeoForge.EVENT_BUS.post(new BlackHoleCrossedEvent(player, kind, centre, edge)).isCanceled()) {
            return false;
        }
        // The main body leaves nothing, so its marker points at the black hole and clears once a body is back in its reach (the owner's
        // answer, n1114d); a shell being flown is not a death, and gets none.
        DeathMarker.losing(player, GlobalPos.of(player.level().dimension(), BlockPos.containing(centre)), ModDamageTypes.BLACK_HOLE.location(),
                reach, () -> player.hurt(player.damageSources().source(ModDamageTypes.BLACK_HOLE), Float.MAX_VALUE));
        return true;
    }

    /**
     * Whether the straight path from {@code from} to {@code to} comes within {@code edge} of {@code centre}: it ends inside, or passes
     * inside on the way. Pure, for unit tests.
     */
    public static boolean crosses(Vec3 from, Vec3 to, Vec3 centre, double edge) {
        Vec3 path = to.subtract(from);
        double length = path.lengthSqr();
        double along = length == 0.0 ? 0.0 : Math.clamp(centre.subtract(from).dot(path) / length, 0.0, 1.0);
        return from.add(path.scale(along)).distanceToSqr(centre) <= edge * edge;
    }
}
