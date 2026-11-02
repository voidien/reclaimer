package com.voidreclaimer.api.asteroid;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * A kind of vein in asteroid rock, from the datapack registry {@code void_reclaimer:asteroid_vein}
 * ({@code data/<namespace>/void_reclaimer/asteroid_vein/<name>.json}).
 *
 * @param block     the block the vein is made of
 * @param kinds     the dust kinds of rock it runs through; none means every kind
 * @param minRadius the smallest asteroid it appears in, by half-width in blocks: small rocks are under 18, large ones 18 to 40, giants 100 and up
 * @param share     about how much of the rock it fills, 0 to 1
 * @param width     how wide its lumps are, in blocks
 * @param depth     how far in from the surface it starts, 0 to 1: 0 shows on the surface, and 0.6 stays in the inner two fifths
 */
public record AsteroidVein(ResourceLocation block, List<ResourceLocation> kinds, double minRadius, double share, double width, double depth) {
    public static final Codec<AsteroidVein> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ModCodecs.ID.fieldOf("block").forGetter(AsteroidVein::block),
            ModCodecs.ID.listOf().optionalFieldOf("kinds", List.of()).forGetter(AsteroidVein::kinds),
            Codec.doubleRange(0.0, 1024.0).optionalFieldOf("min_radius", 0.0).forGetter(AsteroidVein::minRadius),
            Codec.doubleRange(0.0, 1.0).fieldOf("share").forGetter(AsteroidVein::share),
            Codec.doubleRange(1.0, 64.0).optionalFieldOf("width", 5.0).forGetter(AsteroidVein::width),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("depth", 0.0).forGetter(AsteroidVein::depth)
    ).apply(instance, AsteroidVein::new));
}
