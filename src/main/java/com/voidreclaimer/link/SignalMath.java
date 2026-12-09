package com.voidreclaimer.link;

import com.voidreclaimer.Config;
import com.voidreclaimer.station.StationMath;
import java.util.List;

/**
 * How far a link reaches and how clean it is there, decoupled from the config so it can be unit tested.
 *
 * <p>A node covers a sphere of its range. Each Dyson tier reached adds its own amount to every node. A seat at a station is a
 * hub: its range is multiplied and static starts later across its network, in full at a Station Core and by a share at
 * a Station Anchor. Static fills the outer {@code staticBand} of a range:
 * signal strength is 1 inside it and falls in a straight line to 0 at the edge.
 *
 * @param seatRange        blocks a seat reaches with no Dyson tier
 * @param relayRange       blocks a relay reaches with no Dyson tier
 * @param dysonRanges      blocks added by tier 1, tier 2 and so on; a tier adds its own and every tier below it
 * @param staticBand       the outer share of a range that carries static, 0 to 1
 * @param stationRange     a seat at a station multiplies its range by this
 * @param stationStaticBand {@code staticBand} for a seat at a station
 */
public record SignalMath(double seatRange, double relayRange, List<Double> dysonRanges, double staticBand,
                         double stationRange, double stationStaticBand) {
    public SignalMath {
        dysonRanges = List.copyOf(dysonRanges);
    }

    /** How many bars the HUD has for a link. */
    public static final int BARS = 4;

    public static SignalMath fromConfig() {
        return new SignalMath(
                Config.LINK_SEAT_RANGE.get(),
                Config.LINK_RELAY_RANGE.get(),
                List.of(Config.LINK_DYSON_TIER_1_RANGE.get(), Config.LINK_DYSON_TIER_2_RANGE.get(),
                        Config.LINK_DYSON_TIER_3_RANGE.get(), Config.LINK_DYSON_TIER_4_RANGE.get()),
                Config.LINK_STATIC_BAND.get(),
                Config.LINK_STATION_RANGE.get(),
                Config.LINK_STATION_STATIC_BAND.get());
    }

    /** What the Dyson Sphere adds to every node at {@code tier}. */
    public double dysonBonus(int tier) {
        double bonus = 0;
        for (int i = 0; i < Math.min(tier, dysonRanges.size()); i++) {
            bonus += dysonRanges.get(i);
        }
        return bonus;
    }

    /** A seat's range at {@code dysonTier}; {@code stationShare} is how much of the hub perk its station gives, 0 to 1 (0 with none). */
    public double seatRange(int dysonTier, double stationShare) {
        return seatRange(dysonTier, 0.0, stationShare);
    }

    /** The same, with {@code swarmBlocks} the swarm past tier 2 adds on top of the tiers; a station's perk multiplies it too. */
    public double seatRange(int dysonTier, double swarmBlocks, double stationShare) {
        return (seatRange + dysonBonus(dysonTier) + Math.max(swarmBlocks, 0.0)) * StationMath.scaled(stationRange, stationShare);
    }

    /** {@code strength} once a storm has taken {@code loss} of it. A strong link gets through thinner, and a weak one is lost. */
    public static double underStorm(double strength, double loss) {
        return Math.max(0.0, strength - Math.max(0.0, loss));
    }

    /** How many of the {@link #BARS} bars a signal of {@code strength} lights. None means it is lost; the weakest signal that holds still lights one. */
    public static int bars(double strength) {
        return strength <= 0.0 ? 0 : Math.min(BARS, (int) Math.ceil(strength * BARS));
    }

    /** A relay's range at {@code dysonTier}. */
    public double relayRange(int dysonTier) {
        return relayRange(dysonTier, 0.0);
    }

    /** A relay's range at {@code dysonTier}, with {@code swarmBlocks} the swarm past tier 2 adds on top. */
    public double relayRange(int dysonTier, double swarmBlocks) {
        return relayRange + dysonBonus(dysonTier) + Math.max(swarmBlocks, 0.0);
    }

    /** The share of every range in this seat's network that carries static; {@code stationShare} as in {@link #seatRange}. */
    public double staticBand(double stationShare) {
        return staticBand + (stationStaticBand - staticBand) * StationMath.share(stationShare);
    }

    /** Signal strength, 0 to 1, at {@code distance} from a node of {@code range}; 0 at the edge and beyond, unless there is no band. */
    public static double strength(double distance, double range, double band) {
        if (range <= 0 || distance > range) {
            return 0;
        }
        double fade = range * Math.min(band, 1);
        return fade <= 0 ? 1 : Math.min(1, (range - distance) / fade);
    }

    /**
     * Seconds left of a lost signal after one more second of it, from {@code left} now: the countdown starts at {@code grace}, and 0
     * means the link ends now.
     */
    public static int countdown(int left, int grace) {
        return left > 0 ? left - 1 : grace;
    }

    /**
     * Whether a link of {@code strength} is weak enough to warn about: under {@code below} and still held. A lost one (0) counts
     * down instead, and {@code below} of 0 never warns.
     */
    public static boolean weak(double strength, double below) {
        return strength > 0 && strength < below;
    }

    /** How much static a link of this strength carries, 0 (clean) to 1 (about to drop). */
    public static double staticLevel(double strength) {
        return 1 - Math.max(0, Math.min(1, strength));
    }
}
