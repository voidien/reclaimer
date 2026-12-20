package com.voidreclaimer.discovery.bloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.api.discovery.DiscoveryType;
import com.voidreclaimer.discovery.BuiltinDiscoveryTypes;
import com.voidreclaimer.dust.DustField;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * The {@code cloud_bloom} type (exploration plan, item 9): a dust cloud near a player thickens for a while, then thins again. The run's spot
 * is the centre of the nearest cloud within {@code search} blocks (where the player was, with none); while it runs, every cloud point within
 * {@code radius} blocks of it is denser ({@link CloudBlooms}), so both the drag and the gathering go up. Nothing is placed or saved: the
 * bloom is read from the level's synced discoveries on both sides.
 *
 * @param radius      how far from the spot the bloom reaches, in blocks; it fades to nothing at this distance
 * @param strength    how much denser the cloud gets at the spot at its height: 1 doubles it (never past full density)
 * @param rampSeconds how long it takes to thicken at the start, and to thin again at the end
 * @param search      how far from the player the cloud it blooms in may be
 */
public record CloudBloomDiscovery(double radius, double strength, int rampSeconds, double search) implements DiscoveryType.Settings {
    public static final CloudBloomDiscovery DEFAULT = new CloudBloomDiscovery(160.0, 1.0, 300, 512.0);

    public static final MapCodec<CloudBloomDiscovery> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1.0, 4096.0).optionalFieldOf("radius", DEFAULT.radius()).forGetter(CloudBloomDiscovery::radius),
            Codec.doubleRange(0.0, 16.0).optionalFieldOf("strength", DEFAULT.strength()).forGetter(CloudBloomDiscovery::strength),
            Codec.intRange(0, 86_400).optionalFieldOf("ramp_seconds", DEFAULT.rampSeconds()).forGetter(CloudBloomDiscovery::rampSeconds),
            Codec.doubleRange(0.0, 4096.0).optionalFieldOf("search", DEFAULT.search()).forGetter(CloudBloomDiscovery::search)
    ).apply(instance, CloudBloomDiscovery::new));

    @Override
    public DiscoveryType type() {
        return BuiltinDiscoveryTypes.CLOUD_BLOOM.get();
    }

    /** The centre of the nearest cloud within {@code search} of {@code near}, or {@code near} itself with none (or no dust here). */
    @Override
    public Vec3 spot(ServerLevel level, Vec3 near, RandomSource random) {
        DustField field = DustField.of(level);
        if (field == null || search <= 0.0) {
            return near;
        }
        return field.sight(near, search, false).map(DustField.Sighting::centre).orElse(near);
    }
}
