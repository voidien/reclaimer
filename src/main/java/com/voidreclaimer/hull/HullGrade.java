package com.voidreclaimer.hull;

import java.util.List;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;

/**
 * A grade of hull plating, ours to build ships and stations from (the owner's answers of 2026-11-04): light alloy, standard and armored,
 * each a block, a slab, stairs and a block of every other shape ({@link PlateShape}). One table drives the blocks, items, models, loot, tags, names and recipes.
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
    public static final HullGrade LIGHT_ALLOY = new HullGrade("light_alloy_plating", "Light Alloy Plate", MapColor.COLOR_LIGHT_GRAY, 0.8f, 3f, 0.3f, SoundType.COPPER);
    public static final HullGrade STANDARD = new HullGrade("hull_plating", "Hull Plate", MapColor.METAL, 1.2f, 6f, 0.6f, SoundType.METAL);
    public static final HullGrade ARMORED = new HullGrade("armored_plating", "Armored Plate", MapColor.COLOR_GRAY, 8f, 20f, 0.9f, SoundType.NETHERITE_BLOCK);

    /** Every grade, lightest first. */
    public static final List<HullGrade> ALL = List.of(LIGHT_ALLOY, STANDARD, ARMORED);

    /**
     * Hull Plate in a few tones from the GUI kit's palette, and hazard stripes for docks and edges (the owner's answers: "a few tones"):
     * paint only, so each weighs and breaks as a Hull Plate does. Each is painted with its {@link #paintDye()}.
     */
    public static final HullGrade PLUM = paint("plum_hull_plating", "Plum Hull Plate", MapColor.COLOR_PURPLE);
    public static final HullGrade CYAN = paint("cyan_hull_plating", "Cyan Hull Plate", MapColor.COLOR_CYAN);
    public static final HullGrade PALE = paint("pale_hull_plating", "Pale Hull Plate", MapColor.QUARTZ);
    public static final HullGrade DARK = paint("dark_hull_plating", "Dark Hull Plate", MapColor.COLOR_BLACK);
    public static final HullGrade HAZARD = paint("hazard_plating", "Hazard Plate", MapColor.COLOR_YELLOW);
    /** Three looks of their own, not a tone of the Hull Plate: the ones the owner liked in the style test of 2026-12-22. */
    public static final HullGrade STEEL = paint("steel_hull_plating", "Steel Hull Plate", MapColor.METAL);
    public static final HullGrade FREIGHTER = paint("freighter_hull_plating", "Freighter Hull Plate", MapColor.TERRACOTTA_GREEN);
    public static final HullGrade BRASS = paint("brass_hull_plating", "Brass Hull Plate", MapColor.TERRACOTTA_YELLOW);
    /** Two for the rooms inside: a floor of raised bars and a cushioned wall. */
    public static final HullGrade TREAD = paint("tread_plating", "Tread Plate", MapColor.COLOR_GRAY);
    public static final HullGrade PADDED = paint("padded_plating", "Padded Plate", MapColor.COLOR_BROWN);
    /** A freight container's ribbed wall. */
    public static final HullGrade CONTAINER = paint("container_plating", "Container Plate", MapColor.COLOR_RED);
    /** A heat shield's black tiles, for a belly or a nose. */
    public static final HullGrade HEAT_TILE = paint("heat_tile_plating", "Heat Tile Plate", MapColor.COLOR_BLACK);
    public static final List<HullGrade> PAINTS = List.of(PLUM, CYAN, PALE, DARK, HAZARD, STEEL, FREIGHTER, BRASS, TREAD, PADDED, CONTAINER, HEAT_TILE);

    /** The grades and the paints: every set of plate blocks. */
    public static final List<HullGrade> EVERY = java.util.stream.Stream.concat(ALL.stream(), PAINTS.stream()).toList();

    private static HullGrade paint(String name, String title, MapColor color) {
        return new HullGrade(name, title, color, STANDARD.hardness(), STANDARD.blast(), STANDARD.mass(), STANDARD.sound());
    }

    /** The dye that paints eight Hull Plates into this, or none for a grade. */
    public java.util.Optional<net.minecraft.world.item.DyeColor> paintDye() {
        return java.util.Optional.ofNullable(switch (name) {
            case "plum_hull_plating" -> net.minecraft.world.item.DyeColor.PURPLE;
            case "cyan_hull_plating" -> net.minecraft.world.item.DyeColor.CYAN;
            case "pale_hull_plating" -> net.minecraft.world.item.DyeColor.WHITE;
            case "dark_hull_plating" -> net.minecraft.world.item.DyeColor.BLACK;
            case "hazard_plating" -> net.minecraft.world.item.DyeColor.YELLOW;
            case "steel_hull_plating" -> net.minecraft.world.item.DyeColor.LIGHT_GRAY;
            case "freighter_hull_plating" -> net.minecraft.world.item.DyeColor.GREEN;
            case "brass_hull_plating" -> net.minecraft.world.item.DyeColor.ORANGE;
            case "tread_plating" -> net.minecraft.world.item.DyeColor.GRAY;
            case "padded_plating" -> net.minecraft.world.item.DyeColor.BROWN;
            case "container_plating" -> net.minecraft.world.item.DyeColor.RED;
            case "heat_tile_plating" -> net.minecraft.world.item.DyeColor.BLUE;
            default -> null;
        });
    }

    public String slab() {
        return name + "_slab";
    }

    public String stairs() {
        return name + "_stairs";
    }

    /** The block of its other shapes ({@link ShapedPlateBlock}). */
    public String shaped() {
        return name + "_shaped";
    }

    /** The block it is once a marking is painted into one of its sides ({@link StenciledPlateBlock}). */
    public String stenciled() {
        return name + "_stenciled";
    }
}
