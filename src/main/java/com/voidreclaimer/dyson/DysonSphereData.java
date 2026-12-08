package com.voidreclaimer.dyson;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * World-wide Dyson Sphere progress, stored as a saved, synced attachment on the deep space level.
 * Satellites drive skybox tiers 1-2 and shell truss modules drive tiers 3-4, once tier 2 is reached; the two counters are kept apart.
 *
 * <p>{@code tierReached} is the highest tier the sphere has ever had, and {@link #tier} never falls below it ({@link DysonTiers#tier}).
 * {@code Dyson.set}, and so every launch, raises it to the tier the counts give once the config's thresholds are in
 * ({@link #withTierRaised}); only a lower value set outright with lower counts (a command, a test) brings it down. It is raised there and
 * not in the constructor, because a value built with placeholder thresholds (a test's {@code new DysonSphereData(123, 4, 0, 0)}) would
 * otherwise keep the tier those gave. A save written before it was kept has no {@code tier_reached}: it loads at the tier that save had,
 * trusses counted whatever the satellites ({@link DysonTiers#tierBeforeTierReached}), so no tier a player had is lost.
 *
 * <p>{@code latticeStart} and {@code shellTotal} are the server's thresholds at the time of the last write, carried
 * along so clients can draw the shell without reading a config the server owns.
 *
 * @param satellites  Dyson Swarm Satellite Payloads launched
 * @param trusses     Dyson Shell Truss Modules launched
 * @param latticeStart trusses needed for tier 3
 * @param shellTotal   trusses that complete the shell (tier 4)
 * @param tierReached  the highest tier ever reached, 0 to {@value DysonTiers#MAX_TIER}
 */
public record DysonSphereData(long satellites, long trusses, long latticeStart, long shellTotal, int tierReached) {
    public static final Codec<DysonSphereData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("satellites").forGetter(DysonSphereData::satellites),
            Codec.LONG.fieldOf("trusses").forGetter(DysonSphereData::trusses),
            Codec.LONG.fieldOf("lattice_start").forGetter(DysonSphereData::latticeStart),
            Codec.LONG.fieldOf("shell_total").forGetter(DysonSphereData::shellTotal),
            Codec.INT.optionalFieldOf("tier_reached").forGetter(data -> java.util.Optional.of(data.tierReached()))
    ).apply(instance, DysonSphereData::fromSave));

    public static final StreamCodec<ByteBuf, DysonSphereData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, DysonSphereData::satellites,
            ByteBufCodecs.VAR_LONG, DysonSphereData::trusses,
            ByteBufCodecs.VAR_LONG, DysonSphereData::latticeStart,
            ByteBufCodecs.VAR_LONG, DysonSphereData::shellTotal,
            ByteBufCodecs.VAR_INT, DysonSphereData::tierReached,
            DysonSphereData::new);

    public DysonSphereData {
        satellites = Math.max(0, satellites);
        trusses = Math.max(0, trusses);
        latticeStart = Math.max(1, latticeStart);
        shellTotal = Math.max(latticeStart, shellTotal);
        tierReached = DysonTiers.clampTier(tierReached);
    }

    /** The counts alone, with no tier reached before them. */
    public DysonSphereData(long satellites, long trusses, long latticeStart, long shellTotal) {
        this(satellites, trusses, latticeStart, shellTotal, 0);
    }

    /** As read from a save: one written before {@code tier_reached} was kept loads at the tier it had then. */
    private static DysonSphereData fromSave(long satellites, long trusses, long latticeStart, long shellTotal, java.util.Optional<Integer> tierReached) {
        return new DysonSphereData(satellites, trusses, latticeStart, shellTotal,
                tierReached.orElseGet(() -> DysonTiers.tierBeforeTierReached(satellites, trusses, latticeStart, shellTotal)));
    }

    /** Nothing launched yet, with the thresholds from the config. */
    public static DysonSphereData createDefault() {
        return new DysonSphereData(0, 0, DysonTiers.DEFAULT_LATTICE_START, DysonTiers.DEFAULT_SHELL_TOTAL);
    }

    public int tier() {
        return DysonTiers.tier(satellites, trusses, latticeStart, shellTotal, tierReached);
    }

    /** The tier the counts alone give, as if no tier had been reached before: below {@link #tier} when the tier reached holds it up. */
    public int countsTier() {
        return DysonTiers.tier(satellites, trusses, latticeStart, shellTotal, 0);
    }

    /** 0 to 1: how dense the swarm is drawn. */
    public float swarmDensity() {
        return DysonTiers.swarmDensity(satellites);
    }

    /** 0 to 1: how much of the shell is built. */
    public float shellProgress() {
        return DysonTiers.shellProgress(trusses, shellTotal);
    }

    /** 1 down to 0: how much of the star's light still reaches us. */
    public float sunlight() {
        return DysonTiers.sunlight(tier(), shellProgress());
    }

    public DysonSphereData withSatellites(long value) {
        return new DysonSphereData(value, trusses, latticeStart, shellTotal, tierReached);
    }

    public DysonSphereData withTrusses(long value) {
        return new DysonSphereData(satellites, value, latticeStart, shellTotal, tierReached);
    }

    public DysonSphereData withThresholds(long newLatticeStart, long newShellTotal) {
        return new DysonSphereData(satellites, trusses, newLatticeStart, newShellTotal, tierReached);
    }

    /** The tier reached set outright, lower too (commands, tests); {@link #tier} still never falls below what the counts give. */
    public DysonSphereData withTierReached(int value) {
        return new DysonSphereData(satellites, trusses, latticeStart, shellTotal, value);
    }

    /** The tier reached raised to the tier now, as it is saved: what {@code Dyson.set} writes. */
    public DysonSphereData withTierRaised() {
        return withTierReached(tier());
    }

    /**
     * The sphere's data as seen from {@code level}: a client in deep space sees the synced attachment, the server
     * reads it from its deep space level whichever dimension asks. {@link #createDefault} when there is none yet.
     */
    public static DysonSphereData of(Level level) {
        Level holder = level;
        if (level instanceof ServerLevel serverLevel && !ModDimensions.isDeepSpace(level)) {
            holder = serverLevel.getServer().getLevel(ModDimensions.DEEP_SPACE);
        }
        DysonSphereData data = holder == null ? null : holder.getExistingDataOrNull(ModAttachments.DYSON_SPHERE);
        return data == null ? createDefault() : data;
    }

    public static DysonSphereData of(MinecraftServer server) {
        ServerLevel space = server.getLevel(ModDimensions.DEEP_SPACE);
        return space == null ? createDefault() : of(space);
    }
}
