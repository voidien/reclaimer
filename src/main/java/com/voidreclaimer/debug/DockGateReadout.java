package com.voidreclaimer.debug;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.body.BodyStats;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.Docks;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.link.Links;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;

/**
 * {@code /void_reclaimer link dockgate <player>}: read-only, why a body's dock into a parked frame of its own goes or is refused, in flight
 * or not (the backlog's {@code n1120f-dock-readout}). One look at the frame the separation key would dock into, or else the nearest parked
 * frame of the player's within {@link #SEARCH} blocks: the gap and the live speed against it beside their limits, the body's, the frame's
 * and the whole's stats, and what {@link Docks#gate} says, the very gate the dock asks, so this can never tell another rule.
 */
public final class DockGateReadout {
    /** How far, box to box, the readout looks for a parked frame of the player's when the key would pick none. */
    static final double SEARCH = 64.0;

    private DockGateReadout() {
    }

    /** A body's stats as the readout shows them. */
    public record Side(String size, double mass, double massBudget, int coreTier) {
        static Side of(BodyStats stats) {
            return new Side(stats.size().location().toString(), stats.mass(), stats.massBudget(), stats.coreTier());
        }
    }

    /**
     * The frame looked at: its short id, whether the key picks it, the gap and live speed against it with their limits, the three bodies'
     * stats, and the gate's refusal by name (null where it would go on to ask the addons).
     */
    public record Frame(String id, boolean keyPicks, double gap, double reach, double speed, double mostSpeed, Side body, Side frame, Side whole,
                        @Nullable String refusal) {
    }

    /**
     * The lines for {@code dockgate}, from plain values: {@code linked} where the player flies a shell, {@code docked} where a body is docked
     * in theirs already, and the frame looked at, or null where there is none.
     */
    public static List<String> lines(String player, boolean linked, boolean docked, @Nullable Frame frame) {
        List<String> lines = new ArrayList<>();
        lines.add(player + "'s dock: " + (linked ? "flies a shell, so nothing docks until it wakes"
                : docked ? "a body is docked in it already, so the key undocks" : "flies the main body, nothing docked in it"));
        if (frame == null) {
            lines.add("  no parked frame of theirs within " + (int) SEARCH + " blocks in this level");
            return lines;
        }
        lines.add("  frame " + frame.id() + (frame.keyPicks() ? ", the one the key picks" : ", the nearest of theirs (the key picks none)"));
        lines.add("  gap " + num(frame.gap()) + " blocks (the most " + num(frame.reach()) + "), speed against it " + num(frame.speed())
                + " blocks a second (the most " + num(frame.mostSpeed()) + ")");
        lines.add("  the body: " + side(frame.body()));
        lines.add("  the frame: " + side(frame.frame()));
        lines.add("  the whole: " + side(frame.whole()));
        lines.add("  the gate: " + (frame.refusal() == null ? "would dock (an addon may still say no)" : "refused, " + frame.refusal()));
        return lines;
    }

    /** Reads {@code player} and their frame in the world, then {@link #lines(String, boolean, boolean, Frame)}. Changes nothing. */
    public static List<String> lines(ServerPlayer player) {
        Optional<BodyHost> picked = Docks.nearest(player);
        AABB box = player.getBoundingBox();
        Optional<BodyHost> seen = picked.or(() -> player.level().getEntitiesOfClass(BodyHost.class, box.inflate(SEARCH),
                        host -> host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()) && Docks.gap(box, host.getBoundingBox()) <= SEARCH)
                .stream().min(Comparator.comparingDouble(host -> Docks.gap(box, host.getBoundingBox()))));
        Frame frame = seen.map(host -> {
            Docks.Gate gate = Docks.gate(player, host);
            return new Frame(host.getUUID().toString().substring(0, 8), picked.isPresent(), Docks.gap(box, host.getBoundingBox()),
                    Config.LINK_DOCK_REACH.get(), Docks.speedAgainst(player, host), Config.LINK_DOCK_MOST_SPEED.get(),
                    Side.of(Bodies.view(player).stats()), Side.of(Bodies.view(host).stats()), Side.of(Docks.whole(player, host).stats()),
                    gate.refusal() == null ? null : gate.refusal().name().toLowerCase(Locale.ROOT));
        }).orElse(null);
        return lines(player.getGameProfile().getName(), Links.state(player).linked(), Bodies.data(player).docked() != null, frame);
    }

    private static String side(Side side) {
        return side.size() + ", mass " + String.format(Locale.ROOT, "%.1f of %.1f", side.mass(), side.massBudget()) + ", core tier " + side.coreTier();
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
