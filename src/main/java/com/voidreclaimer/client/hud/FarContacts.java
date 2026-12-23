package com.voidreclaimer.client.hud;

import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.network.SensorContactsPayload;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What a Vessel Sensor aboard sees for the HUD Link Mk II (docs/design/ui.md, "HUD Link Mk II: navigation"), as the server last sent it
 * ({@code station/SensorContacts}). It counts for {@link #FRESH_TICKS} after it came, in the level it came in; {@link ContactLayer} adds it to
 * what this client sees itself. Between two scans a vessel is taken to keep its speed.
 */
public final class FarContacts {
    /** How long one scan counts: two scans' time, so one that comes late takes nothing off the HUD. */
    static final int FRESH_TICKS = 40;

    @Nullable
    private static SensorContactsPayload last;
    @Nullable
    private static Level level;
    private static long came;

    static {
        ClientResets.registerSent("Vessel Sensor contacts", () -> last == null ? 0 : last.far().size(), () -> last == null ? "no scan yet" : null, () -> {
            last = null;
            level = null;
        });
    }

    private FarContacts() {}

    public static void onContacts(SensorContactsPayload payload) {
        level = Minecraft.getInstance().level;
        came = level == null ? 0 : level.getGameTime();
        last = payload;
    }

    /** The scan that counts in {@code now} this tick, or null. */
    @Nullable
    static SensorContactsPayload fresh(Level now) {
        if (last != null && (now != level || !fresh(now.getGameTime() - came))) {
            last = null;
            level = null;
        }
        return last;
    }

    /** Ticks since the scan that counts came. */
    static long age(Level now) {
        return Math.max(0, now.getGameTime() - came);
    }

    // ---- pure ------------------------------------------------------------------------------------------------

    /** Whether a scan {@code age} ticks old counts. The server sets the client's clock, now and then a little back. */
    static boolean fresh(long age) {
        return Math.abs(age) <= FRESH_TICKS;
    }

    /** Where {@code far} is {@code age} ticks after its scan. */
    static Vec3 at(SensorContactsPayload.Far far, long age) {
        return far.at().add(far.velocity().scale(age / 20.0));
    }

    /** The vessels of a scan this client does not see itself: one known both ways shows once, where this client has it. */
    static List<SensorContactsPayload.Far> rest(List<SensorContactsPayload.Far> far, Predicate<UUID> here) {
        return far.stream().filter(one -> !here.test(one.id())).toList();
    }
}
