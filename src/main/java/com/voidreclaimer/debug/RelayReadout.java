package com.voidreclaimer.debug;

import com.voidreclaimer.railgun.CargoRelay;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.GlobalPos;

/**
 * The Cargo Relays in orbit, for {@code debug railguns} (relays-readout, n1209f-idea-relays-readout): each relay's id, its two ends and
 * the life it has left, after the crates in flight. Read-only and pure, so it is unit-tested.
 */
public final class RelayReadout {
    private RelayReadout() {}

    /** The lines for {@code relays} at game time {@code now}, with {@code unread} rows that can't be read (kept as saved). */
    public static List<String> lines(List<CargoRelay> relays, int unread, long now) {
        return lines(relays, unread, now, 0L, java.util.Map.of());
    }

    /**
     * The same, saying which relays have failed and which are past their warning ({@code warnTicks}, {@code railgun.relayWarnTicks}), and
     * how many crates are on their way through each ({@code onTheWay}, by relay id; relay-wear and relay-wear-warning).
     */
    public static List<String> lines(List<CargoRelay> relays, int unread, long now, long warnTicks, java.util.Map<java.util.UUID, Integer> onTheWay) {
        List<String> lines = new ArrayList<>();
        lines.add(relays.size() + (relays.size() == 1 ? " relay" : " relays") + " in orbit"
                + (unread > 0 ? ", and " + unread + (unread == 1 ? " row" : " rows") + " that can't be read, kept as saved" : ""));
        for (CargoRelay relay : relays) {
            String life = relay.lifeLeft() < 0 ? "never wears"
                    : relay.lifeLeft() == 0 ? "failed: it refuses shots, and a crate on its way through it drifts in deep space"
                    : relay.lifeLeft() + " ticks of life left" + (warnTicks > 0 && relay.lifeLeft() <= warnTicks ? ", past its warning" : "");
            int crates = onTheWay.getOrDefault(relay.id(), 0);
            lines.add("relay " + relay.id() + ": railgun " + place(relay.railgun()) + " to catcher " + place(relay.catcher()) + ", " + life
                    + ", launched " + Math.max(0L, now - relay.launchedAt()) + " ticks ago"
                    + (crates > 0 ? ", " + crates + (crates == 1 ? " crate" : " crates") + " on the way through it" : ""));
        }
        return lines;
    }

    private static String place(GlobalPos at) {
        return at.dimension().location() + " " + at.pos().toShortString();
    }
}
