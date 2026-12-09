package com.voidreclaimer.asteroid;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

/** Asteroid rock of one dust kind. Only the Mechanical Drill and the Matter Harvester can break it (see {@link Drilling}). */
public class AsteroidBlock extends Block {
    private final ResourceLocation dustKind;

    public AsteroidBlock(ResourceLocation dustKind, Properties properties) {
        super(properties);
        this.dustKind = dustKind;
    }

    /**
     * The dust kind this rock is made of. Datagen writes it into the data map {@code void_reclaimer:rock_dust}, which is what a drill reads
     * ({@link Drilling}), so a pack can change what our rock grinds to.
     */
    public ResourceLocation dustKind() {
        return dustKind;
    }

    /** How many times our plain rock's dust datagen writes into this block's {@code rock_dust} entry: 1 for rock. */
    public float dustYield() {
        return 1f;
    }
}
