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
        List<String> lines = new ArrayList<>();
        lines.add(relays.size() + (relays.size() == 1 ? " relay" : " relays") + " in orbit"
                + (unread > 0 ? ", and " + unread + (unread == 1 ? " row" : " rows") + " that can't be read, kept as saved" : ""));
        for (CargoRelay relay : relays) {
            String life = relay.lifeLeft() < 0 ? "never wears" : relay.lifeLeft() + " ticks of life left";
            lines.add("relay " + relay.id() + ": railgun " + place(relay.railgun()) + " to catcher " + place(relay.catcher()) + ", " + life
                    + ", launched " + Math.max(0L, now - relay.launchedAt()) + " ticks ago");
        }
        return lines;
    }

    private static String place(GlobalPos at) {
        return at.dimension().location() + " " + at.pos().toShortString();
    }
}
