package com.voidreclaimer.space;

import com.voidreclaimer.api.blackhole.VesselStanding;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What a seated pilot is told of their vessel's standing round the black hole whose pull reaches it (black holes Phase 5,
 * {@code bh5-orbit-readout-sync}): the standing the server last judged ({@link VesselStanding}) and, from that same judged look, how far
 * out it was, its closest and farthest pass in the black hole's edge radii (r), the time a lap takes in seconds, and the inner band's and
 * the reach's outer sides in r. Sent once a tick in the Helm's readout; its numbers change once a second, with each judged look. Pure, for
 * unit tests.
 *
 * @param standing  in orbit, held by a Station Anchor, or neither
 * @param depth     how far out it was, in r
 * @param periapsis the closest pass, in r
 * @param apoapsis  the farthest pass, in r; infinite when not bound
 * @param lap       a lap's time in seconds, were the pull to reach that far; infinite when not bound
 * @param innerBand the inner band's outer side, in r, where hull blocks break inside
 * @param reach     how far the pull reaches, in r (each kind's own, from its datapack file)
 * @param bound     whether it is slower than escape speed (vis-viva); it comes round again only if its farthest pass is in the reach
 *                  as well ({@link #leavesReach})
 */
public record OrbitReadout(VesselStanding.Standing standing, double depth, double periapsis, double apoapsis, double lap, double innerBand,
                           double reach, boolean bound) {
    public static final StreamCodec<ByteBuf, OrbitReadout> STREAM_CODEC = StreamCodec.of(OrbitReadout::write, OrbitReadout::read);

    /**
     * The readout of {@code standing} round a black hole with an edge of {@code edge} blocks, an inner band to {@code innerBand} blocks and
     * a pull to {@code reach} blocks, from {@code orbit}, the elements of the look that judged it.
     */
    public static OrbitReadout of(VesselStanding.Standing standing, double edge, double innerBand, double reach, OrbitMath.Elements orbit) {
        boolean bound = orbit.bound();
        return new OrbitReadout(standing, orbit.distance() / edge, orbit.periapsis() / edge, bound ? orbit.apoapsis() / edge : Double.POSITIVE_INFINITY,
                bound ? orbit.period() : Double.POSITIVE_INFINITY, innerBand / edge, reach / edge, bound);
    }

    /** Whether its closest pass dips into the inner band, where hull blocks break ({@link OrbitRules#judge}'s rule). */
    public boolean dips() {
        return !(periapsis > innerBand);
    }

    /**
     * Whether it leaves the pull for good: not bound, or bound with its farthest pass beyond the reach, where the pull stops and the orbit
     * its numbers describe is not the path it flies ({@link OrbitRules#judge}'s rule).
     */
    public boolean leavesReach() {
        return !bound || !(apoapsis <= reach);
    }

    private static void write(ByteBuf buf, OrbitReadout r) {
        buf.writeByte(r.standing.ordinal());
        buf.writeFloat((float) r.depth);
        buf.writeFloat((float) r.periapsis);
        buf.writeFloat((float) r.apoapsis);
        buf.writeFloat((float) r.lap);
        buf.writeFloat((float) r.innerBand);
        buf.writeFloat((float) r.reach);
        buf.writeBoolean(r.bound);
    }

    private static OrbitReadout read(ByteBuf buf) {
        int at = buf.readByte();
        VesselStanding.Standing[] all = VesselStanding.Standing.values();
        return new OrbitReadout(at >= 0 && at < all.length ? all[at] : VesselStanding.Standing.NONE, buf.readFloat(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readBoolean());
    }
}
