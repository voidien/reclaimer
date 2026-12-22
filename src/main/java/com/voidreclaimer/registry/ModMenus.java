package com.voidreclaimer.registry;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.BodyInventoryMenu;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, VoidReclaimer.MOD_ID);

    /** The body's inventory: the slots its storage unlocks, in place of the vanilla inventory (no armor or crafting slots). */
    public static final Supplier<MenuType<BodyInventoryMenu>> BODY_INVENTORY = MENUS.register("body_inventory",
            () -> new MenuType<>(BodyInventoryMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** A Probe Launcher: its slots and numbers. */
    public static final Supplier<MenuType<com.voidreclaimer.probe.ProbeMenu>> PROBE_LAUNCHER = MENUS.register("probe_launcher",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.probe.ProbeMenu::new));
    /** A Data Monolith: its state and its tributes. */
    public static final Supplier<MenuType<com.voidreclaimer.monolith.MonolithMenu>> MONOLITH = MENUS.register("monolith",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.monolith.MonolithMenu::new));

    /** A Fabricator: what the body can make, its queue and its output. */
    public static final Supplier<MenuType<com.voidreclaimer.fabricator.FabricatorMenu>> FABRICATOR = MENUS.register("fabricator",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.fabricator.FabricatorMenu::new));
    /** A Gravity Generator: its settings, no slots. */
    public static final Supplier<MenuType<com.voidreclaimer.station.GravityGeneratorMenu>> GRAVITY_GENERATOR = MENUS.register("gravity_generator",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.station.GravityGeneratorMenu::new));
    /** An Artificial Mass block: its mass, no slots. */
    public static final Supplier<MenuType<com.voidreclaimer.station.ArtificialMassMenu>> ARTIFICIAL_MASS = MENUS.register("artificial_mass",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.station.ArtificialMassMenu::new));

    /** A Repair Bay: its frame and the vessel it holds, no slots. */
    public static final Supplier<MenuType<com.voidreclaimer.station.RepairBayMenu>> REPAIR_BAY = MENUS.register("repair_bay",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.station.RepairBayMenu::new));

    /** A Station Anchor: its chest, a page at a time. */
    public static final Supplier<MenuType<com.voidreclaimer.station.StationAnchorMenu>> STATION_ANCHOR = MENUS.register("station_anchor",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.station.StationAnchorMenu::new));
    public static final Supplier<MenuType<com.voidreclaimer.station.StationCoreMenu>> STATION_CORE = MENUS.register("station_core",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.station.StationCoreMenu::new));

    /** A Matter Extractor: its output, taken from by hand (black holes Phase 6, step 9b). */
    public static final Supplier<MenuType<com.voidreclaimer.blackhole.MatterExtractorMenu>> MATTER_EXTRACTOR = MENUS.register("matter_extractor",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.blackhole.MatterExtractorMenu::new));

    /** A fitted Runner: its two filters and why its bot stands still. */
    public static final Supplier<MenuType<com.voidreclaimer.body.runner.RunnerMenu>> RUNNER = MENUS.register("runner",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(com.voidreclaimer.body.runner.RunnerMenu::new));

    private ModMenus() {}
}
