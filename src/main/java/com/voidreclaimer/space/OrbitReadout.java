package com.voidreclaimer.space;

import com.voidreclaimer.api.blackhole.VesselStanding;
import io.netty.buffer.ByteBuf;
import javax.annotation.Nullable;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a seated pilot is told of their vessel's standing round the black hole whose pull reaches it (black holes Phase 5,
 * {@code bh5-orbit-readout-sync}): the standing the server last judged ({@link VesselStanding}), and from the same look the closest and
 * farthest pass in the black hole's edge radii (r), the time a lap takes in seconds, and the inner band's outer side in r, where hull
 * blocks break. Sent once a tick in the Helm's readout; its numbers change once a second, with each look. Pure, for unit tests.
 *
 * @param standing  in orbit, held by a Station Anchor, or neither
 * @param periapsis the closest pass, in r; NaN when the look could not read the vessel's orbit
 * @param apoapsis  the farthest pass, in r; infinite when not bound (it leaves and never comes back), NaN when unread
 * @param lap       a lap's time in seconds; infinite when not bound, NaN when unread
 * @param innerBand the inner band's outer side, in r
 * @param bound     whether it is slower than escape speed, so comes round again
 */
public record OrbitReadout(VesselStanding.Standing standing, double periapsis, double apoapsis, double lap, double innerBand, boolean bound) {
    public static final StreamCodec<ByteBuf, OrbitReadout> STREAM_CODEC = StreamCodec.of(OrbitReadout::write, OrbitReadout::read);

    /**
     * The readout of {@code standing} round a black hole with an edge of {@code edge} blocks and an inner band to {@code innerBand} blocks,
     * from {@code orbit}, its last look's elements, or null when that look could not read its body.
     */
    public static OrbitReadout of(VesselStanding.Standing standing, double edge, double innerBand, @Nullable OrbitMath.Elements orbit) {
        if (orbit == null || !(edge > 0.0)) {
            return new OrbitReadout(standing, Double.NaN, Double.NaN, Double.NaN, edge > 0.0 ? innerBand / edge : Double.NaN, false);
        }
        boolean bound = orbit.bound();
        return new OrbitReadout(standing, orbit.periapsis() / edge, bound ? orbit.apoapsis() / edge : Double.POSITIVE_INFINITY,
                bound ? orbit.period() : Double.POSITIVE_INFINITY, innerBand / edge, bound);
    }

    /** Whether its closest pass dips into the inner band, where hull blocks break: false while its orbit is unread. */
    public boolean dips() {
        return !Double.isNaN(periapsis) && !(periapsis > innerBand);
    }

    private static void write(ByteBuf buf, OrbitReadout r) {
        buf.writeByte(r.standing.ordinal());
        buf.writeFloat((float) r.periapsis);
        buf.writeFloat((float) r.apoapsis);
        buf.writeFloat((float) r.lap);
        buf.writeFloat((float) r.innerBand);
        buf.writeBoolean(r.bound);
    }

    private static OrbitReadout read(ByteBuf buf) {
        int at = buf.readByte();
        VesselStanding.Standing[] all = VesselStanding.Standing.values();
        return new OrbitReadout(at >= 0 && at < all.length ? all[at] : VesselStanding.Standing.NONE, buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readBoolean());
    }
}
