package com.voidreclaimer.registry;

import com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The plain items of the nebula chains, named as in the design doc. They do nothing by themselves: Create machines and the
 * Replicator make and use them. Registered into {@link ModItems#ITEMS}; {@link #init()} loads this class in time.
 */
public final class ModMaterials {
    /** One material: its registry name, and its English name for the lang file. */
    public record Material(String id, String name, DeferredItem<? extends Item> item) {}

    /** The transitional item of a Sequenced Assembly recipe: its registry name and English name. */
    public record Incomplete(String id, String name, DeferredItem<SequencedAssemblyItem> item) {}

    public static final List<Material> ALL = new ArrayList<>();
    public static final List<Incomplete> INCOMPLETE = new ArrayList<>();

    // Components (the owner's answers of 2026-11-05): what machines and parts are built from. Each is a kind in the datapack registry
    // void_reclaimer:component_kind, and an item tag (#void_reclaimer:components/<name>) says what else counts as one.
    public static final DeferredItem<Item> PLATE = add("plate", "Plate");
    public static final DeferredItem<Item> MOTOR = add("motor", "Motor");
    public static final DeferredItem<Item> CIRCUIT = add("circuit", "Circuit");
    public static final DeferredItem<Item> POWER_CELL = add("power_cell", "Power Cell");
    public static final DeferredItem<Item> SUPERCONDUCTOR = add("superconductor", "Superconductor");
    // Ice nebula
    public static final DeferredItem<Item> RAW_ICE_SHARDS = add("raw_ice_shards", "Raw Ice Shards");
    public static final DeferredItem<Item> CRUSHED_CRYO_ICE = add("crushed_cryo_ice", "Crushed Cryo-Ice");
    public static final DeferredItem<Item> COOLANT_FRAME_PLATE = add("coolant_frame_plate", "Coolant Frame Plate");
    // Carbon nebula
    public static final DeferredItem<Item> CARBON_FLAKES = add("carbon_flakes", "Carbon Flakes");
    public static final DeferredItem<Item> FINE_CARBON_POWDER = add("fine_carbon_powder", "Fine Carbon Powder");
    public static final DeferredItem<Item> CARBON_PASTE = add("carbon_paste", "Carbon Paste");
    public static final DeferredItem<Item> CARBON_COMPOSITE_PLATE = add("carbon_composite_plate", "Carbon Composite Plate");
    public static final DeferredItem<Item> SILICON_CARBIDE_SLURRY = add("silicon_carbide_slurry", "Silicon-Carbide Slurry");
    public static final DeferredItem<Item> THERMAL_SHIELDING_TILE = add("thermal_shielding_tile", "Thermal Shielding Tile");
    public static final DeferredItem<Item> SILICON_CARBIDE_COATING = add("silicon_carbide_coating", "Silicon-Carbide Coating");
    public static final DeferredItem<Item> VOID_ALLOY = add("void_alloy", "Void Alloy");
    /**
     * Found only round a black hole, pulled out of it by a Matter Extractor (black holes Phase 6, the owner's idea of 2026-11-08: "a new
     * exotic matter found only here"): no recipe makes it, and what it is used in comes later.
     */
    public static final DeferredItem<Item> EXOTIC_MATTER = add("exotic_matter", "Exotic Matter");
    public static final DeferredItem<Item> HIGH_PURITY_GRAPHITE = add("high_purity_graphite", "High-Purity Graphite");
    public static final DeferredItem<Item> CARBON_THREAD = add("carbon_thread", "Carbon Thread");
    // Silicon nebula
    public static final DeferredItem<Item> SILICON_GRIT = add("silicon_grit", "Silicon Grit");
    public static final DeferredItem<Item> PURE_SILICON_DUST = add("pure_silicon_dust", "Pure Silicon Dust");
    public static final DeferredItem<Item> QUARTZ_WAFER = add("quartz_wafer", "Quartz Wafer");
    /** Lies on a Depot under a Spout of Liquid Silicon, which casts a Quartz Wafer in it; the mould stays (n1126a-spout-casts-on-empty). */
    public static final DeferredItem<Item> WAFER_MOULD = add("wafer_mould", "Wafer Mould");
    public static final DeferredItem<Item> DOPED_SILICON_INGOT = add("doped_silicon_ingot", "Doped Silicon Ingot");
    public static final DeferredItem<Item> HIGH_EFFICIENCY_SOLAR_CELL = add("high_efficiency_solar_cell", "High-Efficiency Solar Cell");
    public static final DeferredItem<Item> ADVANCED_SENSOR_UNIT = add("advanced_sensor_unit", "Advanced Sensor Unit");
    // Metallic nebula
    public static final DeferredItem<Item> METALLIC_GRAINS = add("metallic_grains", "Metallic Grains");
    public static final DeferredItem<Item> REFINED_METAL_NODULE = add("refined_metal_nodule", "Refined Metal Nodule");
    public static final DeferredItem<Item> MICRO_ALLOY_SHEET = add("micro_alloy_sheet", "Micro-Alloy Sheet");
    // Cross-nebula machinery
    public static final DeferredItem<Item> HIGH_OUTPUT_SOLAR_SAIL = add("high_output_solar_sail", "High-Output Solar Sail");

    /** The transitional item of the solar sail's Sequenced Assembly recipe. */
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_SOLAR_SAIL =
            incomplete("incomplete_high_output_solar_sail", "Incomplete High-Output Solar Sail");

    // Zero-G Precision Frame, the base of the megastructure and machinery recipes
    public static final DeferredItem<Item> ZERO_G_PRECISION_FRAME = add("zero_g_precision_frame", "Zero-G Precision Frame");
    public static final DeferredItem<Item> DYSON_SWARM_SATELLITE_PAYLOAD = add("dyson_swarm_satellite_payload", "Dyson Swarm Satellite Payload");
    public static final DeferredItem<Item> DYSON_SHELL_TRUSS_MODULE = add("dyson_shell_truss_module", "Dyson Shell Truss Module");
    /** A material that can also be placed: a block item, with the same id it always had. */
    public static final DeferredItem<net.minecraft.world.item.BlockItem> RCS_THRUSTER = addBlock("rcs_thruster", "RCS Thruster", ModBlocks.RCS_THRUSTER);
    public static final DeferredItem<net.minecraft.world.item.BlockItem> REACTION_WHEEL_GYROSCOPE = addBlock("reaction_wheel_gyroscope", "Reaction Wheel Gyroscope", ModBlocks.GYROSCOPE);
    public static final DeferredItem<Item> ATMOSPHERIC_CATALYST_CORE = add("atmospheric_catalyst_core", "Atmospheric Catalyst Core");

    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_FRAME = incomplete("incomplete_zero_g_precision_frame", "Incomplete Zero-G Precision Frame");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_SWARM_PAYLOAD =
            incomplete("incomplete_dyson_swarm_satellite_payload", "Incomplete Dyson Swarm Satellite Payload");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_TRUSS_MODULE =
            incomplete("incomplete_dyson_shell_truss_module", "Incomplete Dyson Shell Truss Module");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_RCS_THRUSTER = incomplete("incomplete_rcs_thruster", "Incomplete RCS Thruster");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_GYROSCOPE =
            incomplete("incomplete_reaction_wheel_gyroscope", "Incomplete Reaction Wheel Gyroscope");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_CATALYST_CORE =
            incomplete("incomplete_atmospheric_catalyst_core", "Incomplete Atmospheric Catalyst Core");
    public static final DeferredItem<SequencedAssemblyItem> INCOMPLETE_QUANTUM_RECEIVER =
            incomplete("incomplete_quantum_receiver", "Incomplete Sub-Light Quantum Receiver");

    private ModMaterials() {}

    private static DeferredItem<SequencedAssemblyItem> incomplete(String id, String name) {
        DeferredItem<SequencedAssemblyItem> item = ModItems.ITEMS.register(id, () -> new SequencedAssemblyItem(new Item.Properties()));
        INCOMPLETE.add(new Incomplete(id, name, item));
        return item;
    }

    private static DeferredItem<Item> add(String id, String name) {
        // A DescribedItem is a plain item that shows its item.void_reclaimer.<id>.tooltip line when the lang has one.
        DeferredItem<Item> item = ModItems.ITEMS.<Item>registerItem(id, DescribedItem::new);
        ALL.add(new Material(id, name, item));
        return item;
    }

    private static DeferredItem<net.minecraft.world.item.BlockItem> addBlock(String id, String name, net.neoforged.neoforge.registries.DeferredBlock<?> block) {
        DeferredItem<net.minecraft.world.item.BlockItem> item = ModItems.ITEMS.registerSimpleBlockItem(id, block);
        ALL.add(new Material(id, name, item));
        return item;
    }

    /** Loads the class so its items are registered before the item registry event. */
    public static void init() {}
}
