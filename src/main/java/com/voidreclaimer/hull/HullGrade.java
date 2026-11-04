package com.voidreclaimer.hull;

import java.util.List;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * A grade of hull plating, ours to build ships and stations from (the owner's answers of 2026-11-04): light alloy, standard and armored,
 * each a block, a slab and stairs. One table drives the blocks, items, models, loot, tags, names and recipes.
 *
 * @param name     the block id: the slab and stairs add {@code _slab} and {@code _stairs}
 * @param title    its name in English
 * @param color    its map colour
 * @param hardness what a crash or a debris rock must beat to break it ({@code body/CrashRules}): light alloy goes to fast debris, standard
 *                 to the fastest, armored only to a heavy ship's hard crash; nothing is crash-proof
 * @param blast    how it stands up to an explosion
 * @param mass     its mass to Sable, a stone block being 1: all lighter than stone, light alloy the lightest
 * @param sound    how it sounds
 */
public record HullGrade(String name, String title, MapColor color, float hardness, float blast, float mass, SoundType sound) {
    public static final HullGrade LIGHT_ALLOY = new HullGrade("light_alloy_plating", "Light Alloy Plating", MapColor.COLOR_LIGHT_GRAY, 0.8f, 3f, 0.3f, SoundType.COPPER);
    public static final HullGrade STANDARD = new HullGrade("hull_plating", "Hull Plating", MapColor.METAL, 1.2f, 6f, 0.6f, SoundType.METAL);
    public static final HullGrade ARMORED = new HullGrade("armored_plating", "Armored Plating", MapColor.COLOR_GRAY, 8f, 20f, 0.9f, SoundType.NETHERITE_BLOCK);

    /** Every grade, lightest first. */
    public static final List<HullGrade> ALL = List.of(LIGHT_ALLOY, STANDARD, ARMORED);

    public String slab() {
        return name + "_slab";
    }

    public String stairs() {
        return name + "_stairs";
    }
}
