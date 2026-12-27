package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.milestone.Milestone;
import com.voidreclaimer.api.replicator.ReplicatorCategory;
import com.voidreclaimer.component.ComponentKinds;
import com.voidreclaimer.component.ComponentPrices;
import com.voidreclaimer.component.ComponentPrices.Take;
import com.voidreclaimer.link.ShellPrices;
import com.voidreclaimer.machine.ConfigChoiceCondition;
import com.voidreclaimer.machine.ConfigCondition;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.registry.ModItems;
import com.voidreclaimer.registry.ModMaterials;
import com.voidreclaimer.registry.ModTags;
import com.voidreclaimer.replicator.DustCost;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.ReplicatorCategories;
import com.voidreclaimer.replicator.ReplicatorRecipe;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** Replicator recipes. Costs are metallic / silicate / ice / carbon dust; times are in seconds. */
public final class ModRecipeProvider extends RecipeProvider {
    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        aeronautics(output);
        // The Awakening recipes whose dust covers a component also take one (the owner's answer of 2026-11-16, "every recipe whose dust covers a
        // component, tier by tier from Awakening"): the Dust Sensor a circuit, the Mk I thruster two plates, the Rotor Arm a plate. Each keeps its old
        // dust as the second price, for a body that holds none.
        replicator(output, "dust_sensor", ModItems.DUST_SENSOR.get(), 1, DustCost.of(10, 15, 0, 5), Take.none().circuits(1), 20,
                ReplicatorCategories.MODULES, Milestones.AWAKENING);
        replicator(output, "cloud_collector", ModItems.CLOUD_COLLECTOR.get(), 1, DustCost.of(30, 25, 15, 20), Take.none().circuits(1).plates(2), 60,
                ReplicatorCategories.MODULES, Milestones.DIVERSIFIED);
        // The portal waits for Dyson tier 2, 51 satellites (the owner's answer of 2026-11-02): Earth comes after the Sphere is started.
        replicator(output, "portal_frame", ModItems.PORTAL_FRAME.get(), 8, DustCost.of(40, 32, 24, 16), 20,
                ReplicatorCategories.BLOCKS, Milestones.DYSON_TIER_2);
        replicator(output, "terraforming_spire", ModItems.TERRAFORMING_SPIRE.get(), 1, DustCost.of(60, 50, 40, 50), Take.none().cells(2), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // The Matter Extractor (black holes Phase 6 PR 5): a placeholder price, row n1130a-bh6-price: at Dyson tier 2, with 4 Void Alloy.
        output.accept(VoidReclaimer.id("replicator/matter_extractor"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.MATTER_EXTRACTOR.get())),
                DustCost.of(400, 300, 200, 300), 180 * 20, ReplicatorCategories.BLOCKS, Milestones.DYSON_TIER_2, Optional.empty(), Optional.empty(),
                voidAlloy(4)), null);
        // With the Spire, at Starship (the Oxygen Calls page, 2026-11-19): a placeholder price, glass and a planted bed.
        replicator(output, "greenhouse", ModItems.GREENHOUSE.get(), 1, DustCost.of(30, 20, 40, 20), Take.none().plates(1), 40,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "chemical_thruster", ModItems.CHEMICAL_THRUSTER.get(), 1, DustCost.of(60, 40, 30, 40), Take.none().motors(2).plates(2), 40,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "ion_thruster", ModItems.ION_THRUSTER.get(), 1, DustCost.of(50, 50, 40, 30), Take.none().cells(1).circuits(1), 40,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicatorNamingKeys(output, "helm", ModItems.HELM.get(), DustCost.of(40, 30, 20, 50), Take.none().circuits(2), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP, "key.forward", "key.left", "key.back", "key.right", "key.jump",
                "key.sneak", "key.void_reclaimer.roll_left", "key.void_reclaimer.roll_right", "key.void_reclaimer.pitch_up",
                "key.void_reclaimer.pitch_down", "key.void_reclaimer.yaw_left", "key.void_reclaimer.yaw_right", "key.void_reclaimer.free_look");
        // The Crew Station (multi-seat bridges, 2026-12-24): a chair with a small console, a little under the Helm it is no use without. A draft.
        replicator(output, "crew_station", ModItems.CREW_STATION.get(), 1, DustCost.of(30, 20, 20, 40), Take.none().circuits(1), 40,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // The Hull Camera, at the Helm's step (the owner's call cam-recipe, 2026-12-16): a circuit, a plate and glass, at a placeholder
        // price. The glass is an input of its own beside the components; the dust-only price stands for all three.
        DustCost cameraBase = DustCost.of(20, 20, 10, 20);
        Take cameraTake = Take.none().circuits(1).plates(1);
        output.accept(VoidReclaimer.id("replicator/hull_camera"), twoPrices(new ReplicatorRecipe(List.of(new ItemStack(ModItems.HULL_CAMERA.get())),
                ComponentPrices.swap(cameraBase, cameraTake), 30 * 20, ReplicatorCategories.BLOCKS, Milestones.STARSHIP, Optional.empty(), Optional.empty(),
                java.util.stream.Stream.concat(componentInputs(cameraTake).stream(),
                        java.util.stream.Stream.of(SizedIngredient.of(net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS_COLORLESS, 1))).toList()),
                cameraBase, cameraTake), null);
        // The Video Screen, at the Helm's step beside the camera (cam-recipe): two circuits and glass, at a placeholder price; the glass an
        // input of its own, as the camera's.
        DustCost screenBase = DustCost.of(30, 20, 10, 20);
        Take screenTake = Take.none().circuits(2);
        output.accept(VoidReclaimer.id("replicator/video_screen"), twoPrices(new ReplicatorRecipe(List.of(new ItemStack(ModItems.VIDEO_SCREEN.get())),
                ComponentPrices.swap(screenBase, screenTake), 30 * 20, ReplicatorCategories.BLOCKS, Milestones.STARSHIP, Optional.empty(), Optional.empty(),
                java.util.stream.Stream.concat(componentInputs(screenTake).stream(),
                        java.util.stream.Stream.of(SizedIngredient.of(net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS_COLORLESS, 1))).toList()),
                screenBase, screenTake), null);
        // The Wall Screen does all the Video Screen does, so it costs the same.
        output.accept(VoidReclaimer.id("replicator/wall_screen"), twoPrices(new ReplicatorRecipe(List.of(new ItemStack(ModItems.WALL_SCREEN.get())),
                ComponentPrices.swap(screenBase, screenTake), 30 * 20, ReplicatorCategories.BLOCKS, Milestones.STARSHIP, Optional.empty(), Optional.empty(),
                java.util.stream.Stream.concat(componentInputs(screenTake).stream(),
                        java.util.stream.Stream.of(SizedIngredient.of(net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS_COLORLESS, 1))).toList()),
                screenBase, screenTake), null);
        // The Feed Card, at the Helm's step beside the camera (cam-recipe): a circuit, at the Sensor Card's placeholder price.
        replicator(output, "feed_card", ModItems.FEED_CARD.get(), 1, DustCost.of(10, 10, 0, 5), Take.none().circuits(1), 15,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "station_core", ModItems.STATION_CORE.get(), 1, DustCost.of(80, 60, 40, 100), Take.none().cells(1).circuits(2), 120,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "docking_clamp", ModItems.DOCKING_CLAMP.get(), 1, DustCost.of(40, 30, 10, 60), Take.none().motors(1).plates(2), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // A whole Docking Collar, eight pieces: a Docking Clamp and the tube section it is built into, so it is no cheaper dock (station-pieces, 2026-12-25).
        replicator(output, "docking_collar", ModItems.TUBES.get("docking_collar").get(), 8, DustCost.of(46, 30, 10, 60), Take.none().motors(1).plates(4), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.TUBES.get("docking_collar").get(), 8)
                .define('#', ModItems.TUBES.get("tube_section").get()).define('C', ModItems.DOCKING_CLAMP.get()).pattern("###").pattern("#C#").pattern("###")
                .unlockedBy("has_docking_clamp", has(ModItems.DOCKING_CLAMP.get())).save(output, VoidReclaimer.id("hull/docking_collar"));
        // Nine Hangar Cradles, a pad three by three, at the Docking Clamp's price with more plate (a draft for the owner, 2026-12-24).
        replicator(output, "hangar_cradle", ModItems.HANGAR_CRADLE.get(), 9, DustCost.of(40, 30, 10, 60), Take.none().motors(1).plates(4), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // The Repair Bay and its frame, with the Docking Clamp (the owner's answers of 2026-12-18; the times and the frame's dust are
        // placeholders, the crash plan's bay-blocks note).
        replicator(output, "repair_bay", ModItems.REPAIR_BAY.get(), 1, DustCost.of(112, 112, 40, 240), Take.none().motors(4).plates(8).circuits(2), 180,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "repair_bay_frame", ModItems.REPAIR_BAY_FRAME.get(), 8, DustCost.of(4, 4, 0, 8), Take.none().plates(1), 10,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // Where vessels and stations open, so a blueprint saved from one can be printed (placeholder price, Running page row n1115b-printer-unlock).
        replicator(output, "blueprint_printer", ModItems.BLUEPRINT_PRINTER.get(), 1, DustCost.of(50, 40, 20, 60), Take.none().motors(1).circuits(2), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "asteroid_tug", ModItems.ASTEROID_TUG.get(), 1, DustCost.of(50, 40, 10, 60), Take.none().motors(2).circuits(1), 60,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // The Mag Clamp reached main with no recipe, so it could not be made: the Starship tier, where ships begin (the owner's pick of 2026-11-16, the
        // Next Stretch Calls page), at a placeholder a little above the Docking Clamp (a default taken alone, Running page row t1116a-mag-clamp-price).
        replicator(output, "mag_clamp", ModItems.MAG_CLAMP.get(), 1, DustCost.of(60, 40, 20, 60), Take.none().motors(2).circuits(1), 90,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "uplink_seat", ModItems.UPLINK_SEAT.get(), 1, DustCost.of(40, 30, 20, 40), Take.none().circuits(1), 60,
                ReplicatorCategories.BLOCKS, Milestones.EXPANSION);
        replicator(output, "relay", ModItems.RELAY.get(), 1, DustCost.of(60, 45, 30, 60), Take.none().circuits(2).cells(1), 90,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // The owner's answer of 2026-11-10: a Gravity Generator is built round one Dense Core, the heart of a big asteroid.
        output.accept(VoidReclaimer.id("replicator/gravity_generator"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.GRAVITY_GENERATOR.get())), DustCost.of(90, 60, 30, 60), 120 * 20,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP, Optional.empty(), Optional.empty(),
                List.of(SizedIngredient.of(ModItems.DENSE_CORE.get(), 1))), null);
        // The owner's answers of 2026-11-10 and 2026-11-11: dust and two Dense Cores, twice the generator's one.
        output.accept(VoidReclaimer.id("replicator/artificial_mass"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.ARTIFICIAL_MASS.get())), DustCost.of(120, 40, 20, 40), 120 * 20,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP, Optional.empty(), Optional.empty(),
                List.of(SizedIngredient.of(ModItems.DENSE_CORE.get(), 2))), null);
        output.accept(VoidReclaimer.id("replicator/data_monolith"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.DATA_MONOLITH.get())), DustCost.of(600, 450, 300, 400), 300 * 20,
                ReplicatorCategories.BLOCKS, Milestones.EARTHFALL, Optional.empty(), Optional.empty(),
                List.of(SizedIngredient.of(ModMaterials.VOID_ALLOY.get(), 4), SizedIngredient.of(ModMaterials.MICRO_ALLOY_SHEET.get(), 8))), null);
        output.accept(VoidReclaimer.id("replicator/shield_pylon"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.SHIELD_PYLON.get())), DustCost.of(800, 600, 400, 500), 300 * 20,
                ReplicatorCategories.BLOCKS, Milestones.RESTORATION, Optional.empty(), Optional.empty(),
                List.of(SizedIngredient.of(ModMaterials.VOID_ALLOY.get(), 8), SizedIngredient.of(ModMaterials.MICRO_ALLOY_SHEET.get(), 16))), null);
        // Shield Cells are made in a Fabricator too (the owner, 2026-12-22): the same dust, alloy, milestone and time, and the energy the
        // Replicator spends in that time (1.5 a second). A pylon wants 64, and a Fabricator pays from linked storage and takes orders.
        List<ItemStack> cells = List.of(new ItemStack(ModItems.SHIELD_CELL.get()), new ItemStack(ModItems.SHIELD_CELL.get()));
        DustCost cellDust = DustCost.of(120, 90, 60, 90);
        List<SizedIngredient> cellAlloy = List.of(SizedIngredient.of(ModMaterials.VOID_ALLOY.get(), 1));
        output.accept(VoidReclaimer.id("replicator/shield_cell"), new ReplicatorRecipe(cells, cellDust, 60 * 20,
                ReplicatorCategories.BLOCKS, Milestones.RESTORATION, Optional.empty(), Optional.empty(), cellAlloy), null);
        output.accept(VoidReclaimer.id("fabricator/shield_cell"), new com.voidreclaimer.fabricator.FabricatingRecipe(cells, cellAlloy, cellDust, 90f, 60 * 20,
                Optional.of(Milestones.RESTORATION)), null);
        output.accept(VoidReclaimer.id("replicator/pylon_stone"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.PYLON_STONE.get(), 64)), DustCost.of(40, 30, 20, 30), 15 * 20,
                ReplicatorCategories.BLOCKS, Milestones.RESTORATION, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(ModMaterials.MICRO_ALLOY_SHEET.get(), 1))), null);
        output.accept(VoidReclaimer.id("replicator/monolith_stone"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.MONOLITH_STONE.get(), 16)), DustCost.of(30, 20, 10, 20), 15 * 20,
                ReplicatorCategories.BLOCKS, Milestones.EARTHFALL, Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(ModMaterials.MICRO_ALLOY_SHEET.get(), 1))), null);
        shell(output, ShellPrices.CHEAP, DustCost.of(30, 30, 20, 20), 60, DustCost.of(45, 45, 30, 30), 90, DustCost.of(60, 60, 40, 40), 120,
                DustCost.of(110, 85, 40, 55), 180);
        shell(output, ShellPrices.REDUCED, DustCost.of(85, 50, 0, 5), 90, DustCost.of(105, 70, 15, 25), 135, DustCost.of(160, 110, 30, 50), 180,
                DustCost.of(335, 250, 115, 170), 360);
        shell(output, ShellPrices.PARTS, DustCost.of(115, 65, 0, 5), 120, DustCost.of(140, 90, 20, 30), 180, DustCost.of(215, 150, 40, 70), 240,
                DustCost.of(445, 330, 150, 225), 480);
        shell(output, ShellPrices.PREMIUM, DustCost.of(140, 80, 0, 5), 150, DustCost.of(170, 110, 25, 35), 225, DustCost.of(265, 185, 50, 85), 300,
                DustCost.of(560, 415, 190, 285), 600);
        machineRecipe(output, "holo_projector", ModItems.HOLO_PROJECTOR.get(), DustCost.of(30, 40, 10, 20), Take.none().circuits(2), "holoProjector", Milestones.DIVERSIFIED);
        replicator(output, "portal_igniter", ModItems.PORTAL_IGNITER.get(), 1, DustCost.of(12, 10, 8, 12), 15,
                ReplicatorCategories.TOOLS, Milestones.DYSON_TIER_2);
        replicator(output, "planetary_grid", ModItems.PLANETARY_GRID.get(), 1, DustCost.of(10, 15, 5, 10), 10,
                ReplicatorCategories.TOOLS, Milestones.EARTHFALL);
        replicator(output, "scaffold", ModItems.SCAFFOLD.get(), 8, DustCost.of(0, 8, 0, 0), 5,
                ReplicatorCategories.BLOCKS, Milestones.AWAKENING);
        // First Dust, the early-component reprice's second tier (the owner's answer of 2026-11-16, "every recipe whose dust covers a component,
        // tier by tier"): plates and circuits only, since a motor needs a Create part this early; the dust alone stays as the second price.
        replicator(output, "salvage_tool", ModItems.SALVAGE_TOOL.get(), 1, DustCost.of(15, 5, 0, 0), Take.none().plates(2), 30,
                ReplicatorCategories.TOOLS, Milestones.FIRST_DUST);
        replicator(output, "nanite_swarm", ModItems.NANITE_SWARM.get(), 1, DustCost.of(20, 10, 0, 10), Take.none().circuits(1), 40,
                ReplicatorCategories.TOOLS, Milestones.FIRST_DUST);
        replicator(output, "mechanical_drill", ModItems.MECHANICAL_DRILL.get(), 1, DustCost.of(25, 15, 0, 10), Take.none().plates(2), 40,
                ReplicatorCategories.TOOLS, Milestones.FIRST_DUST);
        replicator(output, "matter_harvester", ModItems.MATTER_HARVESTER.get(), 1, DustCost.of(40, 25, 10, 20), Take.none().circuits(1).plates(2), 60,
                ReplicatorCategories.TOOLS, Milestones.FIRST_DUST);
        // Placeholder price: the small starter station core, a fraction of the Station Core's.
        // First Structure, the early-component reprice's third tier (the owner's answer of 2026-11-16, "every recipe whose dust covers a
        // component, tier by tier"): plates and circuits only, as at Awakening and First Dust; the dust alone stays as the second price.
        replicator(output, "station_anchor", ModItems.STATION_ANCHOR.get(), 1, DustCost.of(30, 20, 10, 20), Take.none().circuits(1).plates(2), 60,
                ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        // Placeholder price and milestone: a small station block like the Sky Sensor, opened a step later with the first station.
        replicator(output, "vessel_sensor", ModItems.VESSEL_SENSOR.get(), 1, DustCost.of(30, 20, 10, 20), Take.none().circuits(2), 50,
                ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicatorNamingKeys(output, "tether_anchor", ModItems.TETHER_ANCHOR.get(), DustCost.of(15, 5, 0, 0), Take.none().plates(2), 20,
                ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE, "key.void_reclaimer.recall");
        // Placeholder price and milestone: a small station block, opened with the second dust kind, a little dearer than the Dust Sensor module.
        replicator(output, "sky_sensor", ModItems.SKY_SENSOR.get(), 1, DustCost.of(15, 20, 5, 10), Take.none().circuits(1), 40,
                ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        // The Powered Press (the owner's price, row n1225w-press-price): built round a Mechanical Press, beside 2 Power Cells, 2 circuits, 4 plates
        // and 60 dust. That dust is what it costs beside its components, so it is not a base less what they stand for. The kinds and the time
        // are placeholders.
        output.accept(VoidReclaimer.id("replicator/powered_press"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.POWERED_PRESS.get())),
                DustCost.of(30, 15, 0, 15), 90 * 20, ReplicatorCategories.BLOCKS, Milestones.EXPANSION, Optional.empty(), Optional.empty(),
                List.of(SizedIngredient.of(com.simibubi.create.AllBlocks.MECHANICAL_PRESS.get(), 1), SizedIngredient.of(ComponentKinds.tag(ComponentKinds.POWER_CELL), 2),
                        SizedIngredient.of(ComponentKinds.tag(ComponentKinds.CIRCUIT), 2), SizedIngredient.of(ComponentKinds.tag(ComponentKinds.PLATE), 4))), null);
        // The Recycler (the owner's price, rows n1226c-recycler-*): a Crushing Wheel, a Power Cell, 2 circuits, 4 plates and 40 dust beside them.
        // The kinds, in the Powered Press's own shares, and the time, at its rate for each dust, are placeholders.
        output.accept(VoidReclaimer.id("replicator/recycler"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.RECYCLER.get())),
                DustCost.of(20, 10, 0, 10), 60 * 20, ReplicatorCategories.BLOCKS, Milestones.EXPANSION, Optional.empty(), Optional.empty(),
                List.of(SizedIngredient.of(com.simibubi.create.AllBlocks.CRUSHING_WHEEL.get(), 1), SizedIngredient.of(ComponentKinds.tag(ComponentKinds.POWER_CELL), 1),
                        SizedIngredient.of(ComponentKinds.tag(ComponentKinds.CIRCUIT), 2), SizedIngredient.of(ComponentKinds.tag(ComponentKinds.PLATE), 4))), null);
        // The Ore Prospector's reading as a block, opened with the module (Expansion). The owner's answer of 2026-11-14, "a dearer price or later
        // milestone so the module comes first": it is built round an Ore Prospector, so the module comes first and the block costs one more.
        output.accept(VoidReclaimer.id("replicator/survey_scanner"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.SURVEY_SCANNER.get())),
                ComponentPrices.swap(DustCost.of(40, 30, 20, 30), Take.none().circuits(1)), 60 * 20, ReplicatorCategories.BLOCKS, Milestones.EXPANSION,
                Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(ComponentKinds.tag(ComponentKinds.CIRCUIT), 1),
                        SizedIngredient.of(ModItems.ORE_PROSPECTOR.get(), 1))), null);
        // First Structure is a Backup Core on a platform, so the core opens before it.
        replicator(output, "backup_core", ModItems.BACKUP_CORE.get(), 1, DustCost.of(30, 20, 10, 10), Take.none().circuits(1), 60,
                ReplicatorCategories.BLOCKS, Milestones.FIRST_DUST);

        // Raw nebula items from dust. Amounts and times are placeholders; the design doc doesn't price them.
        ResourceKey<ReplicatorCategory> materials = ReplicatorCategories.MATERIALS;
        rawItems(output, "raw_ice_shards", ModMaterials.RAW_ICE_SHARDS.get(), DustCost.of(0, 0, 8, 0), materials);
        rawItems(output, "carbon_flakes", ModMaterials.CARBON_FLAKES.get(), DustCost.of(0, 0, 0, 8), materials);
        rawItems(output, "silicon_grit", ModMaterials.SILICON_GRIT.get(), DustCost.of(0, 8, 0, 0), materials);
        rawItems(output, "metallic_grains", ModMaterials.METALLIC_GRAINS.get(), DustCost.of(8, 0, 0, 0), materials);
        // The mould a Spout of Liquid Silicon casts a Quartz Wafer in (the owner's answer of 2026-11-26, n1126a-spout-casts-on-empty): cheap,
        // dust only, and not used up. With the Create machines, at Diversified, when a Spout and Liquid Silicon come in reach.
        replicator(output, "wafer_mould", ModMaterials.WAFER_MOULD.get(), 1, DustCost.of(10, 6, 0, 0), 5, materials, Milestones.DIVERSIFIED);
        // Wood, which space has none of (the owner's answers of 2026-11-02): logs and planks from carbon dust. Placeholder prices.
        replicator(output, "oak_log", net.minecraft.world.item.Items.OAK_LOG, 1, DustCost.of(0, 0, 0, 8), 20, materials, Milestones.FIRST_DUST);
        replicator(output, "oak_planks", net.minecraft.world.item.Items.OAK_PLANKS, 4, DustCost.of(0, 0, 0, 8), 20, materials, Milestones.FIRST_DUST);
        // The Fabricator's first recipes (the owner's answers of 2026-11-02): Electron Tubes need crushing and Crushing Wheels need
        // Tubes, so the Fabricator makes both from items, dust and energy. Placeholder prices.
        fabricating(output, "electron_tube", new ItemStack(com.simibubi.create.AllItems.ELECTRON_TUBE.get(), 2),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.IRON_INGOT, 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.REDSTONE, 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.QUARTZ, 1)),
                DustCost.of(4, 4, 0, 0), 8f, 100);
        fabricating(output, "crushing_wheel", new ItemStack(com.simibubi.create.AllBlocks.CRUSHING_WHEEL.get(), 2),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 4),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.ANDESITE, 4)),
                DustCost.of(12, 8, 0, 0), 20f, 300);
        // Space has no kelp (the owner's answers of 2026-11-02: the Fabricator); belts and the Spout need Dried Kelp, the last gap the
        // reachability solver found. From Carbon and Ice dust alone. Placeholder price.
        fabricating(output, "dried_kelp", new ItemStack(net.minecraft.world.item.Items.DRIED_KELP, 4), List.of(), DustCost.of(0, 0, 2, 4), 2f, 40);
        // Wool for Create's three filters, which are a nugget, any wool and a nugget (the owner's answers of 2026-12-21, storage sorting):
        // space has no sheep and no string, so it is spun from Silicate dust alone, like mineral wool. Open from the start.
        fabricating(output, "white_wool", new ItemStack(net.minecraft.world.item.Items.WHITE_WOOL, 2), List.of(), DustCost.of(0, 8, 0, 0), 2f, 40);
        // Super Glue, which holds a vessel's blocks together for the Physics Assembler (the owner's price of 2026-12-22): Create's own iron
        // sheet and nugget, with Carbon and Ice dust in place of its two slimeballs, which space has none of. Open from the start.
        fabricating(output, "super_glue", new ItemStack(com.simibubi.create.AllItems.SUPER_GLUE.get()),
                List.of(new net.neoforged.neoforge.common.crafting.SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.tags.ItemTags.create(
                                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "plates/iron"))), 1),
                        new net.neoforged.neoforge.common.crafting.SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(net.neoforged.neoforge.common.Tags.Items.NUGGETS_IRON), 1)),
                DustCost.of(0, 0, 4, 8), 2f, 40);
        computerParts(output);
        // Create's Wand of Symmetry and Simulated's Plunger Launcher (the owner's yes on n1226z-i-unmakeable-create): their own recipes take an
        // ender pearl and obsidian, and two slimeballs, which nothing in the game gives. Here dust stands for those and the rest is as
        // theirs; two slimeballs are what they are in Super Glue. Open from the start. Placeholder prices.
        var precision = net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.PRECISION_MECHANISM.get(), 1);
        fabricating(output, "wand_of_symmetry", new ItemStack(com.simibubi.create.AllItems.WAND_OF_SYMMETRY.get()),
                List.of(precision, common("ingots/brass", 1), common("glass_blocks", 3)), DustCost.of(0, 8, 4, 4), 4f, 100);
        fabricating(output, "plunger_launcher", new ItemStack(simulated("plunger_launcher")),
                List.of(precision, net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllBlocks.FLUID_PIPE.get(), 1),
                        SizedIngredient.of(simulated("rope_coupling"), 1), common("ingots/copper", 2)),
                DustCost.of(0, 0, 4, 8), 4f, 100);
        // Blueprints (the owner's answers of 2026-11-15): a ship is saved with Create's Empty Schematic, made of paper and light blue dye,
        // neither of which space has. From Carbon and Silicate dust, open from the start. Placeholder price (a default taken alone:
        // Running page row n1115b-empty-schematic).
        fabricating(output, "empty_schematic", new ItemStack(com.simibubi.create.AllItems.EMPTY_SCHEMATIC.get()), List.of(), DustCost.of(0, 2, 0, 4), 2f, 40);
        // The first rotation in space (the owner's answers of 2026-11-04 and 2026-11-08): a Solar Tracker from what survival has before
        // any rotation, made in the Fabricator at First Dust. Placeholder price. A Solar Sail goes into a stronger tracker later.
        fabricating(output, "solar_tracker", new ItemStack(ModItems.SOLAR_TRACKER.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.IRON_INGOT, 3),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllBlocks.SHAFT.get(), 1)),
                DustCost.of(10, 20, 0, 0), 20f, 200);
        // The stronger tracker (the owner's answer of 2026-11-08): a first tracker round a High-Output Solar Sail, so it follows
        // Starship. Placeholder price.
        fabricating(output, "solar_tracker_mk2", new ItemStack(ModItems.SOLAR_TRACKER_MK2.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(ModItems.SOLAR_TRACKER.get(), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(ModMaterials.HIGH_OUTPUT_SOLAR_SAIL.get(), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 4)),
                DustCost.of(40, 60, 0, 20), Take.none().motors(1).circuits(1), 60f, 400);
        // Forge Energy before any rotation (the owner's answers of 2026-11-08): a cheap panel at First Dust. Placeholder price.
        fabricating(output, "solar_panel", new ItemStack(ModItems.SOLAR_PANEL.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.IRON_INGOT, 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.REDSTONE, 1)),
                DustCost.of(4, 16, 0, 0), 10f, 100);
        // Eight panels' worth of sheet for eight panels and a hull plate, so it is no cheaper way to power (n1225d-station, 2026-12-25).
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.SOLAR_WING.get())
                .define('S', ModItems.SOLAR_PANEL.get()).define('#', com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name()).block().get()).pattern("SSS").pattern("S#S").pattern("SSS")
                .unlockedBy("has_solar_panel", has(ModItems.SOLAR_PANEL.get())).save(output, VoidReclaimer.id("hull/folded_solar_wing"));
        // Steam (the owner's answers of 2026-11-08): copper sheets need a press, so the turbine follows the first trackers. Placeholder price.
        fabricating(output, "steam_turbine", new ItemStack(ModItems.STEAM_TURBINE.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.COPPER_SHEET.get(), 4),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(ModItems.HEATER.get(), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllBlocks.SHAFT.get(), 1)),
                DustCost.of(20, 10, 10, 10), 40f, 300);
        components(output);
        hullPlating(output);
        // No crafting table in space (the owner's answers of 2026-11-04): vanilla's recipe, written over here, loads only with the
        // craftingTableRecipe toggle, which is off. The Fabricator crafts; a table found in a wreck still works.
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.DECORATIONS, net.minecraft.world.item.Items.CRAFTING_TABLE)
                .define('#', net.minecraft.tags.ItemTags.PLANKS).pattern("##").pattern("##")
                .unlockedBy("has_planks", has(net.minecraft.tags.ItemTags.PLANKS))
                .save(output.withConditions(new ConfigCondition("craftingTableRecipe")), net.minecraft.resources.ResourceLocation.withDefaultNamespace("crafting_table"));

        // Machines. Prices are placeholders; the design doc gives no recipe for them.
        machineRecipe(output, "electrolyzer", ModItems.ELECTROLYZER.get(), DustCost.of(30, 20, 10, 10), Take.none().circuits(1).plates(2), "electrolyzer", Milestones.DIVERSIFIED);
        machineRecipe(output, "cloud_siphon", ModItems.CLOUD_SIPHON.get(), DustCost.of(35, 25, 20, 25), Take.none().circuits(1).plates(2), "cloudSiphon", Milestones.DIVERSIFIED);
        machineRecipe(output, "spinner", ModItems.SPINNER.get(), DustCost.of(25, 15, 0, 15), Take.none().plates(2), "spinner", Milestones.DIVERSIFIED);
        // Helper Drone (ferry); placeholder price.
        replicator(output, "helper_drone", ModItems.HELPER_DRONE.get(), 1, DustCost.of(60, 40, 10, 40), Take.none().motors(1).circuits(1), 90, ReplicatorCategories.TOOLS, Milestones.EXPANSION);
        // Basin heat without a Blaze (the owner's answer of 2026-11-02), at First Dust: melting ice for water is one of the first chains. Placeholder price.
        replicator(output, "heater", ModItems.HEATER.get(), 1, DustCost.of(20, 15, 5, 20), Take.none().plates(2), 45, ReplicatorCategories.BLOCKS, Milestones.FIRST_DUST);
        // Crafting in space, where there is no crafting table: First Dust for a small price (the owner's answers of 2026-11-04). Placeholder price.
        replicator(output, "fabricator", ModItems.FABRICATOR.get(), 1, DustCost.of(30, 20, 0, 0), 30, ReplicatorCategories.BLOCKS, Milestones.FIRST_DUST);
        replicator(output, "dust_tank", ModItems.DUST_TANK.get(), 1, DustCost.of(25, 15, 0, 0), Take.none().plates(4), 30, ReplicatorCategories.BLOCKS, Milestones.FIRST_DUST);
        // The Fabricator's storage link carried along (b1116-storage-cable): with the Fabricator, at First Dust, four cables for a plate and a little
        // silicate. Placeholder price and milestone, the same as the Dust Tank's, one of the Fabricator's own fittings.
        replicator(output, "storage_link_cable", ModItems.STORAGE_LINK_CABLE.get(), 4, DustCost.of(4, 4, 0, 0), Take.none().plates(1), 15, ReplicatorCategories.BLOCKS, Milestones.FIRST_DUST);
        replicator(output, "storage_label", ModItems.STORAGE_LABEL.get(), 4, DustCost.of(4, 4, 0, 0), Take.none().plates(1), 15, ReplicatorCategories.BLOCKS, Milestones.FIRST_DUST);
        replicator(output, "charging_pad", ModItems.CHARGING_PAD.get(), 1, DustCost.of(15, 10, 5, 15), Take.none().circuits(1), 30, ReplicatorCategories.TOOLS, Milestones.EXPANSION);
        // The Launch Complex's controller; placeholder price. The old three Mass Driver blocks have no recipe any more.
        // At Starship (the owner's answer of 2026-11-02): it launches the Dyson Sphere, which belongs to that part of the game.
        machineRecipe(output, "launch_controller", ModItems.LAUNCH_CONTROLLER.get(), DustCost.of(90, 65, 20, 70), Take.none().circuits(2).cells(1), "massDriver", Milestones.STARSHIP);
        // Encased Fan freezing: a Water Bucket carried through powder snow becomes Packed Ice (the bucket comes back empty).
        output.accept(VoidReclaimer.id("freezing/water_bucket"), new com.voidreclaimer.machine.FreezingRecipe(
                net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.world.item.Items.WATER_BUCKET),
                List.of(new ItemStack(net.minecraft.world.item.Items.PACKED_ICE), new ItemStack(net.minecraft.world.item.Items.BUCKET))),
                null, new ConfigCondition("fanFreezing"));

        // Modules. The Mk I core and thruster are also craftable as spares.
        ResourceKey<ReplicatorCategory> parts = ReplicatorCategories.PARTS;
        replicator(output, "thruster_mk1", ModItems.THRUSTER_MK1.get(), 1, DustCost.of(10, 5, 0, 0), Take.none().plates(2), 30, parts, Milestones.AWAKENING);
        replicator(output, "core_mk1", ModItems.CORE_MK1.get(), 1, DustCost.of(15, 10, 0, 5), Take.none().circuits(1), 45, parts, Milestones.FIRST_DUST);
        // The HUD Link, beside the core it is fitted in (the owner's answer of 2026-12-14, rows n1214f-hud-*): 8/4/0/4 and a circuit, 30 s, a
        // placeholder price (n1214f-da-hud-price); alone in dust, the circuit's worth back on top, as the Dust Sensor's and the Core Mk I's.
        replicator(output, "hud_link", ModItems.HUD_LINK.get(), 1, DustCost.of(12, 12, 0, 4), Take.none().circuits(1), 30, parts, Milestones.FIRST_DUST);
        // The HUD Link Mk II at step 5, Expansion (n1215j-ar-mk2-recipe, the page's recommendation n1215b-recipe): the Mk I, two circuits and the
        // Vessel Sensor's dust, 60 s; a placeholder price. It takes the Mk I, as the Survey Scanner takes its Ore Prospector, so no dust-alone price.
        output.accept(VoidReclaimer.id("replicator/hud_link_mk2"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.HUD_LINK_MK2.get())),
                ComponentPrices.swap(DustCost.of(30, 20, 10, 20), Take.none().circuits(2)), 60 * 20, parts, Milestones.EXPANSION,
                Optional.empty(), Optional.empty(), List.of(SizedIngredient.of(ComponentKinds.tag(ComponentKinds.CIRCUIT), 2),
                        SizedIngredient.of(ModItems.HUD_LINK.get(), 1))), null);
        replicator(output, "storage_mk1", ModItems.STORAGE_MK1.get(), 1, DustCost.of(8, 8, 0, 0), Take.none().plates(2), 30, parts, Milestones.FIRST_DUST);
        replicator(output, "brass_trim", ModItems.BRASS_TRIM.get(), 1, DustCost.of(5, 0, 0, 0), Take.none().plates(1), 10, parts, Milestones.FIRST_STRUCTURE);
        replicator(output, "running_lights", ModItems.RUNNING_LIGHTS.get(), 1, DustCost.of(8, 4, 0, 4), Take.none().plates(1), 20, parts, Milestones.DIVERSIFIED);
        replicator(output, "cogwheel_crown", ModItems.COGWHEEL_CROWN.get(), 1, DustCost.of(8, 0, 0, 4), Take.none().plates(1), 15, parts, Milestones.DIVERSIFIED);
        replicator(output, "core_mk2", ModItems.CORE_MK2.get(), 1, DustCost.of(40, 30, 10, 20), Take.none().plates(2).circuits(1), 90, parts, Milestones.EXPANSION);
        replicator(output, "thruster_mk2", ModItems.THRUSTER_MK2.get(), 1, DustCost.of(30, 10, 0, 10), Take.none().motors(1), 60, parts, Milestones.EXPANSION);
        replicator(output, "storage_mk2", ModItems.STORAGE_MK2.get(), 1, DustCost.of(20, 20, 10, 0), Take.none().plates(4), 60, parts, Milestones.EXPANSION);
        replicator(output, "dust_compressor_mk1", ModItems.DUST_COMPRESSOR_MK1.get(), 1, DustCost.of(60, 60, 40, 40), Take.none().motors(1).circuits(1).plates(2), 90, parts, Milestones.EXPANSION);
        replicator(output, "dust_compressor_mk2", ModItems.DUST_COMPRESSOR_MK2.get(), 1, DustCost.of(140, 140, 90, 90), Take.none().cells(1).motors(1).circuits(1).plates(2), 180, parts, Milestones.STARSHIP);
        replicator(output, "dust_compressor_mk3", ModItems.DUST_COMPRESSOR_MK3.get(), 1, DustCost.of(320, 320, 200, 200), 300, parts, LAST_TIER_UNLOCK);
        replicator(output, "uplink_module", ModItems.UPLINK_MODULE.get(), 1, DustCost.of(60, 40, 40, 30), Take.none().circuits(2).cells(1), 90, parts, Milestones.EXPANSION);
        replicator(output, "signal_mapper", ModItems.SIGNAL_MAPPER.get(), 1, DustCost.of(30, 30, 10, 20), Take.none().circuits(1), 60, ReplicatorCategories.MODULES, Milestones.STARSHIP);
        // A placeholder price, opened with the Relay it carries on from (the Running page, n1116y-range-module-take).
        replicator(output, "range_module", ModItems.RANGE_MODULE.get(), 1, DustCost.of(50, 40, 30, 40), Take.none().circuits(2).cells(1), 90, ReplicatorCategories.MODULES, Milestones.STARSHIP);
        replicator(output, "wreck_finder", ModItems.WRECK_FINDER.get(), 1, DustCost.of(20, 20, 10, 20), Take.none().circuits(1), 60, ReplicatorCategories.MODULES, Milestones.DIVERSIFIED);
        replicator(output, "tractor_beam", ModItems.TRACTOR_BEAM.get(), 1, DustCost.of(30, 40, 30, 30), Take.none().cells(1), 90, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        replicator(output, "rcs_jets", ModItems.RCS_JETS.get(), 1, DustCost.of(30, 20, 10, 20), Take.none().motors(1), 60, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        replicator(output, "ion_drive", ModItems.ION_DRIVE.get(), 1, DustCost.of(90, 70, 50, 60), Take.none().motors(1).superconductors(1), 120, ReplicatorCategories.MODULES, Milestones.STARSHIP);
        // The Mech's (row n1222y-q-small-ion). The owner's 45 Silicate is 46: a motor and a superconductor stand for 46 of it, and a take can't pass the base.
        replicator(output, "light_ion_drive", ModItems.LIGHT_ION_DRIVE.get(), 1, DustCost.of(60, 46, 40, 35), Take.none().motors(1).superconductors(1), 90, ReplicatorCategories.MODULES, Milestones.STARSHIP);
        // The Heavy Salvage Tool opens with the Mech (rows n1207c-heavy-*); the price is a placeholder, the owner's to set.
        replicator(output, "heavy_salvage_tool", ModItems.HEAVY_SALVAGE_TOOL.get(), 1, DustCost.of(60, 30, 0, 30), Take.none().cells(1).plates(4), 120,
                ReplicatorCategories.TOOLS, Milestones.EXPANSION);
        replicator(output, "mining_laser", ModItems.MINING_LASER.get(), 1, DustCost.of(50, 40, 30, 40), Take.none().cells(1).circuits(1), 120, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        replicator(output, "repair_arm", ModItems.REPAIR_ARM.get(), 1, DustCost.of(40, 30, 20, 30), Take.none().motors(1).circuits(1), 90, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        replicator(output, "storm_scanner", ModItems.STORM_SCANNER.get(), 1, DustCost.of(30, 30, 20, 40), Take.none().circuits(1), 90, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        oldPart(output, "runaway_thruster", ModItems.RUNAWAY_THRUSTER.get(), DustCost.of(120, 40, 40, 80), 120, Milestones.PART_RUNAWAY_THRUSTER, 2);
        oldPart(output, "ark_cell", ModItems.ARK_CELL.get(), DustCost.of(80, 120, 40, 120), 150, Milestones.PART_ARK_CELL, 3);
        oldPart(output, "cargo_hold", ModItems.CARGO_HOLD.get(), DustCost.of(160, 60, 40, 60), 120, Milestones.PART_CARGO_HOLD, 2);
        oldPart(output, "cutting_torch", ModItems.CUTTING_TORCH.get(), DustCost.of(120, 60, 20, 60), 90, Milestones.PART_CUTTING_TORCH, 2);
        oldPart(output, "minds_eye", ModItems.MINDS_EYE.get(), DustCost.of(60, 140, 60, 100), 150, Milestones.PART_MINDS_EYE, 3);
        oldPart(output, "seed_vault", ModItems.SEED_VAULT.get(), DustCost.of(80, 80, 160, 80), 180, Milestones.PART_SEED_VAULT, 4);
        // Dyson tier 2 opens the Cargo Railgun (the owner's answer of 2026-11-02), and its range grows with the tiers after.
        // The Swarm Dish opens at Dyson tier 1 (the owner, 2026-12-06): a placeholder price in the house style (row n1206f-swarm-prices).
        replicator(output, "swarm_dish", ModItems.SWARM_DISH.get(), 1, DustCost.of(120, 60, 40, 60), Take.none().motors(1).cells(1).plates(4), 120,
                ReplicatorCategories.BLOCKS, Milestones.DYSON_TIER_1);
        replicator(output, "cargo_railgun", ModItems.CARGO_RAILGUN.get(), 1, DustCost.of(160, 80, 40, 80), Take.none().motors(2).cells(1).plates(4), 150, ReplicatorCategories.BLOCKS, Milestones.DYSON_TIER_2);
        replicator(output, "railgun_catcher", ModItems.RAILGUN_CATCHER.get(), 1, DustCost.of(120, 60, 30, 60), Take.none().motors(1).cells(1).plates(2), 120, ReplicatorCategories.BLOCKS, Milestones.DYSON_TIER_2);
        // A placeholder price, and Dyson tier 2 alone for now: having been to Ruined Earth joins the gate later (n1207b-relay-unlock).
        replicator(output, "cargo_relay", ModItems.CARGO_RELAY.get(), 1, DustCost.of(80, 60, 20, 60), Take.none().circuits(2).cells(1).plates(4), 120, ReplicatorCategories.BLOCKS, Milestones.CARGO_RELAY);
        // Dyson tier 1 opens the Swarm Uplink (the owner's answers of 2026-12-06, n1206f-swarm-names): a placeholder price in the house style
        // (n1206f-swarm-prices), listed in docs/recipes.md.
        replicator(output, "swarm_uplink", ModItems.SWARM_UPLINK.get(), 1, DustCost.of(60, 80, 30, 50), Take.none().circuits(2).cells(1), 120, ReplicatorCategories.MODULES, Milestones.DYSON_TIER_1);
        replicator(output, "sensor_card", ModItems.SENSOR_CARD.get(), 1, DustCost.of(10, 10, 0, 5), Take.none().circuits(1), 15, ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "probe_launcher", ModItems.PROBE_LAUNCHER.get(), 1, DustCost.of(200, 120, 60, 120), Take.none().cells(1).motors(2).plates(4), 180, ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        replicator(output, "probe_casing", ModItems.PROBE_CASING.get(), 1, DustCost.of(30, 20, 0, 10), Take.none().plates(4), 30, ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        // A Survey Probe is used up by each shot, so it costs little more than a casing: a placeholder price.
        replicator(output, "survey_probe", ModItems.SURVEY_PROBE.get(), 1, DustCost.of(40, 60, 10, 30), Take.none().circuits(1).plates(2), 45, ReplicatorCategories.BLOCKS, Milestones.STARSHIP);
        output.accept(VoidReclaimer.id("replicator/launcher_coil"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.LAUNCHER_COIL.get())), DustCost.of(120, 80, 20, 60), 120 * 20,
                ReplicatorCategories.BLOCKS, Milestones.STARSHIP, Optional.empty(), Optional.empty(), voidAlloy(1)), null);
        output.accept(VoidReclaimer.id("replicator/relic_scanner"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.RELIC_SCANNER.get())), DustCost.of(120, 120, 60, 120), 180 * 20,
                ReplicatorCategories.MODULES, Milestones.EXPANSION, Optional.empty(), Optional.empty(), voidAlloy(4)), null);
        output.accept(VoidReclaimer.id("replicator/gravimeter"), new ReplicatorRecipe(List.of(new ItemStack(ModItems.GRAVIMETER.get())), DustCost.of(80, 100, 40, 80), 150 * 20,
                ReplicatorCategories.MODULES, Milestones.STARSHIP, Optional.empty(), Optional.empty(), voidAlloy(2)), null);
        // The Orbital Computer (the owner's answer n1211b-orbq-form): a Gravimeter goes in and comes back carrying the upgrade, at Starship
        // beside it; a placeholder price, half the Gravimeter's dust and one Void Alloy (n1211w-q-orbital-computer-price).
        ItemStack orbitalComputer = new ItemStack(ModItems.GRAVIMETER.get());
        orbitalComputer.set(ModDataComponents.ORBITAL_COMPUTER.get(), net.minecraft.util.Unit.INSTANCE);
        output.accept(VoidReclaimer.id("replicator/orbital_computer"), new ReplicatorRecipe(List.of(orbitalComputer), DustCost.of(40, 50, 20, 40), 90 * 20,
                ReplicatorCategories.MODULES, Milestones.STARSHIP, Optional.of(Component.translatable("recipe.void_reclaimer.orbital_computer")), Optional.empty(),
                // A plain Gravimeter only (strict, no components): never one already carrying it, a worn one or a named one.
                List.of(new SizedIngredient(net.neoforged.neoforge.common.crafting.DataComponentIngredient.of(true,
                                net.minecraft.core.component.DataComponentPredicate.EMPTY, ModItems.GRAVIMETER.get()), 1),
                        SizedIngredient.of(ModMaterials.VOID_ALLOY.get(), 1))), null);
        replicator(output, "ore_prospector", ModItems.ORE_PROSPECTOR.get(), 1, DustCost.of(40, 30, 20, 30), Take.none().circuits(1), 90, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        // A placeholder price (CC track item 9): the real one is the owner's to set, as the others of this stretch.
        replicator(output, "cortex", ModItems.CORTEX.get(), 1, DustCost.of(60, 60, 30, 60), Take.none().circuits(2), 120, ReplicatorCategories.MODULES, Milestones.EXPANSION);
        replicator(output, "deflector", ModItems.DEFLECTOR.get(), 1, DustCost.of(60, 40, 30, 40), Take.none().cells(1), 120, parts, Milestones.EXPANSION);
        replicator(output, "gyro_stabiliser", ModItems.GYRO_STABILISER.get(), 1, DustCost.of(80, 60, 40, 60), Take.none().motors(2).circuits(1), 150, parts, Milestones.STARSHIP);
        replicator(output, "ion_shielding", ModItems.ION_SHIELDING.get(), 1, DustCost.of(50, 30, 40, 40), Take.none().cells(1), 120, parts, Milestones.EXPANSION);
        replicator(output, "ion_shield_upgrade", ModItems.ION_SHIELD_UPGRADE.get(), 1, DustCost.of(30, 20, 30, 30), Take.none().circuits(1), 90, parts, Milestones.EXPANSION);
        replicator(output, "toxic_air_filter", ModItems.TOXIC_AIR_FILTER.get(), 1, DustCost.of(40, 30, 30, 20), Take.none().circuits(1).plates(2), 90, parts, Milestones.STARSHIP);
        replicator(output, "filter_cartridge", ModItems.FILTER_CARTRIDGE.get(), 4, DustCost.of(6, 2, 2, 6), 20, parts, Milestones.STARSHIP);
        // A placeholder price (the owner's answer of 2026-11-10): the real one is the owner's to set.
        replicator(output, "mag_boots", ModItems.MAG_BOOTS.get(), 1, DustCost.of(40, 30, 0, 0), Take.none().circuits(1).plates(2), 60, parts, Milestones.FIRST_STRUCTURE);
        // A price taken alone (2026-11-11): the owner's to set, as the boots' is.
        replicator(output, "compact_gyro", ModItems.COMPACT_GYRO.get(), 1, DustCost.of(30, 25, 0, 10), Take.none().circuits(1).plates(2), 60, parts, Milestones.FIRST_STRUCTURE);
        replicator(output, "landing_module", ModItems.LANDING_MODULE.get(), 1, DustCost.of(40, 30, 20, 20), Take.none().motors(1).plates(2), 60, parts, Milestones.STARSHIP);
        replicator(output, "hull_plating_mk1", ModItems.HULL_PLATING_MK1.get(), 1, DustCost.of(40, 20, 10, 0), Take.none().plates(4), 60, parts, Milestones.DIVERSIFIED);
        replicator(output, "hull_plating_mk2", ModItems.HULL_PLATING_MK2.get(), 1, DustCost.of(120, 60, 30, 20), Take.none().plates(8), 150, parts, Milestones.STARSHIP);
        replicator(output, "hull_plating_mk3", ModItems.HULL_PLATING_MK3.get(), 1, DustCost.of(300, 160, 80, 60), 300, parts, LAST_TIER_UNLOCK);
        replicator(output, "afterburner", ModItems.AFTERBURNER.get(), 1, DustCost.of(50, 30, 20, 30), Take.none().motors(1).plates(2), 90, parts, Milestones.EXPANSION);

        // Drone sections: the hull costs what the Drone frame did; limbs are cheap spares.
        replicator(output, "drone_hull", ModItems.DRONE_HULL.get(), 1, DustCost.of(20, 10, 0, 0), Take.none().plates(4), 60, parts, Milestones.FIRST_DUST);
        replicator(output, "rotor_arm", ModItems.ROTOR_ARM.get(), 1, DustCost.of(5, 2, 0, 0), Take.none().plates(1), 15, parts, Milestones.AWAKENING);
        replicator(output, "sensor_dome", ModItems.SENSOR_DOME.get(), 1, DustCost.of(4, 4, 0, 0), Take.none().plates(1), 15, parts, Milestones.FIRST_DUST);
        replicator(output, "tool_claw", ModItems.TOOL_CLAW.get(), 1, DustCost.of(5, 3, 0, 0), Take.none().plates(1), 15, parts, Milestones.FIRST_DUST);
        replicator(output, "body_blueprint", ModItems.BODY_BLUEPRINT.get(), 1, DustCost.of(2, 3, 0, 0), 10, ReplicatorCategories.TOOLS,
                Milestones.FIRST_DUST);
        replicator(output, "rotor_arm_mk2", ModItems.ROTOR_ARM_MK2.get(), 1, DustCost.of(15, 5, 5, 5), Take.none().motors(1), 40, parts, Milestones.EXPANSION);

        // Another copy of the schematic Starship gives, for what an empty one costs in a Fabricator (n1222z-q-first-ship-lost).
        output.accept(VoidReclaimer.id("replicator/first_ship_schematic"), new ReplicatorRecipe(ModRewardLootProvider.firstShip(), DustCost.of(0, 2, 0, 4), 10 * 20,
                ReplicatorCategories.TOOLS, Milestones.STARSHIP), null);

        // Diver sections (the owner's answers of 2026-12-22): a whole one with its Core Mk I, two pods and two thrusters comes to what its shell costs.
        replicator(output, "diver_suit", ModItems.DIVER_SUIT.get(), 1, DustCost.of(30, 20, 8, 11), Take.none().circuits(1).plates(2), 60, parts, Milestones.FIRST_STRUCTURE);
        replicator(output, "diver_helmet", ModItems.DIVER_HELMET.get(), 1, DustCost.of(11, 12, 4, 4), 20, parts, Milestones.FIRST_STRUCTURE);
        replicator(output, "diver_arm", ModItems.DIVER_ARM.get(), 1, DustCost.of(8, 4, 1, 2), 15, parts, Milestones.FIRST_STRUCTURE);
        replicator(output, "diver_leg", ModItems.DIVER_LEG.get(), 1, DustCost.of(8, 4, 2, 2), 15, parts, Milestones.FIRST_STRUCTURE);
        replicator(output, "diver_tank", ModItems.DIVER_TANK.get(), 1, DustCost.of(8, 3, 1, 1), 15, parts, Milestones.FIRST_STRUCTURE);
        // The Runner: a cradle at a tank's price, and a bot at two Rotor Arms, a Tool Claw and a Sensor Dome, with a circuit to steer it.
        replicator(output, "runner_pack", ModItems.RUNNER_PACK.get(), 1, DustCost.of(27, 14, 1, 1), Take.none().circuits(1), 45, parts, Milestones.FIRST_STRUCTURE);
        // The Lifter: a hinge block at a tank's price, two hands at a Tool Claw each and two arms at a Rotor Arm each, with a circuit to steer them.
        replicator(output, "lifter_pack", ModItems.LIFTER_PACK.get(), 1, DustCost.of(28, 13, 1, 1), Take.none().circuits(1), 45, parts, Milestones.FIRST_STRUCTURE);

        // The Crew pack: a locker at a tank's price, a mast at a Rotor Arm's, its lamps and its ring aerial at a Sensor Dome's each, and a circuit.
        replicator(output, "crew_pack", ModItems.CREW_PACK.get(), 1, DustCost.of(21, 13, 1, 1), Take.none().circuits(1), 45, parts, Milestones.FIRST_STRUCTURE);

        // The Waker: a frame at a tank's price, a boom of two Rotor Arms with a Tool Claw at its end, and a coil at a motor's worth of dust.
        replicator(output, "waker_pack", ModItems.WAKER_PACK.get(), 1, DustCost.of(31, 12, 1, 1), Take.none().plates(2), 45, parts, Milestones.FIRST_STRUCTURE);

        // Mech sections: a whole Mech costs about what the Mech frame did.
        replicator(output, "mech_torso", ModItems.MECH_TORSO.get(), 1, DustCost.of(40, 30, 10, 20), Take.none().motors(1).circuits(1).plates(2), 120, parts, Milestones.EXPANSION);
        replicator(output, "mech_head", ModItems.MECH_HEAD.get(), 1, DustCost.of(8, 6, 2, 4), 30, parts, Milestones.EXPANSION);
        replicator(output, "mech_pelvis", ModItems.MECH_PELVIS.get(), 1, DustCost.of(8, 6, 2, 4), 30, parts, Milestones.EXPANSION);
        replicator(output, "mech_upper_arm", ModItems.MECH_UPPER_ARM.get(), 1, DustCost.of(4, 3, 1, 2), 20, parts, Milestones.EXPANSION);
        replicator(output, "mech_forearm", ModItems.MECH_FOREARM.get(), 1, DustCost.of(4, 3, 1, 2), 20, parts, Milestones.EXPANSION);
        replicator(output, "mech_hand", ModItems.MECH_HAND.get(), 1, DustCost.of(3, 2, 1, 1), 15, parts, Milestones.EXPANSION);
        replicator(output, "mech_thigh", ModItems.MECH_THIGH.get(), 1, DustCost.of(4, 3, 1, 2), 20, parts, Milestones.EXPANSION);
        replicator(output, "mech_shin", ModItems.MECH_SHIN.get(), 1, DustCost.of(4, 3, 1, 2), 20, parts, Milestones.EXPANSION);
        replicator(output, "mech_foot", ModItems.MECH_FOOT.get(), 1, DustCost.of(3, 2, 1, 1), 15, parts, Milestones.EXPANSION);
        replicator(output, "mech_forearm_mk2", ModItems.MECH_FOREARM_MK2.get(), 1, DustCost.of(12, 8, 4, 6), 60, parts, Milestones.EXPANSION);
        replicator(output, "mech_shin_mk2", ModItems.MECH_SHIN_MK2.get(), 1, DustCost.of(12, 8, 4, 6), 60, parts, Milestones.EXPANSION);

        // Kits: several sections in one job, a little cheaper than crafting them singly. Sections stack to 1.
        kit(output, "drone_kit", List.of(new ItemStack(ModItems.DRONE_HULL.get()), new ItemStack(ModItems.SENSOR_DOME.get()),
                new ItemStack(ModItems.TOOL_CLAW.get()), new ItemStack(ModItems.ROTOR_ARM.get()),
                new ItemStack(ModItems.ROTOR_ARM.get()), new ItemStack(ModItems.ROTOR_ARM.get()), new ItemStack(ModItems.ROTOR_ARM.get())),
                DustCost.of(40, 20, 0, 0), Take.none().plates(8), 80, parts, Milestones.FIRST_DUST);
        kit(output, "mech_core_kit", List.of(new ItemStack(ModItems.MECH_TORSO.get()), new ItemStack(ModItems.MECH_PELVIS.get()),
                new ItemStack(ModItems.MECH_HEAD.get())), DustCost.of(48, 36, 12, 24),
                Take.none().motors(1).circuits(1).plates(2), 150, parts, Milestones.EXPANSION);

        ResourceKey<Milestone> starship = Milestones.STARSHIP;
        // Core Mk III opens the tier 3 sections, Mk IV the tier 4 modules.
        replicator(output, "core_mk3", ModItems.CORE_MK3.get(), 1, DustCost.of(120, 90, 50, 70), Take.none().superconductors(1).circuits(1).plates(2), 180, parts, starship);
        alloyed(output, "core_mk4", ModItems.CORE_MK4.get(), 2, DustCost.of(400, 300, 200, 250), 360, parts);
        replicator(output, "solar_core_mk1", ModItems.SOLAR_CORE_MK1.get(), 1, DustCost.of(25, 15, 5, 10), Take.none().circuits(1), 60, parts, Milestones.DIVERSIFIED);
        replicator(output, "solar_core_mk2", ModItems.SOLAR_CORE_MK2.get(), 1, DustCost.of(60, 45, 20, 30), Take.none().cells(1).circuits(1), 120, parts, Milestones.EXPANSION);
        // Dyson tier 2 opens Solar Core Mk III (the owner's answer of 2026-11-02): more sun once the Sphere has its satellites.
        replicator(output, "solar_core_mk3", ModItems.SOLAR_CORE_MK3.get(), 1, DustCost.of(180, 130, 80, 100), Take.none().cells(2).circuits(2), 240, parts, Milestones.DYSON_TIER_2);
        alloyed(output, "solar_core_mk4", ModItems.SOLAR_CORE_MK4.get(), 3, DustCost.of(600, 450, 300, 380), 420, parts);

        // Colossus pieces (tier 3), opened at the Starship milestone (the Colossus Calls page, 2026-11-19).
        // The kit's price and takes are the Calls'; the pieces' own are placeholders that add up to a little more than the kit.
        replicator(output, "colossus_torso", ModItems.COLOSSUS_TORSO.get(), 1, DustCost.of(70, 55, 32, 48), Take.none().plates(6).cells(1), 180, parts, starship);
        replicator(output, "colossus_pelvis", ModItems.COLOSSUS_PELVIS.get(), 1, DustCost.of(40, 30, 18, 26), Take.none().plates(4), 90, parts, starship);
        replicator(output, "colossus_head", ModItems.COLOSSUS_HEAD.get(), 1, DustCost.of(36, 27, 16, 24), Take.none().circuits(2), 90, parts, starship);
        replicator(output, "colossus_hand", ModItems.COLOSSUS_HAND.get(), 1, DustCost.of(14, 10, 6, 9), Take.none().plates(2), 40, parts, starship);
        replicator(output, "colossus_back_frame", ModItems.COLOSSUS_BACK_FRAME.get(), 1, DustCost.of(28, 22, 12, 18), Take.none().plates(3).circuits(1), 70, parts, starship);
        kit(output, "colossus_core_kit", List.of(new ItemStack(ModItems.COLOSSUS_TORSO.get()), new ItemStack(ModItems.COLOSSUS_PELVIS.get()),
                new ItemStack(ModItems.COLOSSUS_HEAD.get())), DustCost.of(130, 100, 60, 90),
                Take.none().plates(10).cells(1).circuits(2), 270, parts, starship);

    }

    /** The milestone that opens the parts of the last tier: Mk IV cores, the Mk III plating and compressor. */
    private static final ResourceKey<Milestone> LAST_TIER_UNLOCK = Milestones.DYSON_TIER_3;

    /** The shells at one setting of {@code link.shellPrices}: the config keeps exactly one set of these. */
    private static void shell(RecipeOutput output, ShellPrices prices, DustCost drone, int droneSeconds, DustCost diver, int diverSeconds,
                              DustCost mech, int mechSeconds, DustCost colossus, int colossusSeconds) {
        String setting = prices.name().toLowerCase(java.util.Locale.ROOT);
        RecipeOutput only = output.withConditions(new ConfigChoiceCondition("shellPrices", setting));
        replicator(only, "drone_shell_" + setting, ModItems.DRONE_SHELL.get(), 1, drone, droneSeconds, ReplicatorCategories.TOOLS, Milestones.EXPANSION);
        replicator(only, "diver_shell_" + setting, ModItems.DIVER_SHELL.get(), 1, diver, diverSeconds, ReplicatorCategories.TOOLS, Milestones.FIRST_STRUCTURE);
        replicator(only, "mech_shell_" + setting, ModItems.MECH_SHELL.get(), 1, mech, mechSeconds, ReplicatorCategories.TOOLS, Milestones.EXPANSION);
        // Dust only: its parts' dust-only prices added up (the heavy pieces' plates, cells and circuits paid in dust).
        replicator(only, "colossus_shell_" + setting, ModItems.COLOSSUS_SHELL.get(), 1, colossus, colossusSeconds, ReplicatorCategories.TOOLS, Milestones.STARSHIP);
    }

    /** A part of the last tier, at {@link #LAST_TIER_UNLOCK}: dust and {@code alloy} Void Alloy, from the heart of a giant. */
    private static void alloyed(RecipeOutput output, String name, ItemLike result, int alloy, DustCost cost, int seconds, ResourceKey<ReplicatorCategory> category) {
        ReplicatorRecipe recipe = new ReplicatorRecipe(List.of(new ItemStack(result)), cost, seconds * 20, category, LAST_TIER_UNLOCK, Optional.empty(), Optional.empty(), voidAlloy(alloy));
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null);
    }

    /** A part only a schematic teaches: dust and {@code alloy} Void Alloy. */
    private static void oldPart(RecipeOutput output, String name, ItemLike result, DustCost cost, int seconds, ResourceKey<com.voidreclaimer.api.milestone.Milestone> taught, int alloy) {
        output.accept(VoidReclaimer.id("replicator/" + name), new ReplicatorRecipe(List.of(new ItemStack(result)), cost, seconds * 20, ReplicatorCategories.MODULES, taught, Optional.empty(), Optional.empty(), voidAlloy(alloy)), null);
    }

    private static List<SizedIngredient> voidAlloy(int count) {
        return List.of(SizedIngredient.of(ModMaterials.VOID_ALLOY.get(), count));
    }

    /** A multi-output recipe, titled {@code recipe.void_reclaimer.<name>}. */
    private static void kit(RecipeOutput output, String name, List<ItemStack> results, DustCost cost, int seconds,
                            ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone) {
        ReplicatorRecipe recipe = new ReplicatorRecipe(results, cost, seconds * 20, category, milestone,
                Optional.of(Component.translatable("recipe.void_reclaimer." + name)));
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null);
    }

    /** A kit whose sections take components: {@code base} less what they stand for is its dust, as {@code replicator} with a {@link Take}. */
    private static void kit(RecipeOutput output, String name, List<ItemStack> results, DustCost base, Take take, int seconds,
                            ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone) {
        ReplicatorRecipe recipe = twoPrices(new ReplicatorRecipe(results, ComponentPrices.swap(base, take), seconds * 20, category, milestone,
                Optional.of(Component.translatable("recipe.void_reclaimer." + name)), Optional.empty(), componentInputs(take)), base, take);
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null);
    }

    private static void machineRecipe(RecipeOutput output, String name, ItemLike result, DustCost cost, String toggle) {
        machineRecipe(output, name, result, cost, toggle, Milestones.DIVERSIFIED);
    }

    private static void machineRecipe(RecipeOutput output, String name, ItemLike result, DustCost cost, String toggle, ResourceKey<Milestone> milestone) {
        ReplicatorRecipe recipe = new ReplicatorRecipe(new ItemStack(result), cost, 60 * 20, ReplicatorCategories.BLOCKS, milestone);
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null, new ConfigCondition(toggle));
    }

    /** As above, repriced in components: {@code base} is the price in dust alone and {@code take} the components it takes now. */
    private static void machineRecipe(RecipeOutput output, String name, ItemLike result, DustCost base, Take take, String toggle, ResourceKey<Milestone> milestone) {
        ReplicatorRecipe recipe = twoPrices(new ReplicatorRecipe(List.of(new ItemStack(result)), ComponentPrices.swap(base, take), 60 * 20, ReplicatorCategories.BLOCKS, milestone,
                Optional.empty(), Optional.empty(), componentInputs(take)), base, take);
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null, new ConfigCondition(toggle));
    }

    /** Four raw items for eight dust of their kind; off with the {@code replicatorRawItems} toggle. */
    private static void rawItems(RecipeOutput output, String name, ItemLike result, DustCost cost, ResourceKey<ReplicatorCategory> category) {
        ReplicatorRecipe recipe = new ReplicatorRecipe(new ItemStack(result, 4), cost, 10 * 20, category, Milestones.FIRST_DUST);
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null, new ConfigCondition("replicatorRawItems"));
    }

    /** The sixteen dye colours, as Aeronautics names its envelopes. */
    private static final List<String> COLOURS = List.of("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black");

    /**
     * Every Create Aeronautics block, unlocked by first setting foot on ruined Earth (the air-flight parts are of no use in
     * space). Costs are placeholders: lifting parts lean on ice and metal, propellers on carbon, levitite on silicon.
     */
    private static void aeronautics(RecipeOutput output) {
        replicator(output, "airship_envelope", ModItems.AIRSHIP_ENVELOPE.get(), 4, DustCost.of(20, 10, 0, 10), 20, ReplicatorCategories.PARTS, Milestones.EARTHFALL);
        replicator(output, "gondola_hull", ModItems.GONDOLA_HULL.get(), 4, DustCost.of(0, 20, 0, 10), 20, ReplicatorCategories.PARTS, Milestones.EARTHFALL);
        replicator(output, "bio_engine", ModItems.BIO_ENGINE.get(), 1, DustCost.of(160, 120, 80, 120), 120, ReplicatorCategories.PARTS, Milestones.FIRST_GREEN);
        replicator(output, "airship_propeller", ModItems.AIRSHIP_PROPELLER.get(), 1, DustCost.of(10, 40, 10, 30), 40, ReplicatorCategories.PARTS, Milestones.EARTHFALL);
        aero(output, "wooden_propeller", 1, DustCost.of(0, 20, 0, 10), 20);
        aero(output, "andesite_propeller", 1, DustCost.of(0, 30, 0, 20), 30);
        aero(output, "smart_propeller", 1, DustCost.of(10, 40, 20, 30), 45);
        aero(output, "propeller_bearing", 1, DustCost.of(10, 20, 10, 50), 45);
        aero(output, "gyroscopic_propeller_bearing", 1, DustCost.of(20, 30, 40, 80), 90);
        aero(output, "steam_vent", 1, DustCost.of(40, 10, 0, 30), 40);
        aero(output, "adjustable_burner", 1, DustCost.of(20, 30, 10, 40), 45);
        // Levitite Blend is a fluid (its Create mixing route is in ModCreateRecipeProvider); the crystal and its refinement are blocks.
        aero(output, "levitite", 1, DustCost.of(20, 10, 60, 20), 60);
        aero(output, "pearlescent_levitite", 1, DustCost.of(30, 20, 90, 30), 90);
        aero(output, "mounted_potato_cannon", 1, DustCost.of(10, 20, 20, 40), 60);
        aero(output, "aviators_goggles", 1, DustCost.of(5, 10, 5, 20), 20);
        aero(output, "end_stone_powder", 4, DustCost.of(0, 20, 0, 0), 10);
        for (String colour : COLOURS) {
            aero(output, colour + "_envelope", 4, DustCost.of(20, 10, 0, 10), 20);
            aero(output, colour + "_envelope_encased_shaft", 1, DustCost.of(10, 5, 0, 15), 15);
        }
        // Create Offroad's wheels (bundled with Aeronautics), for a rover on ruined Earth: the mount is a Create kinetic block that holds a tire, and the
        // tires are rubber, so they lean on carbon. Placeholder prices and one gate, Earthfall, as the rest of the Aeronautics parts.
        offroad(output, "wheel_mount", DustCost.of(40, 20, 0, 10), 45);
        offroad(output, "small_tire", DustCost.of(5, 3, 0, 15), 10);
        offroad(output, "tire", DustCost.of(10, 5, 0, 30), 20);
        offroad(output, "large_tire", DustCost.of(15, 10, 0, 50), 30);
        offroad(output, "monstrous_tire", DustCost.of(30, 15, 0, 90), 45);
    }

    private static void offroad(RecipeOutput output, String id, DustCost cost, int seconds) {
        net.minecraft.resources.ResourceLocation key = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("offroad", id);
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(key)
                .orElseThrow(() -> new IllegalStateException("Create Offroad item missing in datagen: " + key));
        replicator(output, "offroad_" + id, item, 1, cost, seconds, ReplicatorCategories.BLOCKS, Milestones.EARTHFALL);
    }

    private static void aero(RecipeOutput output, String id, int count, DustCost cost, int seconds) {
        net.minecraft.resources.ResourceLocation key = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", id);
        net.minecraft.world.item.Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(key)
                .orElseThrow(() -> new IllegalStateException("Create Aeronautics item missing in datagen: " + key));
        replicator(output, "aeronautics_" + id, item, count, cost, seconds, ReplicatorCategories.BLOCKS, Milestones.EARTHFALL);
    }

    /**
     * Hull plating (the owner's answers of 2026-11-04): basic plating from the Replicator at First Structure, the better grades from the
     * Fabricator later, and every grade's slab and stairs by crafting or a saw. Placeholder prices.
     */
    private static void hullPlating(RecipeOutput output) {
        var standard = com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.STANDARD.name());
        replicator(output, "hull_plating", standard.block().get(), 8, DustCost.of(6, 2, 0, 0), Take.none().plates(2), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        var plating = net.neoforged.neoforge.common.crafting.SizedIngredient.of(standard.block().get(), 4);
        output.accept(VoidReclaimer.id("fabricator/light_alloy_plating"), new com.voidreclaimer.fabricator.FabricatingRecipe(
                List.of(new ItemStack(com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.LIGHT_ALLOY.name()).block().get(), 4)),
                List.of(plating, net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:ingots/aluminum")), 1)),
                DustCost.of(4, 0, 0, 0), 6f, 100, java.util.Optional.of(Milestones.EXPANSION)), null);
        output.accept(VoidReclaimer.id("fabricator/armored_plating"), new com.voidreclaimer.fabricator.FabricatingRecipe(
                List.of(new ItemStack(com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.ARMORED.name()).block().get(), 4)),
                List.of(plating, net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:ingots/iron")), 2)),
                DustCost.of(6, 0, 0, 2), 10f, 200, java.util.Optional.of(Milestones.EXPANSION)), null);
        // A second route for a player who runs TFMG's steel line (the owner, 2026-12-07 and 2026-12-08, IDEA-006): one steel ingot
        // where the first takes two of iron, the rest the same. Never required: the iron route stays.
        output.accept(VoidReclaimer.id("fabricator/armored_plating_from_steel"), new com.voidreclaimer.fabricator.FabricatingRecipe(
                List.of(new ItemStack(com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.ARMORED.name()).block().get(), 4)),
                List.of(plating, net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:ingots/steel")), 1)),
                DustCost.of(6, 0, 0, 2), 10f, 200, java.util.Optional.of(Milestones.EXPANSION)), null);
        // Cover Frames (the owner's answer n1222b-q-covers: from the Fabricator): one plate of the grade each, and a little alloy.
        for (var frame : com.voidreclaimer.registry.ModBlocks.COVER_FRAMES.values()) {
            output.accept(VoidReclaimer.id("fabricator/" + frame.name()), new com.voidreclaimer.fabricator.FabricatingRecipe(
                    List.of(new ItemStack(frame.block().get(), 8)),
                    List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.voidreclaimer.registry.ModBlocks.HULL.get(frame.grade().name()).block().get(), 8),
                            net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 1)),
                    DustCost.of(4, 0, 0, 0), 6f, 100, java.util.Optional.of(Milestones.EXPANSION)), null);
        }
        // The Plate Carver (the owner's answer n1222b-q-price: covers and the carver from the Fabricator).
        output.accept(VoidReclaimer.id("fabricator/plate_carver"), new com.voidreclaimer.fabricator.FabricatingRecipe(
                List.of(new ItemStack(ModItems.PLATE_CARVER.get())),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:ingots/iron")), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 2)),
                DustCost.of(8, 4, 0, 2), 10f, 200, java.util.Optional.of(Milestones.EXPANSION)), null);
        // The Stencil, for the Plate Carver's price.
        output.accept(VoidReclaimer.id("fabricator/stencil"), new com.voidreclaimer.fabricator.FabricatingRecipe(
                List.of(new ItemStack(ModItems.STENCIL.get())),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:ingots/iron")), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), 2)),
                DustCost.of(8, 4, 0, 2), 10f, 200, java.util.Optional.of(Milestones.EXPANSION)), null);
        for (var set : com.voidreclaimer.registry.ModBlocks.HULL.values()) {
            String name = set.grade().name();
            net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, set.slab().get(), 6)
                    .define('#', set.block().get()).pattern("###").unlockedBy("has_" + name, has(set.block().get()))
                    .save(output, VoidReclaimer.id("hull/" + set.grade().slab()));
            net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, set.stairs().get(), 4)
                    .define('#', set.block().get()).pattern("#  ").pattern("## ").pattern("###").unlockedBy("has_" + name, has(set.block().get()))
                    .save(output, VoidReclaimer.id("hull/" + set.grade().stairs()));
            net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(net.minecraft.world.item.crafting.Ingredient.of(set.block().get()),
                            net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, set.slab().get(), 2)
                    .unlockedBy("has_" + name, has(set.block().get())).save(output, VoidReclaimer.id("hull/" + set.grade().slab() + "_cut"));
            net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(net.minecraft.world.item.crafting.Ingredient.of(set.block().get()),
                            net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, set.stairs().get())
                    .unlockedBy("has_" + name, has(set.block().get())).save(output, VoidReclaimer.id("hull/" + set.grade().stairs() + "_cut"));
        }
        // Paints: eight Hull Plates around a dye; the Replicator makes hazard plates too, for marking a dock before dyes.
        for (com.voidreclaimer.hull.HullGrade paint : com.voidreclaimer.hull.HullGrade.PAINTS) {
            var set = com.voidreclaimer.registry.ModBlocks.HULL.get(paint.name());
            net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, set.block().get(), 8)
                    .define('#', standard.block().get()).define('D', paint.paintDye().orElseThrow().getTag())
                    .pattern("###").pattern("#D#").pattern("###").unlockedBy("has_hull_plating", has(standard.block().get()))
                    .save(output, VoidReclaimer.id("hull/" + paint.name()));
        }
        replicator(output, "hazard_plating", com.voidreclaimer.registry.ModBlocks.HULL.get(com.voidreclaimer.hull.HullGrade.HAZARD.name()).block().get(), 8,
                DustCost.of(6, 2, 0, 1), Take.none().plates(2), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        // Viewports and grating: the Replicator's at First Structure, with crafting routes from plates and glass.
        replicator(output, "viewport", ModItems.VIEWPORT.get(), 4, DustCost.of(2, 4, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        // The Dome Builder: the domes themselves cost their Viewports.
        replicator(output, "dome_builder", ModItems.DOME_BUILDER.get(), 1, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.TOOLS, ModItems.DOME_BUILDER.get())
                .define('G', ModItems.VIEWPORT.get()).define('P', standard.block().get()).define('A', com.simibubi.create.AllItems.ANDESITE_ALLOY.get())
                .pattern(" G ").pattern("GPG").pattern(" A ").unlockedBy("has_viewport", has(ModItems.VIEWPORT.get()))
                .save(output, VoidReclaimer.id("hull/dome_builder"));
        replicator(output, "deck_grating", ModItems.DECK_GRATING.get(), 8, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.VIEWPORT.get(), 4)
                .define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS_COLORLESS).define('P', standard.block().get())
                .pattern(" G ").pattern("GPG").pattern(" G ").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/viewport"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.VIEWPORT_PANE.get(), 16)
                .define('#', ModItems.VIEWPORT.get()).pattern("###").pattern("###").unlockedBy("has_viewport", has(ModItems.VIEWPORT.get()))
                .save(output, VoidReclaimer.id("hull/viewport_pane"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.DECK_GRATING_SLAB.get(), 6)
                .define('#', ModItems.DECK_GRATING.get()).pattern("###").unlockedBy("has_deck_grating", has(ModItems.DECK_GRATING.get()))
                .save(output, VoidReclaimer.id("hull/deck_grating_slab"));
        net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(net.minecraft.world.item.crafting.Ingredient.of(ModItems.DECK_GRATING.get()),
                        net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.DECK_GRATING_SLAB.get(), 2)
                .unlockedBy("has_deck_grating", has(ModItems.DECK_GRATING.get())).save(output, VoidReclaimer.id("hull/deck_grating_slab_cut"));
        // Frames and trusses at First Structure: frames from plates, trusses from frames (or a Saw, below in the Create recipes).
        replicator(output, "hull_frame", ModItems.HULL_FRAME.get(), 4, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "hull_truss", ModItems.HULL_TRUSS.get(), 8, DustCost.of(3, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_FRAME.get(), 6)
                .define('#', standard.block().get()).pattern("#").pattern("#").pattern("#").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/hull_frame"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_TRUSS.get(), 8)
                .define('#', ModItems.HULL_FRAME.get()).pattern("# #").pattern(" # ").pattern("# #").unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get()))
                .save(output, VoidReclaimer.id("hull/hull_truss"));
        // Trim at First Structure too, or cut from Create's sheets.
        for (var trim : List.of(ModItems.BRASS_TRIM_STRIP, ModItems.COPPER_TRIM_STRIP)) {
            String name = trim.getId().getPath();
            replicator(output, name, trim.get(), 12, trim == ModItems.BRASS_TRIM_STRIP ? DustCost.of(3, 0, 0, 1) : DustCost.of(3, 1, 0, 0), Take.none().plates(1), 20,
                    ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
            var sheets = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/" + name.substring(0, name.indexOf('_'))));
            net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, trim.get(), 16)
                    .define('#', sheets).pattern("##").unlockedBy("has_sheet", has(sheets)).save(output, VoidReclaimer.id("hull/" + name));
        }
        // Markings: a sheet and a dab of white, whatever is painted on it.
        replicator(output, "marking", ModItems.MARKING.get(), 12, DustCost.of(3, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        var ironSheets = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/iron"));
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.MARKING.get(), 16)
                .requires(ironSheets).requires(net.neoforged.neoforge.common.Tags.Items.DYES_WHITE).unlockedBy("has_sheet", has(ironSheets)).save(output, VoidReclaimer.id("hull/marking"));
        // Walkways: railings of bars and rungs of a frame, each as light on metal as the grille is.
        replicator(output, "deck_railing", ModItems.DECK_RAILING.get(), 8, DustCost.of(3, 0, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "hull_rungs", ModItems.HULL_RUNGS.get(), 8, DustCost.of(3, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.DECK_RAILING.get(), 16)
                .define('B', net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/brass"))).define('T', ModItems.HULL_TRUSS.get())
                .pattern("BBB").pattern("T T").unlockedBy("has_hull_truss", has(ModItems.HULL_TRUSS.get())).save(output, VoidReclaimer.id("hull/deck_railing"));
        net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(net.minecraft.world.item.crafting.Ingredient.of(ModItems.HULL_TRUSS.get()),
                        net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_RUNGS.get(), 2)
                .unlockedBy("has_hull_truss", has(ModItems.HULL_TRUSS.get())).save(output, VoidReclaimer.id("hull/hull_rungs_cut"));
        // Outside pieces: a mast and a leg from the open frames, a radiator from grilles on copper, a porthole from plates, glass and a brass rim.
        var copperSheet = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/copper"));
        var rim = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/brass"));
        replicator(output, "antenna_mast", ModItems.ANTENNA_MAST.get(), 6, DustCost.of(3, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "landing_leg", ModItems.LANDING_LEG.get(), 4, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "radiator_panel", ModItems.RADIATOR_PANEL.get(), 8, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "porthole", ModItems.PORTHOLE.get(), 4, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.ANTENNA_MAST.get(), 6)
                .define('C', copperSheet).define('T', ModItems.HULL_TRUSS.get()).pattern("C").pattern("T").pattern("T")
                .unlockedBy("has_hull_truss", has(ModItems.HULL_TRUSS.get())).save(output, VoidReclaimer.id("hull/antenna_mast"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.LANDING_LEG.get(), 4)
                .define('#', standard.block().get()).define('F', ModItems.HULL_FRAME.get()).pattern("F").pattern("F").pattern("#")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/landing_leg"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.RADIATOR_PANEL.get(), 8)
                .define('G', ModItems.HULL_GRILLE.get()).define('C', copperSheet).pattern("GGG").pattern("CCC")
                .unlockedBy("has_hull_grille", has(ModItems.HULL_GRILLE.get())).save(output, VoidReclaimer.id("hull/radiator_panel"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.PORTHOLE.get(), 4)
                .define('#', standard.block().get()).define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS).define('B', rim).pattern("#G#").pattern("GBG").pattern("#G#")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/porthole"));
        replicator(output, "bridge_console", ModItems.BRIDGE_CONSOLE.get(), 2, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.BRIDGE_CONSOLE.get(), 2)
                .define('#', standard.block().get()).define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS).define('B', rim).pattern(" G").pattern("B#")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/bridge_console"));
        // Fittings: a handrail from brass on a frame, a tray of cables from copper on a plate, a dish from copper on a truss.
        replicator(output, "grab_rail", ModItems.GRAB_RAIL.get(), 8, DustCost.of(3, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "cable_tray", ModItems.CABLE_TRAY.get(), 8, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "antenna_dish", ModItems.ANTENNA_DISH.get(), 2, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.GRAB_RAIL.get(), 8)
                .define('B', rim).define('F', ModItems.HULL_FRAME.get()).pattern("BB").pattern("F ")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/grab_rail"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.CABLE_TRAY.get(), 8)
                .define('C', copperSheet).define('#', standard.block().get()).pattern("CCC").pattern(" # ")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/cable_tray"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.ANTENNA_DISH.get(), 2)
                .define('C', copperSheet).define('T', ModItems.HULL_TRUSS.get()).pattern("C C").pattern(" C ").pattern(" T ")
                .unlockedBy("has_hull_truss", has(ModItems.HULL_TRUSS.get())).save(output, VoidReclaimer.id("hull/antenna_dish"));
        // Freight: rods from frames and brass, a net of string, a crate of planks in a frame.
        replicator(output, "container_latch", ModItems.CONTAINER_LATCH.get(), 16, DustCost.of(3, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "cargo_net", ModItems.CARGO_NET.get(), 16, DustCost.of(2, 0, 0, 3), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "cargo_crate", ModItems.CARGO_CRATE.get(), 8, DustCost.of(2, 0, 0, 4), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.CONTAINER_LATCH.get(), 16)
                .define('B', rim).define('F', ModItems.HULL_FRAME.get()).pattern("FBF")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/container_latch"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.CARGO_NET.get(), 16)
                .define('S', net.neoforged.neoforge.common.Tags.Items.STRINGS).define('F', ModItems.HULL_FRAME.get()).pattern("S S").pattern(" F ").pattern("S S")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/cargo_net"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.CARGO_CRATE.get(), 8)
                .define('P', net.minecraft.tags.ItemTags.PLANKS).define('F', ModItems.HULL_FRAME.get()).pattern(" P ").pattern("PFP").pattern(" P ")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/cargo_crate"));
        // For a shipyard: struts from frames round a copper screw, tools and shelves on a plate, cable between planks.
        replicator(output, "dock_strut", ModItems.DOCK_STRUT.get(), 6, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "tool_rack", ModItems.TOOL_RACK.get(), 4, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "parts_shelf", ModItems.PARTS_SHELF.get(), 4, DustCost.of(3, 0, 0, 2), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "wall_shelf", ModItems.WALL_SHELF.get(), 4, DustCost.of(3, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "tool_hooks", ModItems.TOOL_HOOKS.get(), 4, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "cable_reel", ModItems.CABLE_REEL.get(), 4, DustCost.of(3, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.DOCK_STRUT.get(), 6)
                .define('C', copperSheet).define('F', ModItems.HULL_FRAME.get()).pattern("FCF").pattern("FCF")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/dock_strut"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.TOOL_RACK.get(), 4)
                .define('#', standard.block().get()).define('I', net.neoforged.neoforge.common.Tags.Items.INGOTS_IRON).pattern("III").pattern("###")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/tool_rack"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.PARTS_SHELF.get(), 4)
                .define('#', standard.block().get()).define('P', net.minecraft.tags.ItemTags.PLANKS).pattern("P#P").pattern("P#P")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/parts_shelf"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.WALL_SHELF.get(), 4)
                .define('#', standard.block().get()).define('C', copperSheet).pattern("#C").pattern("#C")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/wall_shelf"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.TOOL_HOOKS.get(), 4)
                .define('#', standard.block().get()).define('I', net.neoforged.neoforge.common.Tags.Items.INGOTS_IRON).pattern("##").pattern("I ")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/tool_hooks"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.CABLE_REEL.get(), 4)
                .define('C', copperSheet).define('P', net.minecraft.tags.ItemTags.PLANKS).define('F', ModItems.HULL_FRAME.get()).pattern("PCP").pattern("PCP").pattern(" F ")
                .unlockedBy("has_hull_frame", has(ModItems.HULL_FRAME.get())).save(output, VoidReclaimer.id("hull/cable_reel"));
        // For the rooms: a bunk from wool, a locker from iron, a counter from planks and copper, a cabinet from glass and green dye, each on plates.
        replicator(output, "bunk", ModItems.BUNK.get(), 4, DustCost.of(3, 0, 0, 3), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "crew_locker", ModItems.CREW_LOCKER.get(), 4, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "galley_counter", ModItems.GALLEY_COUNTER.get(), 4, DustCost.of(3, 1, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "medicine_cabinet", ModItems.MEDICINE_CABINET.get(), 4, DustCost.of(3, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.BUNK.get(), 4)
                .define('#', standard.block().get()).define('W', net.minecraft.tags.ItemTags.WOOL).pattern("WW").pattern("##")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/bunk"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.CREW_LOCKER.get(), 4)
                .define('#', standard.block().get()).define('I', net.neoforged.neoforge.common.Tags.Items.INGOTS_IRON).pattern("#I").pattern("#I")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/crew_locker"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.GALLEY_COUNTER.get(), 4)
                .define('#', standard.block().get()).define('C', copperSheet).define('P', net.minecraft.tags.ItemTags.PLANKS).pattern("PCP").pattern("# #")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/galley_counter"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.MEDICINE_CABINET.get(), 4)
                .define('#', standard.block().get()).define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS).define('D', net.neoforged.neoforge.common.Tags.Items.DYES_GREEN).pattern("GD").pattern("##")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/medicine_cabinet"));
        // To live in: a table from iron on plates, a stool from wool on one.
        replicator(output, "table", ModItems.TABLE.get(), 4, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "stool", ModItems.STOOL.get(), 4, DustCost.of(2, 1, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.TABLE.get(), 4)
                .define('#', standard.block().get()).define('I', net.neoforged.neoforge.common.Tags.Items.INGOTS_IRON).pattern("###").pattern("I I")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/table"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.STOOL.get(), 4)
                .define('#', standard.block().get()).define('W', net.minecraft.tags.ItemTags.WOOL).define('C', copperSheet).pattern("W").pattern("C").pattern("#")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/stool"));
        replicator(output, "floating_clutter", ModItems.FLOATING_CLUTTER.get(), 4, DustCost.of(2, 0, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.FLOATING_CLUTTER.get(), 4)
                .define('#', standard.block().get()).define('N', net.neoforged.neoforge.common.Tags.Items.NUGGETS_IRON).define('P', net.minecraft.world.item.Items.PAPER).pattern("NP").pattern("# ")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/floating_clutter"));
        replicator(output, "plant_tray", ModItems.PLANT_TRAY.get(), 4, DustCost.of(3, 0, 1, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.PLANT_TRAY.get(), 4)
                .define('#', standard.block().get()).define('L', net.minecraft.tags.ItemTags.LEAVES).define('C', copperSheet).pattern("C").pattern("L").pattern("#")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/plant_tray"));
        replicator(output, "suit_rack", ModItems.SUIT_RACK.get(), 4, DustCost.of(4, 0, 0, 3), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.SUIT_RACK.get(), 4)
                .define('#', standard.block().get()).define('W', net.minecraft.tags.ItemTags.WOOL).define('I', net.neoforged.neoforge.common.Tags.Items.INGOTS_IRON).pattern("IW").pattern("#W")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/suit_rack"));
        replicator(output, "poster", ModItems.POSTER.get(), 4, DustCost.of(2, 0, 0, 2), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.POSTER.get(), 4)
                .define('#', standard.block().get()).define('P', net.minecraft.world.item.Items.PAPER).define('D', net.neoforged.neoforge.common.Tags.Items.DYES).pattern("PD").pattern("# ")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/poster"));
        // A ring of engine housing: as eight plates are painted, round a copper sheet for its lip.
        replicator(output, "engine_housing", ModItems.ENGINE_HOUSING.get(), 8, DustCost.of(6, 1, 0, 0), Take.none().plates(2), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.ENGINE_HOUSING.get(), 8)
                .define('#', standard.block().get()).define('C', net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/copper")))
                .pattern("###").pattern("#C#").pattern("###").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/engine_housing"));
        // An Engine Bell: a copper lip and a frame round a plate, four at a time, so a big one costs as its square does.
        replicator(output, "engine_bell", ModItems.ENGINE_BELL.get(), 4, DustCost.of(5, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.ENGINE_BELL.get(), 4)
                .define('#', standard.block().get()).define('F', ModItems.HULL_FRAME.get()).define('C', copperSheet).pattern("C C").pattern("F#F")
                .unlockedBy("has_hull_plating", has(standard.block().get())).save(output, VoidReclaimer.id("hull/engine_bell"));
        // A Strapped Fuel Tank: plates round a hollow, under a strap of brass.
        replicator(output, "strapped_fuel_tank", ModItems.STRAPPED_FUEL_TANK.get(), 4, DustCost.of(5, 1, 0, 1), Take.none().plates(2), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.STRAPPED_FUEL_TANK.get(), 4)
                .define('#', standard.block().get()).define('B', net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/brass")))
                .pattern(" # ").pattern("#B#").pattern(" # ").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/strapped_fuel_tank"));
        // An Intake: a grille under a hood of plate.
        replicator(output, "intake", ModItems.INTAKE.get(), 4, DustCost.of(5, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.INTAKE.get(), 4)
                .define('#', standard.block().get()).define('G', ModItems.DECK_GRATING.get()).pattern("#  ").pattern("G# ").pattern("G##")
                .unlockedBy("has_deck_grating", has(ModItems.DECK_GRATING.get())).save(output, VoidReclaimer.id("hull/intake"));
        // Station tubes: pieces priced as the engine housing's, sixteen for twice its price, whatever the part and the width (one piece is one block).
        ModItems.TUBES.entrySet().stream().filter(tube -> !tube.getKey().equals("docking_collar")).forEach(tube -> replicator(output, tube.getKey(), tube.getValue().get(), 16, tube.getKey().endsWith("window") ? DustCost.of(8, 4, 0, 0) : DustCost.of(12, 0, 0, 0), Take.none().plates(4), 20,
                ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE));
        for (String wide : new String[] {"", "wide_"}) {
            var section = ModItems.TUBES.get(wide + "tube_section").get();
            if (wide.isEmpty()) {
                net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, section, 8)
                        .define('#', standard.block().get()).pattern("###").pattern("# #").pattern("###").unlockedBy("has_hull_plating", has(standard.block().get()))
                        .save(output, VoidReclaimer.id("hull/tube_section"));
            } else {
                net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, section)
                        .requires(ModItems.TUBES.get("tube_section").get()).unlockedBy("has_tube_section", has(ModItems.TUBES.get("tube_section").get())).save(output, VoidReclaimer.id("hull/wide_tube_section"));
                net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.TUBES.get("tube_section").get())
                        .requires(section).unlockedBy("has_wide_tube_section", has(section)).save(output, VoidReclaimer.id("hull/tube_section_from_wide"));
            }
            for (String part : new String[] {"tube_end_cap", "tube_crossing", "tube_bend"}) {
                net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(net.minecraft.world.item.crafting.Ingredient.of(section), net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS,
                        ModItems.TUBES.get(wide + part).get()).unlockedBy("has_tube_section", has(section)).save(output, VoidReclaimer.id("hull/" + wide + part));
            }
            net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.TUBES.get(wide + "tube_window").get(), 8)
                    .define('#', section).define('G', net.neoforged.neoforge.common.Tags.Items.GLASS_BLOCKS).pattern("###").pattern("#G#").pattern("###")
                    .unlockedBy("has_tube_section", has(section)).save(output, VoidReclaimer.id("hull/" + wide + "tube_window"));
        }
        // Vents, grilles and pipes: from grating and plates, or a copper sheet either side of a plate.
        replicator(output, "hull_vent", ModItems.HULL_VENT.get(), 4, DustCost.of(4, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "hull_grille", ModItems.HULL_GRILLE.get(), 8, DustCost.of(3, 0, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "hull_pipe", ModItems.HULL_PIPE.get(), 12, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_VENT.get(), 4)
                .define('#', standard.block().get()).define('G', ModItems.DECK_GRATING.get()).pattern("G#").pattern("#G")
                .unlockedBy("has_deck_grating", has(ModItems.DECK_GRATING.get())).save(output, VoidReclaimer.id("hull/hull_vent"));
        net.minecraft.data.recipes.SingleItemRecipeBuilder.stonecutting(net.minecraft.world.item.crafting.Ingredient.of(ModItems.DECK_GRATING.get()),
                        net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_GRILLE.get(), 4)
                .unlockedBy("has_deck_grating", has(ModItems.DECK_GRATING.get())).save(output, VoidReclaimer.id("hull/hull_grille_cut"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_PIPE.get(), 12)
                .define('#', standard.block().get()).define('C', net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/copper")))
                .pattern("C").pattern("#").pattern("C").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/hull_pipe"));
        // Registry Plates: a hull plate and a brass sheet, as brass trim is priced.
        replicator(output, "registry_plate", ModItems.REGISTRY_PLATE.get(), 4, DustCost.of(3, 0, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        var brassSheet = net.minecraft.tags.ItemTags.create(net.minecraft.resources.ResourceLocation.parse("c:plates/brass"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.REGISTRY_PLATE.get(), 4)
                .define('#', standard.block().get()).define('B', brassSheet).pattern("B#").unlockedBy("has_brass_sheet", has(brassSheet))
                .save(output, VoidReclaimer.id("hull/registry_plate"));
        // Doors and hatches at First Structure, or crafted from plates as wooden ones are from planks.
        replicator(output, "hull_door", ModItems.HULL_DOOR.get(), 1, DustCost.of(4, 1, 0, 0), Take.none().plates(1), 15, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "hull_hatch", ModItems.HULL_HATCH.get(), 2, DustCost.of(3, 0, 0, 0), Take.none().plates(1), 15, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.HULL_DOOR.get(), 3)
                .define('#', standard.block().get()).pattern("##").pattern("##").pattern("##").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/hull_door"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.HULL_HATCH.get(), 2)
                .define('#', standard.block().get()).pattern("###").pattern("###").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/hull_hatch"));
        // The Sliding Hatch at Diversified: hangar doors come with the first machines; crafting from plates and Create's andesite alloy.
        replicator(output, "sliding_hatch", ModItems.SLIDING_HATCH.get(), 2, DustCost.of(4, 1, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.SLIDING_HATCH.get(), 2)
                .define('#', standard.block().get()).define('A', net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("create:andesite_alloy"))
                        .orElseThrow(() -> new IllegalStateException("Create's andesite alloy missing in datagen")))
                .pattern("#A#").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/sliding_hatch"));
        // A Hangar Door: a Sliding Hatch's price, the same three things one over the other.
        replicator(output, "hangar_door", ModItems.HANGAR_DOOR.get(), 2, DustCost.of(4, 1, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.HANGAR_DOOR.get(), 2)
                .define('#', standard.block().get()).define('A', net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("create:andesite_alloy"))
                        .orElseThrow(() -> new IllegalStateException("Create's andesite alloy missing in datagen")))
                .pattern("#").pattern("A").pattern("#").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/hangar_door"));
        // An airlock's doors and its panel: a Hull Door with a brass wheel, a Sliding Hatch between plates, a plate with redstone and a brass sheet.
        replicator(output, "pressure_door", ModItems.PRESSURE_DOOR.get(), 1, DustCost.of(5, 1, 0, 0), Take.none().plates(1), 15, ReplicatorCategories.BLOCKS, Milestones.FIRST_STRUCTURE);
        replicator(output, "blast_door", ModItems.BLAST_DOOR.get(), 2, DustCost.of(6, 1, 0, 1), Take.none().plates(2), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        replicator(output, "airlock_panel", ModItems.AIRLOCK_PANEL.get(), 1, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.PRESSURE_DOOR.get(), 1)
                .define('D', ModItems.HULL_DOOR.get()).define('B', brassSheet).pattern("DB").unlockedBy("has_brass_sheet", has(brassSheet))
                .save(output, VoidReclaimer.id("hull/pressure_door"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.BLAST_DOOR.get(), 1)
                .define('#', standard.block().get()).define('S', ModItems.SLIDING_HATCH.get()).pattern("#S#").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/blast_door"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.AIRLOCK_PANEL.get(), 1)
                .define('#', standard.block().get()).define('R', net.minecraft.world.item.Items.REDSTONE).define('B', brassSheet).pattern("BR").pattern(" #")
                .unlockedBy("has_brass_sheet", has(brassSheet)).save(output, VoidReclaimer.id("hull/airlock_panel"));
        // An Air Vent: the airlock panel's price (a placeholder), or a grille set on a fluid pipe.
        replicator(output, "air_vent", ModItems.AIR_VENT.get(), 1, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.AIR_VENT.get(), 1)
                .requires(ModItems.HULL_GRILLE.get()).requires(com.simibubi.create.AllBlocks.FLUID_PIPE.get())
                .unlockedBy("has_fluid_pipe", has(com.simibubi.create.AllBlocks.FLUID_PIPE.get())).save(output, VoidReclaimer.id("hull/air_vent"));
        // A Hull Redstone Link: the airlock panel's price (a placeholder), or Create's own link set in a plate.
        replicator(output, "hull_link", ModItems.HULL_LINK.get(), 1, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.HULL_LINK.get(), 1)
                .requires(standard.block().get()).requires(com.simibubi.create.AllBlocks.REDSTONE_LINK.get())
                .unlockedBy("has_redstone_link", has(com.simibubi.create.AllBlocks.REDSTONE_LINK.get())).save(output, VoidReclaimer.id("hull/hull_link"));
        // The Iris Hatch at Expansion, a better kind; crafting: four plates around andesite alloy make four segments.
        replicator(output, "iris_hatch", ModItems.IRIS_HATCH.get(), 4, DustCost.of(6, 2, 0, 2), 30, ReplicatorCategories.BLOCKS, Milestones.EXPANSION);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.IRIS_HATCH.get(), 4)
                .define('#', standard.block().get()).define('A', net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.parse("create:andesite_alloy"))
                        .orElseThrow(() -> new IllegalStateException("Create's andesite alloy missing in datagen")))
                .pattern(" # ").pattern("#A#").pattern(" # ").unlockedBy("has_hull_plating", has(standard.block().get()))
                .save(output, VoidReclaimer.id("hull/iris_hatch"));
        // Lights at Diversified, with the first machines on Forge Energy; crafting from a plate, a viewport and redstone.
        replicator(output, "hull_lamp", ModItems.HULL_LAMP.get(), 4, DustCost.of(2, 3, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        // Placeholder price: a plate of hull with a wire in it, dear in metal.
        replicator(output, "wired_hull_plate", ModItems.WIRED_HULL_PLATE.get(), 4, DustCost.of(2, 8, 0, 2), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        // Placeholder price: the same wire in a post's width, so eight cost about what four plates do.
        // Its dust (1 Metallic for each of eight) covers no component, so it keeps one price, as the Scaffold did.
        replicator(output, "wired_conduit", ModItems.WIRED_CONDUIT.get(), 8, DustCost.of(1, 4, 0, 1), 15, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        // Placeholder price: a block of cells for a vessel's power, with the wired plates and in metal and carbon (i099).
        replicator(output, "hull_battery", ModItems.HULL_BATTERY.get(), 1, DustCost.of(12, 6, 0, 10), Take.none().plates(2), 40, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.HULL_LAMP.get(), 2)
                .requires(standard.block().get()).requires(ModItems.VIEWPORT.get()).requires(net.neoforged.neoforge.common.Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_viewport", has(ModItems.VIEWPORT.get())).save(output, VoidReclaimer.id("hull/hull_lamp"));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.LIGHT_STRIP.get(), 6)
                .define('#', ModItems.HULL_LAMP.get()).pattern("###").unlockedBy("has_hull_lamp", has(ModItems.HULL_LAMP.get()))
                .save(output, VoidReclaimer.id("hull/light_strip"));
        // Placeholder price: a lamp's, for twice as many of a quarter its size.
        replicator(output, "nav_light", ModItems.NAV_LIGHT.get(), 8, DustCost.of(2, 3, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.BUILDING_BLOCKS, ModItems.NAV_LIGHT.get(), 4)
                .requires(ModItems.HULL_LAMP.get()).requires(rim).unlockedBy("has_hull_lamp", has(ModItems.HULL_LAMP.get()))
                .save(output, VoidReclaimer.id("hull/nav_light"));
        // Placeholder prices: an alarm light is a nav light with redstone in it, its panel is the airlock's price.
        replicator(output, "alarm_light", ModItems.ALARM_LIGHT.get(), 4, DustCost.of(3, 3, 0, 1), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        replicator(output, "alarm_panel", ModItems.ALARM_PANEL.get(), 1, DustCost.of(4, 2, 0, 0), Take.none().plates(1), 20, ReplicatorCategories.BLOCKS, Milestones.DIVERSIFIED);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.ALARM_LIGHT.get(), 1)
                .requires(ModItems.NAV_LIGHT.get()).requires(net.neoforged.neoforge.common.Tags.Items.DUSTS_REDSTONE).unlockedBy("has_nav_light", has(ModItems.NAV_LIGHT.get()))
                .save(output, VoidReclaimer.id("hull/alarm_light"));
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(net.minecraft.data.recipes.RecipeCategory.REDSTONE, ModItems.ALARM_PANEL.get(), 1)
                .requires(standard.block().get()).requires(net.minecraft.world.item.Items.LEVER).requires(ModItems.ALARM_LIGHT.get())
                .unlockedBy("has_alarm_light", has(ModItems.ALARM_LIGHT.get())).save(output, VoidReclaimer.id("hull/alarm_panel"));
    }

    /**
     * The Fabricator's recipes for the three tier-1 components (the owner's answers of 2026-11-05: made from dust and items, used by
     * everything, from the start; a motor also takes a Create part, a Shaft or an Andesite Alloy). A recipe that takes a component takes the kind's tag ({@link ComponentKinds#tag}), so an iron sheet
     * or Crafts & Additions' motor serves where ours would. A plate is made from Metallic dust alone, so the first machine of the
     * game can be built before any ore. No milestone for the tier-1 kinds: they open with the Fabricator. Every price is a placeholder.
     */
    private static void components(RecipeOutput output) {
        fabricating(output, "plate", new ItemStack(ModMaterials.PLATE.get(), 2), List.of(), DustCost.of(4, 0, 0, 0), 2f, 40);
        // First iron (the owner's answer of 2026-11-21, n1121b-first-iron): an ingot from Metallic dust alone, so the first Solar Tracker
        // and press don't wait on a dozen wrecks. 4 Metallic, twice a plate's 2, as an ingot pressed is a sheet that counts as a plate.
        fabricating(output, "iron_ingot", new ItemStack(net.minecraft.world.item.Items.IRON_INGOT), List.of(), DustCost.of(4, 0, 0, 0), 2f, 40);
        fabricating(output, "motor", new ItemStack(ModMaterials.MOTOR.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.PLATE), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.COPPER_INGOT, 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.REDSTONE, 1),
                        // A Create part (the owner's answer of 2026-11-14): a Shaft or an Andesite Alloy, so a motor is not made without Create.
                        // It is worth 2 Metallic (6 before it: the owner's answers of 2026-11-15, "by what an alloy is worth", and 2026-11-16, "2 Metallic").
                        new net.neoforged.neoforge.common.crafting.SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(
                                com.simibubi.create.AllItems.ANDESITE_ALLOY.get(), com.simibubi.create.AllBlocks.SHAFT.get()), 1)),
                DustCost.of(4, 2, 0, 0), 10f, 120);
        fabricating(output, "circuit", new ItemStack(ModMaterials.CIRCUIT.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.PLATE), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.REDSTONE, 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.QUARTZ, 1)),
                DustCost.of(2, 8, 0, 0), 8f, 100);
        // The later tiers (the owner's answers of 2026-11-05: late ones open by tier). A power cell is built from the tier before it, from
        // Expansion, when the Mech and the Mk II parts open; a superconductor from power cells and circuits, at Starship.
        // Placeholder prices and gates: each recipe keeps its own milestone, whatever its kind's tier.
        fabricating(output, "power_cell", new ItemStack(ModMaterials.POWER_CELL.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.PLATE), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.CIRCUIT), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.REDSTONE, 4)),
                DustCost.of(10, 0, 0, 10), 20f, 200, Milestones.EXPANSION);
        fabricating(output, "superconductor", new ItemStack(ModMaterials.SUPERCONDUCTOR.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.POWER_CELL), 1),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.CIRCUIT), 2),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(net.minecraft.world.item.Items.GOLD_INGOT, 2)),
                DustCost.of(20, 20, 20, 20), 60f, 400, Milestones.STARSHIP);
        // The Jump Drive (the Jump Drive page, rows n1119l-jump-*): Dyson tier 3, from Superconductors, Void Alloy and a Dense Core.
        // Placeholder price (docs/progress/jump-drive-block.md).
        fabricating(output, "jump_drive", new ItemStack(ModItems.JUMP_DRIVE.get()),
                List.of(net.neoforged.neoforge.common.crafting.SizedIngredient.of(ComponentKinds.tag(ComponentKinds.SUPERCONDUCTOR), 4),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(ModMaterials.VOID_ALLOY.get(), 8),
                        net.neoforged.neoforge.common.crafting.SizedIngredient.of(ModItems.DENSE_CORE.get(), 1)),
                DustCost.of(60, 60, 60, 60), 200f, 1200, Milestones.DYSON_TIER_3);
    }

    /** An item of Simulated's (required, with Create Aeronautics), which has no class of ours to name it by. */
    private static net.minecraft.world.item.Item simulated(String path) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", path)).orElseThrow();
    }

    /**
     * The three parts of Create: Advanced Electricity's computers that space can't give (the owner's answer of 2026-12-26,
     * n1226s-computers-parts): each takes the addon's own metal and as many come out as from its recipe, with dust for what is missing: glass
     * fibre and resin for the board's green dye, a carbon film for the capacitor's paper, silicate for the LED's glowstone. Open from the
     * start; the copper wire asks for a Rolling Mill. Placeholder prices. The addon's own recipes are unchanged.
     */
    private static void computerParts(RecipeOutput output) {
        SizedIngredient wire = common("wires/copper", 1);
        fabricating(output, "circuit_board_blank", computerPart("circuit_board_blank", 3), List.of(common("plates/copper", 3)), DustCost.of(0, 6, 0, 3), 4f, 60);
        fabricating(output, "capacitor", computerPart("capacitor", 2), List.of(common("nuggets/iron", 1), wire), DustCost.of(0, 0, 0, 2), 2f, 40);
        fabricating(output, "led", computerPart("led", 4),
                List.of(SizedIngredient.of(net.minecraft.world.item.Items.REDSTONE, 1), wire), DustCost.of(0, 4, 0, 0), 2f, 40);
    }

    private static SizedIngredient common(String tag, int count) {
        return new SizedIngredient(net.minecraft.world.item.crafting.Ingredient.of(net.minecraft.tags.ItemTags.create(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", tag))), count);
    }

    private static ItemStack computerPart(String id, int count) {
        net.minecraft.resources.ResourceLocation key = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("light_bulb_addon_create_crafts_and__addions", id);
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(key)
                .orElseThrow(() -> new IllegalStateException("Advanced Electricity item missing in datagen: " + key)), count);
    }

    /** One of the Fabricator's own recipes, {@code void_reclaimer:fabricator/<name>}, open from the start. */
    private static void fabricating(RecipeOutput output, String name, ItemStack result, List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs,
                                    DustCost cost, float energy, int ticks) {
        output.accept(VoidReclaimer.id("fabricator/" + name),
                new com.voidreclaimer.fabricator.FabricatingRecipe(List.of(result), inputs, cost, energy, ticks, java.util.Optional.empty()), null);
    }

    /** One of the Fabricator's own recipes that opens only with a milestone. */
    private static void fabricating(RecipeOutput output, String name, ItemStack result, List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs,
                                    DustCost cost, float energy, int ticks, ResourceKey<Milestone> milestone) {
        output.accept(VoidReclaimer.id("fabricator/" + name),
                new com.voidreclaimer.fabricator.FabricatingRecipe(List.of(result), inputs, cost, energy, ticks, Optional.of(milestone)), null);
    }

    /**
     * A Fabricator recipe repriced in components: {@code base} is what it cost in dust alone and {@code take} the components it takes now,
     * after its other inputs; it opens as the original did (this one has no milestone of its own).
     */
    private static void fabricating(RecipeOutput output, String name, ItemStack result, List<net.neoforged.neoforge.common.crafting.SizedIngredient> inputs,
                                    DustCost base, Take take, float energy, int ticks) {
        List<net.neoforged.neoforge.common.crafting.SizedIngredient> all = new java.util.ArrayList<>(inputs);
        all.addAll(componentInputs(take));
        output.accept(VoidReclaimer.id("fabricator/" + name),
                new com.voidreclaimer.fabricator.FabricatingRecipe(List.of(result), all, ComponentPrices.swap(base, take), energy, ticks, Optional.empty()), null);
    }

    private static void replicator(RecipeOutput output, String name, ItemLike result, int count, DustCost cost, int seconds,
                                   ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone) {
        ReplicatorRecipe recipe = new ReplicatorRecipe(new ItemStack(result, count), cost, seconds * 20, category, milestone);
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null);
    }

    /**
     * A recipe repriced in components (the owner's answers of 2026-11-05: "used by everything"): {@code base} is what it cost in dust
     * alone, {@code take} the components it takes now, and its dust is {@code base} less what they stand for ({@link ComponentPrices}).
     * A component is any item in its kind's tag, so a stand-in serves.
     */
    private static void replicator(RecipeOutput output, String name, ItemLike result, int count, DustCost base, Take take, int seconds,
                                   ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone) {
        ReplicatorRecipe recipe = twoPrices(new ReplicatorRecipe(List.of(new ItemStack(result, count)), ComponentPrices.swap(base, take), seconds * 20, category, milestone,
                Optional.empty(), Optional.empty(), componentInputs(take)), base, take);
        output.accept(VoidReclaimer.id("replicator/" + name), recipe, null);
    }

    /**
     * The recipe with its second price (the owner's answer of 2026-11-15, "One row with two prices"): when it takes components, the dust alone
     * it cost before ({@code base}), for a body that holds none of them. A recipe that takes none has the one price.
     */
    private static ReplicatorRecipe twoPrices(ReplicatorRecipe recipe, DustCost base, Take take) {
        return take.counts().isEmpty() ? recipe : recipe.withDustOnly(base);
    }

    /** What a recipe takes as items for its components: each kind's tag and count. */
    private static List<SizedIngredient> componentInputs(Take take) {
        return take.counts().entrySet().stream().map(entry -> SizedIngredient.of(ComponentKinds.tag(entry.getKey()), entry.getValue())).toList();
    }

    /**
     * A recipe whose built-in description names keys: its {@code %s} are filled, in order, with these key mappings as the player
     * has them bound (keybind components), never a fixed key. {@code BoundKeysInTextTest} checks every placeholder gets one.
     */
    private static void replicatorNamingKeys(RecipeOutput output, String name, ItemLike result, DustCost cost, int seconds,
                                             ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone, String... keys) {
        replicatorNamingKeys(output, name, result, cost, Take.none(), seconds, category, milestone, keys);
    }

    /** As above, repriced in components: {@code base} is the price in dust alone and {@code take} the components it takes now. */
    private static void replicatorNamingKeys(RecipeOutput output, String name, ItemLike result, DustCost base, Take take, int seconds,
                                             ResourceKey<ReplicatorCategory> category, ResourceKey<Milestone> milestone, String... keys) {
        net.minecraft.resources.ResourceLocation id = VoidReclaimer.id("replicator/" + name);
        Component description = Component.translatable(ReplicatorRecipe.descriptionKey(id), (Object[]) java.util.Arrays.stream(keys)
                .map(Component::keybind).toArray(Component[]::new));
        output.accept(id, twoPrices(new ReplicatorRecipe(List.of(new ItemStack(result)), ComponentPrices.swap(base, take), seconds * 20, category, milestone,
                Optional.empty(), Optional.of(description), componentInputs(take)), base, take), null);
    }
}
