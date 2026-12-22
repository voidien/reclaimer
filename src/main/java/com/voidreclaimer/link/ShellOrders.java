package com.voidreclaimer.link;

import com.voidreclaimer.Config;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.BodyBoxes;
import com.voidreclaimer.body.BodyHeading;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.body.BoxCollision;
import com.voidreclaimer.api.body.FlightStats;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

/**
 * A shell doing as it was told with nobody in it. It flies as its body can, by its own hit boxes, and uses no energy, so an order never
 * strands it. It holds its own chunks while it moves, and stops where it stands if its owner leaves the level or the game. Only a shell
 * takes orders: a main body left at a seat or an Uplink is a mirror, and stays where it is.
 */
public final class ShellOrders {
    /** Ends by itself, so an order that is dropped leaves nothing loaded. */
    private static final TicketType<ChunkPos> UNDER_ORDERS = TicketType.create("void_reclaimer_orders", Comparator.comparingLong(ChunkPos::toLong), 40);
    /** Entity-ticking two chunks out: a body at 40 blocks a second goes 10 blocks between two looks, so it never reaches the edge. */
    private static final int HOLD_RADIUS = 4;
    private static final int HOLD_TICKS = 5;
    /** A shell coming to rest slows by this much of a tick's speed for each block left. */
    private static final double EASE = 0.1;
    private static final double SLOWEST = 0.02;

    private ShellOrders() {}

    /** Asks for {@code order} from the seat {@code player} is at, under the same signal as a link, or tells them why not. */
    public static void give(ServerPlayer player, UUID shell, ShellOrder order) {
        give(player, shell, order, Optional.empty());
    }

    /** The same through an Uplink the body wears that carries {@code reach} blocks, or a seat's range when empty ({@link BodyUplink#shortRange}). */
    public static void give(ServerPlayer player, UUID shell, ShellOrder order, Optional<Double> reach) {
        if (reach.isPresent()) {
            BodyUplink.noteLoaded(player);
        }
        Optional<LinkState.KnownShell> known = Links.state(player).known(shell);
        if (known.isPresent() && !Signal.read(player.server, Links.place(player), reach, known.get().at(), Signal.Shielding.NONE).reachable()) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.failed", Links.Result.OUT_OF_RANGE.text()), true);
            return;
        }
        ShellReach.requestOrder(player, shell, host -> {
            host.setOrder(order);
            hold(host);
        }, result ->
                player.displayClientMessage(Component.translatable("message.void_reclaimer.uplink.failed", result.text()), true));
    }

    /** A shell far off is loaded but not ticking: this is what starts it, and what keeps it going. */
    private static void hold(BodyHost shell) {
        ChunkPos chunk = shell.chunkPosition();
        ((ServerLevel) shell.level()).getChunkSource().addRegionTicket(UNDER_ORDERS, chunk, HOLD_RADIUS, chunk);
    }

    /** One tick of {@code shell}'s order. */
    static void step(BodyHost shell) {
        ServerPlayer owner = Links.owner(shell);
        if (owner == null || owner.level() != shell.level()) {
            shell.setCruise(Vec3.ZERO);
            return;
        }
        if (shell.tickCount % HOLD_TICKS == 0) {
            hold(shell);
            // The list is how a link and the next order find it: it only hears from a shell at rest when the level saves.
            Links.note(shell);
        }
        double near = Config.LINK_FOLLOW_DISTANCE.get();
        Vec3 way = owner.position().subtract(shell.position());
        double left = way.length() - near;
        if (left <= 0.0) {
            shell.setCruise(Vec3.ZERO);
            if (shell.order() == ShellOrder.COME_BACK) {
                shell.setOrder(ShellOrder.HOLD);
                Links.note(shell);
            }
            return;
        }
        BodyStats stats = Bodies.stats(shell);
        FlightStats flight = stats.flight();
        Vec3 wanted = way.normalize().scale(Math.min(flight.maxSpeed(), SLOWEST + left * EASE));
        Vec3 change = wanted.subtract(shell.cruise());
        double most = Math.max(flight.acceleration(), flight.brakeDeceleration());
        Vec3 cruise = shell.cruise().add(change.length() > most ? change.normalize().scale(most) : change);

        BodyHeading heading = new BodyHeading(shell.getYRot(), shell.getXRot());
        float yaw = (float) (Mth.atan2(-way.x, way.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Mth.atan2(way.y, Math.hypot(way.x, way.z)) * Mth.RAD_TO_DEG);
        BodyHeading next = heading.toward(yaw, pitch, BodyHeading.degreesPerTick(stats, Config.BODY_TURN_FACTOR.get(), Config.BODY_TURN_SLOWEST.get(), Config.BODY_TURN_FASTEST.get()));
        shell.setYRot(next.yaw());
        shell.setXRot(next.pitch());
        shell.setYBodyRot(next.yaw());
        shell.setYHeadRot(next.yaw());

        BodyBoxes.Moved moved = BoxCollision.move(shell, cruise);
        shell.setCruise(moved.speed());
        shell.move(MoverType.SELF, moved.move());
    }
}
