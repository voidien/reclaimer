package com.voidreclaimer.api.dust;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

/**
 * The dust a block gives when it is ground: set per block in the data map {@link #MAP_ID} ({@code void_reclaimer:rock_dust},
 * {@code data/<ns>/data_maps/block/rock_dust.json}). Only a block that is ground reads it, and the block tags decide that, as before:
 * asteroid rock ({@code #void_reclaimer:asteroid_blocks}) under a tool that grinds, and ore ({@code #void_reclaimer:asteroid_ores}) and
 * rich rock ({@code #void_reclaimer:rich_rock}) under any tool that does not take ore whole. A block that is ground with no entry gives no
 * dust; an entry is never a reason to grind a block. A pack's ore needs {@code #void_reclaimer:asteroid_ores} to be ground, and an entry
 * here to give dust.
 *
 * @param kind  the dust kind it gives, by id ({@code "metallic"} means {@code void_reclaimer:metallic}). A kind no pack registers is kept
 *              as loaded but never granted: the block is ground for no dust, and the server warns once
 * @param yield how much dust, as a share of the config {@code asteroids.drillDustYield} (1 = our own rock's); rich rock multiplies it again
 */
public record RockDust(ResourceLocation kind, float yield) {
    public static final Codec<RockDust> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            com.voidreclaimer.registry.ModCodecs.ID.fieldOf("kind").forGetter(RockDust::kind),
            Codec.floatRange(0f, 100f).optionalFieldOf("yield", 1f).forGetter(RockDust::yield)
    ).apply(instance, RockDust::new));

    /** The data map's id, {@code void_reclaimer:rock_dust}, for an addon to look the map up by (NeoForge's {@code DataMapType} is ours). */
    public static final ResourceLocation MAP_ID = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rock_dust");

    /** A kind at our own rock's yield. */
    public static RockDust of(ResourceLocation kind) {
        return new RockDust(kind, 1f);
    }
}
