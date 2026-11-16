package com.voidreclaimer.asteroid;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.asteroid.AsteroidVein;
import com.voidreclaimer.dust.DustKinds;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/** The veins the mod ships. Each ore has a rock it belongs to and a size of asteroid it starts at, so a kind of ore means a kind of trip. */
public final class BuiltinVeins {
    /** Half-widths: any rock, a large body, the middle of the large ones, the biggest large ones, a giant. */
    private static final double ANY = 0.0;
    private static final double LARGE = 18.0;
    private static final double BIG = 30.0;
    private static final double HUGE = 40.0;
    private static final double GIANT = 100.0;
    /** How far in Void Alloy starts: it never shows on the surface. */
    private static final double DEEP = 0.6;

    public static final Map<ResourceKey<AsteroidVein>, AsteroidVein> ALL = build();

    private BuiltinVeins() {}

    private static Map<ResourceKey<AsteroidVein>, AsteroidVein> build() {
        Map<ResourceKey<AsteroidVein>, AsteroidVein> veins = new LinkedHashMap<>();
        ore(veins, "iron", List.of(DustKinds.METALLIC), ANY, 0.06, 5.0);
        ore(veins, "copper", List.of(DustKinds.SILICATE), ANY, 0.06, 5.0);
        ore(veins, "coal", List.of(DustKinds.CARBON), ANY, 0.08, 6.0);
        ore(veins, "zinc", List.of(DustKinds.SILICATE), LARGE, 0.05, 5.0);
        ore(veins, "lead", List.of(DustKinds.CARBON), LARGE, 0.05, 5.0);
        ore(veins, "lithium", List.of(DustKinds.ICE), LARGE, 0.05, 5.0);
        ore(veins, "nickel", List.of(DustKinds.METALLIC), BIG, 0.04, 5.0);
        ore(veins, "gold", List.of(DustKinds.METALLIC, DustKinds.SILICATE), HUGE, 0.02, 4.0);
        // Quartz on any silicate rock and redstone in large metallic and carbon ones: both go into Electron Tubes, so neither is rare.
        ore(veins, "quartz", List.of(DustKinds.SILICATE), ANY, 0.05, 5.0);
        ore(veins, "redstone", List.of(DustKinds.METALLIC, DustKinds.CARBON), LARGE, 0.05, 5.0);
        ore(veins, "platinum", List.of(DustKinds.METALLIC), BIG, 0.03, 4.0);
        // The stones, ice and snow, as blobs in the rock of their kind: building stone, andesite for Create, TFMG's ore stones, and ice for water.
        stone(veins, "granite", List.of(DustKinds.SILICATE), ANY, 0.03, 7.0);
        stone(veins, "diorite", List.of(DustKinds.SILICATE), ANY, 0.03, 7.0);
        stone(veins, "andesite", List.of(DustKinds.SILICATE, DustKinds.METALLIC), ANY, 0.04, 7.0);
        stone(veins, "tuff", List.of(DustKinds.SILICATE), LARGE, 0.02, 6.0);
        stone(veins, "calcite", List.of(DustKinds.SILICATE), LARGE, 0.02, 6.0);
        stone(veins, "deepslate", List.of(DustKinds.METALLIC), LARGE, 0.03, 7.0);
        stone(veins, "asurine", List.of(DustKinds.SILICATE), LARGE, 0.02, 6.0);
        stone(veins, "veridium", List.of(DustKinds.SILICATE), LARGE, 0.02, 6.0);
        stone(veins, "limestone", List.of(DustKinds.SILICATE), ANY, 0.02, 6.0);
        stone(veins, "crimsite", List.of(DustKinds.METALLIC), LARGE, 0.02, 6.0);
        stone(veins, "ochrum", List.of(DustKinds.METALLIC), BIG, 0.02, 6.0);
        stone(veins, "scoria", List.of(DustKinds.CARBON), ANY, 0.03, 6.0);
        stone(veins, "scorchia", List.of(DustKinds.CARBON), LARGE, 0.02, 6.0);
        stone(veins, "bauxite", List.of(DustKinds.METALLIC), LARGE, 0.02, 6.0);
        stone(veins, "galena", List.of(DustKinds.METALLIC), LARGE, 0.02, 6.0);
        stone(veins, "lignite", List.of(DustKinds.CARBON), ANY, 0.03, 6.0);
        stone(veins, "sulfur", List.of(DustKinds.CARBON), LARGE, 0.02, 5.0);
        stone(veins, "clear_ice", List.of(DustKinds.ICE), ANY, 0.05, 6.0);
        stone(veins, "packed_ice", List.of(DustKinds.ICE), ANY, 0.04, 6.0);
        stone(veins, "snow", List.of(DustKinds.ICE), ANY, 0.04, 6.0);
        stone(veins, "powder_snow", List.of(DustKinds.ICE), LARGE, 0.02, 4.0);
        rich(veins, "silicate", DustKinds.SILICATE);
        rich(veins, "ice", DustKinds.ICE);
        rich(veins, "carbon", DustKinds.CARBON);
        rich(veins, "metallic", DustKinds.METALLIC);
        veins.put(key("void_alloy"), new AsteroidVein(VoidReclaimer.id("asteroid_void_alloy_ore"), List.of(), GIANT, 0.01, 3.0, DEEP));
        return Map.copyOf(veins);
    }

    private static void ore(Map<ResourceKey<AsteroidVein>, AsteroidVein> veins, String name, List<ResourceLocation> kinds, double minRadius, double share, double width) {
        veins.put(key(name), new AsteroidVein(VoidReclaimer.id("asteroid_" + name + "_ore"), kinds, minRadius, share, width, 0.0));
    }

    private static void stone(Map<ResourceKey<AsteroidVein>, AsteroidVein> veins, String name, List<ResourceLocation> kinds, double minRadius, double share, double width) {
        // Stone and ice are building blocks, not riches: they fill the same share near spawn and far out.
        veins.put(key(name), new AsteroidVein(VoidReclaimer.id("asteroid_" + name), kinds, minRadius, share, width, 0.0, 0.0));
    }

    private static void rich(Map<ResourceKey<AsteroidVein>, AsteroidVein> veins, String name, ResourceLocation kind) {
        veins.put(key("rich_" + name), new AsteroidVein(VoidReclaimer.id("rich_asteroid_" + name), List.of(kind), ANY, 0.03, 4.0, 0.0));
    }

    private static ResourceKey<AsteroidVein> key(String name) {
        return ResourceKey.create(VoidReclaimerRegistries.ASTEROID_VEIN, VoidReclaimer.id(name));
    }
}
