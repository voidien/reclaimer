package com.voidreclaimer.debug;

import com.voidreclaimer.link.IonShields;
import com.voidreclaimer.link.LinkState;
import com.voidreclaimer.link.Links;
import com.voidreclaimer.link.RelayGraph;
import com.voidreclaimer.link.Signal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;

/**
 * What {@code link status} says of how far a link carries (the idea {@code n1222z-idea-link-status-reach}): the blocks its seat, module or
 * pack reaches, how far off the body flown is, and the signal there, by the rule the link itself is kept by ({@link Signal#read}). A link
 * through the Crew pack ends at 64 blocks, and nothing else said so until the signal fell.
 */
public final class LinkReachReadout {
    private LinkReachReadout() {}

    /** The line for {@code player}'s link, or none with no link or one made with no seat ({@code link force}), which no signal ends. */
    public static List<String> lines(ServerPlayer player) {
        LinkState.Link link = Links.state(player).link().filter(found -> found.seat().isPresent()).orElse(null);
        if (link == null) {
            return List.of();
        }
        LinkState.Place here = new LinkState.Place(player.level().dimension(), player.position(), player.getYRot(), player.getXRot());
        RelayGraph.Reading reading = Signal.read(player.server, link.from(), link.reach(), here, new Signal.Shielding(IonShields.of(player), link.shielded()));
        Optional<Double> off = here.dimension().equals(link.from().dimension()) ? Optional.of(here.position().distanceTo(link.from().position())) : Optional.empty();
        return List.of(line(link.reach(), Signal.range(player.server, link.from()), off, reading));
    }

    /**
     * The line itself: {@code reach} as the link holds it, empty for a seat's own {@code range} over the network, and {@code off} the blocks
     * between the two bodies, empty when they are in two dimensions.
     */
    static String line(Optional<Double> reach, double range, Optional<Double> off, RelayGraph.Reading reading) {
        String carries = reach.isPresent()
                ? String.format(Locale.ROOT, "The link carries %.0f blocks from the main body and no further: no Relay passes it on", reach.get())
                : String.format(Locale.ROOT, "The link carries %.0f blocks from the main body, and on from there over lit Relays and Range Modules", range);
        String where = off.isPresent() ? String.format(Locale.ROOT, "; this body is %.1f blocks off", off.get()) : "; this body is in another dimension";
        return carries + where + (reading.reachable() ? String.format(Locale.ROOT, ", signal %.0f%%", reading.strength() * 100.0)
                + (reading.hops() > 0 ? " over " + reading.hops() + (reading.hops() == 1 ? " hop" : " hops") : "") : ", out of reach");
    }
}
