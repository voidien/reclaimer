package com.voidreclaimer.gametest.world;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.space.AmbientBiomes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * {@link AmbientBiomes}: what decides whether the client may skip its ambient-particle biome look-up (the client side,
 * {@code mixin/AmbientBiomesMixin}, is seen in the test client). Our own biomes have no particles; one cell of a particle biome in a
 * section is enough to count.
 */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AmbientBiomesGameTests {

    private AmbientBiomesGameTests() {}

    private static final ResourceKey<Biome> DEEP_SPACE = ResourceKey.create(Registries.BIOME, VoidReclaimer.id("deep_space"));

    @GameTest(template = "empty")
    public static void oneCellOfAParticleBiomeCounts(GameTestHelper helper) {
        Registry<Biome> biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> space = biomes.getHolderOrThrow(DEEP_SPACE);
        Holder<Biome> crimson = biomes.getHolderOrThrow(Biomes.CRIMSON_FOREST);
        helper.assertFalse(AmbientBiomes.hasParticles(space), "Deep space should have no ambient particles");
        helper.assertTrue(AmbientBiomes.hasParticles(crimson), "A crimson forest should have ambient particles");

        PalettedContainer<Holder<Biome>> section = new PalettedContainer<>(biomes.asHolderIdMap(), space, PalettedContainer.Strategy.SECTION_BIOMES);
        helper.assertFalse(AmbientBiomes.anyIn(section), "A section all of deep space should not count");
        section.set(3, 1, 2, crimson);
        helper.assertTrue(AmbientBiomes.anyIn(section), "One cell of crimson forest should make the section count");
        helper.assertFalse(AmbientBiomes.anyIn(helper.getLevel().getChunkAt(helper.absolutePos(net.minecraft.core.BlockPos.ZERO))),
                "The test world's chunk should hold no particle biome");
        helper.succeed();
    }
}
