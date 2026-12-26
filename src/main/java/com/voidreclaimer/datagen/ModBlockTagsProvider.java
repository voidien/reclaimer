package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlockEntities;
import com.voidreclaimer.registry.ModBlocks;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModBlockTagsProvider extends BlockTagsProvider {
    /**
     * Create's blocks (by id) that only carry rotation, with nothing to set and no redstone state or value, which the Control Panel's
     * grid hides: shafts and cogwheels bare, encased or in a girder, the shaft a steam engine turns, gearboxes (the vertical gearbox is
     * only an item placing a gearbox), belts and encased chain drives.
     */
    public static final java.util.List<String> CREATE_POWER_CARRIERS = java.util.List.of("shaft", "cogwheel", "large_cogwheel",
            "andesite_encased_shaft", "brass_encased_shaft", "metal_girder_encased_shaft", "powered_shaft", "andesite_encased_cogwheel",
            "brass_encased_cogwheel", "andesite_encased_large_cogwheel", "brass_encased_large_cogwheel", "gearbox", "belt",
            "encased_chain_drive");

    /** Create's item transport a world station's grid follows ({@code #void_reclaimer:grid_carriers}). */
    public static final java.util.List<String> CREATE_ITEM_CARRIERS = java.util.List.of("belt", "chute", "smart_chute", "andesite_funnel",
            "brass_funnel", "andesite_belt_funnel", "brass_belt_funnel", "depot");

    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable ExistingFileHelper helper) {
        super(output, registries, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.PROBE_LAUNCHER.get(), ModBlocks.PROBE_CAPSULE.get(), ModBlocks.DENSE_CORE.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.RELIC_HULL.get(), ModBlocks.RELIC_SEAT.get(), ModBlocks.RELIC_CASING.get(),
                ModBlocks.RELIC_ARRAY.get(), ModBlocks.RELIC_LOCKER.get(), ModBlocks.RELIC_CORE.get(), ModBlocks.WRECK_NAV_LIGHT.get(),
                ModBlocks.WRECK_EMERGENCY_LIGHT.get(), ModBlocks.WRECK_SPARKS.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).addTag(ModBlocks.RELIC_PROPS);
        // The Wreck Door is in no tool's tag and not salvageable (row n1222z-q-locked-room-door-salvage): a drill gets through it no faster
        // than a hand, over a minute, and a tool that cut it free would open the room without the wake.
        tag(ModBlocks.RELIC_PROPS).add(ModBlocks.RELIC_SMASHED_INSTRUMENTS.get(), ModBlocks.RELIC_POD_CRADLE.get(), ModBlocks.RELIC_CARGO_RACK.get(), ModBlocks.RELIC_CROSSED_CHART.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.HANGAR_CRADLE.get(), ModBlocks.ASTEROID_TUG.get(), ModBlocks.HOLO_PROJECTOR.get(), ModBlocks.RELAY.get(), ModBlocks.GRAVITY_GENERATOR.get(), ModBlocks.CHARGING_PAD.get(), ModBlocks.BLUEPRINT_PRINTER.get(), ModBlocks.ARTIFICIAL_MASS.get(), ModBlocks.HELM.get(), ModBlocks.HELM_TOP.get(), ModBlocks.CREW_STATION.get(), ModBlocks.STATION_CORE.get(), ModBlocks.STATION_ANCHOR.get(), ModBlocks.DOCKING_CLAMP.get(), ModBlocks.REPAIR_BAY.get(), ModBlocks.REPAIR_BAY_FRAME.get(), ModBlocks.MAG_CLAMP.get(), ModBlocks.UPLINK_SEAT.get(), ModBlocks.RCS_THRUSTER.get(), ModBlocks.ION_THRUSTER.get(), ModBlocks.CHEMICAL_THRUSTER.get(), ModBlocks.PORTAL_FRAME.get(), ModBlocks.TERRAFORMING_SPIRE.get(), ModBlocks.ELECTROLYZER.get(), ModBlocks.SPINNER.get(), ModBlocks.CLOUD_SIPHON.get(),
                ModBlocks.KINETIC_DRIVE_BASE.get(), ModBlocks.PAYLOAD_CHAMBER.get(), ModBlocks.MAGNETIC_BARREL_NOZZLE.get(), ModBlocks.QUANTUM_RECEIVER.get(),
                ModBlocks.LAUNCH_CONTROLLER.get(), ModBlocks.LAUNCH_PAD.get(), ModBlocks.SPIRE_COLUMN.get(), ModBlocks.GYROSCOPE.get());
        // What Aeronautics and Sable read: an envelope holds gas and weighs next to nothing, and a light block is half a normal one.
        tag(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "envelope"))).add(ModBlocks.AIRSHIP_ENVELOPE.get());
        tag(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("sable", "light"))).add(ModBlocks.GONDOLA_HULL.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE).add(ModBlocks.GONDOLA_HULL.get());
        tag(ModBlocks.PYLON_DRIVERS).add(ModBlocks.QUANTUM_RECEIVER.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.HEATER.get());
        // A lit Heater heats an Encased Fan's air for blasting as a Blaze Burner does: Create takes a tagged block with a heat level at
        // least fading. Deep space has no lava and no Blaze, so nothing else can (the survival run check of 2026-11-21, row
        // n1121b-heater-fan-blasting).
        tag(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "fan_processing_catalysts/blasting")))
                .add(ModBlocks.HEATER.get());
        // A fan's air passes through it, as through a Blaze Burner: a full block would stop the air short of what it is to blast.
        tag(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "fan_transparent")))
                .add(ModBlocks.HEATER.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.FABRICATOR.get(), ModBlocks.DUST_TANK.get(), ModBlocks.STORAGE_LINK_CABLE.get(), ModBlocks.STORAGE_LABEL.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.SWARM_DISH.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.SOLAR_TRACKER.get(), ModBlocks.SOLAR_TRACKER_MK2.get(), ModBlocks.STEAM_TURBINE.get(), ModBlocks.GREENHOUSE.get(), ModBlocks.POWERED_PRESS.get(), ModBlocks.RECYCLER.get(), ModBlocks.SOLAR_PANEL.get(),
                ModBlocks.SOLAR_WING.get(), ModBlocks.SOLAR_WING_SHEET.get());
        // Hull plating: a pickaxe's, slabs and stairs as vanilla's are, and by grade for Sable's mass (data/void_reclaimer/physics_block_properties).
        // A whole Carved Block weighs as a Hull Plate does (its cuts, and a shape's: ModShapeWeightProvider).
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.CARVED_BLOCK.get());
        tag(net.minecraft.tags.BlockTags.create(com.voidreclaimer.VoidReclaimer.id("hull/" + com.voidreclaimer.hull.HullGrade.STANDARD.name()))).add(ModBlocks.CARVED_BLOCK.get());
        // Cover Frames weigh as their grade's plate does.
        ModBlocks.COVER_FRAMES.values().forEach(set -> {
            tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(set.block().get(), set.shaped().get());
            tag(com.voidreclaimer.registry.ModTags.HULL_PLATING).add(set.block().get(), set.shaped().get());
            tag(net.minecraft.tags.BlockTags.create(com.voidreclaimer.VoidReclaimer.id("hull/" + set.grade().name()))).add(set.block().get(), set.shaped().get());
        });
        tag(com.voidreclaimer.registry.ModTags.COVER_FRAME_ALLOWED).add(ModBlocks.HULL_LAMP.get(), ModBlocks.WIRED_HULL_PLATE.get());
        tag(com.voidreclaimer.registry.ModTags.COVER_FRAME_REFUSED);
        tag(com.voidreclaimer.registry.ModTags.PLATE_CARVER_REFUSED).addTag(com.voidreclaimer.registry.ModTags.NEEDS_DRILL).addTag(net.neoforged.neoforge.common.Tags.Blocks.ORES)
                .addTag(net.minecraft.tags.BlockTags.NEEDS_DIAMOND_TOOL).addTag(ModBlocks.HEAVY_SALVAGE).addTag(ModBlocks.RELIC_PROPS).add(Blocks.BUDDING_AMETHYST, Blocks.REINFORCED_DEEPSLATE, Blocks.INFESTED_STONE, Blocks.INFESTED_COBBLESTONE,
                        Blocks.INFESTED_STONE_BRICKS, Blocks.INFESTED_CRACKED_STONE_BRICKS, Blocks.INFESTED_MOSSY_STONE_BRICKS, Blocks.INFESTED_CHISELED_STONE_BRICKS, Blocks.INFESTED_DEEPSLATE);
        ModBlocks.HULL.values().forEach(set -> {
            tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(set.block().get(), set.slab().get(), set.stairs().get(), set.shaped().get(), set.stenciled().get());
            tag(net.minecraft.tags.BlockTags.SLABS).add(set.slab().get());
            tag(net.minecraft.tags.BlockTags.STAIRS).add(set.stairs().get());
            tag(com.voidreclaimer.registry.ModTags.HULL_PLATING).add(set.block().get(), set.slab().get(), set.stairs().get(), set.shaped().get(), set.stenciled().get());
            tag(net.minecraft.tags.BlockTags.create(com.voidreclaimer.VoidReclaimer.id("hull/" + set.grade().name()))).add(set.block().get(), set.stairs().get(), set.shaped().get(), set.stenciled().get());
            tag(net.minecraft.tags.BlockTags.create(com.voidreclaimer.VoidReclaimer.id("hull/" + set.grade().slab()))).add(set.slab().get());
            if (set.grade().paintDye().isPresent()) {
                tag(net.minecraft.tags.BlockTags.create(com.voidreclaimer.VoidReclaimer.id("hull/painted"))).add(set.block().get(), set.stairs().get(), set.shaped().get(), set.stenciled().get());
                tag(net.minecraft.tags.BlockTags.create(com.voidreclaimer.VoidReclaimer.id("hull/painted_slab"))).add(set.slab().get());
            }
        });
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.VIEWPORT.get(), ModBlocks.VIEWPORT_SHAPED.get(), ModBlocks.VIEWPORT_PANE.get(), ModBlocks.DOME_GLASS.get(), ModBlocks.DECK_GRATING.get(), ModBlocks.DECK_GRATING_SLAB.get());
        tag(net.minecraft.tags.BlockTags.SLABS).add(ModBlocks.DECK_GRATING_SLAB.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.HULL_LAMP.get(), ModBlocks.HULL_LAMP_SHAPED.get(), ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), ModBlocks.HULL_CAMERA.get(), ModBlocks.VIDEO_SCREEN.get(), ModBlocks.LIGHT_STRIP.get(), ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.WIRED_CONDUIT.get(), ModBlocks.HULL_BATTERY.get(), ModBlocks.SKY_SENSOR.get(), ModBlocks.SURVEY_SCANNER.get(), ModBlocks.JUMP_DRIVE.get(),
                ModBlocks.MATTER_EXTRACTOR.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.HULL_FRAME.get(), ModBlocks.HULL_TRUSS.get(), ModBlocks.BRASS_TRIM_STRIP.get(), ModBlocks.MARKING.get(), ModBlocks.COPPER_TRIM_STRIP.get(), ModBlocks.ENGINE_HOUSING.get(), ModBlocks.ENGINE_BELL.get(), ModBlocks.STRAPPED_FUEL_TANK.get(), ModBlocks.INTAKE.get(), ModBlocks.HULL_VENT.get(), ModBlocks.HULL_GRILLE.get(), ModBlocks.HULL_PIPE.get(), ModBlocks.REGISTRY_PLATE.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.DECK_RAILING.get(), ModBlocks.HULL_RUNGS.get(), ModBlocks.ANTENNA_MAST.get(), ModBlocks.LANDING_LEG.get(), ModBlocks.RADIATOR_PANEL.get(), ModBlocks.GRAB_RAIL.get(), ModBlocks.CABLE_TRAY.get(), ModBlocks.ANTENNA_DISH.get(), ModBlocks.CONTAINER_LATCH.get(), ModBlocks.DOCK_STRUT.get(), ModBlocks.TOOL_RACK.get(), ModBlocks.PARTS_SHELF.get(), ModBlocks.WALL_SHELF.get(), ModBlocks.TOOL_HOOKS.get(), ModBlocks.CABLE_REEL.get(), ModBlocks.BUNK.get(), ModBlocks.CREW_LOCKER.get(), ModBlocks.GALLEY_COUNTER.get(), ModBlocks.TABLE.get(), ModBlocks.STOOL.get(), ModBlocks.WALL_SCREEN.get(), ModBlocks.FLOATING_CLUTTER.get(), ModBlocks.PLANT_TRAY.get(), ModBlocks.SUIT_RACK.get(), ModBlocks.POSTER.get(), ModBlocks.MEDICINE_CABINET.get(), ModBlocks.PORTHOLE.get(), ModBlocks.BRIDGE_CONSOLE.get(), ModBlocks.NAV_LIGHT.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE).add(ModBlocks.CARGO_CRATE.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.CARGO_CRATE.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.VESSEL_SENSOR.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.HULL_DOOR.get(), ModBlocks.HULL_HATCH.get(), ModBlocks.SLIDING_HATCH.get(), ModBlocks.IRIS_HATCH.get(), ModBlocks.PRESSURE_DOOR.get(), ModBlocks.BLAST_DOOR.get(), ModBlocks.HANGAR_DOOR.get(), ModBlocks.AIRLOCK_PANEL.get(), ModBlocks.AIR_VENT.get(), ModBlocks.ALARM_PANEL.get(), ModBlocks.ALARM_LIGHT.get(), ModBlocks.HULL_LINK.get());
        tag(net.minecraft.tags.BlockTags.DOORS).add(ModBlocks.HULL_DOOR.get(), ModBlocks.PRESSURE_DOOR.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.DATA_MONOLITH.get(), ModBlocks.MONOLITH_STONE.get(), ModBlocks.SHIELD_PYLON.get(), ModBlocks.PYLON_STONE.get());
        tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.AIRSHIP_PROPELLER.get(), ModBlocks.BIO_ENGINE.get());
        // Earth's own ground, as it was made and as it heals; never anything a player puts down there.
        tag(ModBlocks.VILLAGE_CLEARS).addTag(net.minecraft.tags.BlockTags.DIRT).addTag(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                .addTag(net.minecraft.tags.BlockTags.SAND).add(Blocks.GRAVEL, ModBlocks.ASHEN_SLAG.get());
        tag(com.voidreclaimer.registry.ModTags.NEEDS_DRILL).addTag(ModBlocks.ASTEROID_BLOCKS).add(ModBlocks.DENSE_CORE.get());
        // What Mag Boots hold to (held bodies plan step 4.1; the owner's answer of 2026-11-10: hull, metal, Create's casings, wrecks; not rock or ice).
        var magnetic = tag(com.voidreclaimer.registry.ModTags.MAGNETIC).addTag(com.voidreclaimer.registry.ModTags.HULL_PLATING)
                .add(ModBlocks.DECK_GRATING.get(), ModBlocks.DECK_GRATING_SLAB.get(), ModBlocks.HULL_FRAME.get(), ModBlocks.HULL_TRUSS.get(),
                        ModBlocks.HULL_HATCH.get(), ModBlocks.SLIDING_HATCH.get(), ModBlocks.BLAST_DOOR.get(), ModBlocks.HANGAR_DOOR.get(), ModBlocks.IRIS_HATCH.get(), ModBlocks.ENGINE_HOUSING.get(), ModBlocks.ENGINE_BELL.get(), ModBlocks.STRAPPED_FUEL_TANK.get(), ModBlocks.INTAKE.get(),
                        ModBlocks.HULL_VENT.get(), ModBlocks.HULL_GRILLE.get(), ModBlocks.HULL_PIPE.get(), ModBlocks.REGISTRY_PLATE.get(), ModBlocks.PORTHOLE.get())
                .add(ModBlocks.RELIC_HULL.get(), ModBlocks.RELIC_CASING.get(), ModBlocks.PORTAL_FRAME.get())
                .add(Blocks.IRON_BLOCK,
                        Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE, Blocks.ANVIL,
                        Blocks.NETHERITE_BLOCK);
        // The owner's answer of 2026-11-10: our own windows and lights too, whose recipes have hull plating in them (no other mod's glass).
        // The owner's answer of 2026-11-11 (the running page): no trapdoors, not the Hull Door and not our Scaffold.
        magnetic.add(ModBlocks.VIEWPORT.get(), ModBlocks.VIEWPORT_SHAPED.get(), ModBlocks.DOME_GLASS.get(), ModBlocks.HULL_LAMP_SHAPED.get(), ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), ModBlocks.VIEWPORT_PANE.get(), ModBlocks.HULL_LAMP.get(), ModBlocks.LIGHT_STRIP.get(), ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.WIRED_CONDUIT.get(), ModBlocks.HULL_BATTERY.get(), ModBlocks.JUMP_DRIVE.get());
        // And Create's machines: every block of Create's a wrench turns (shafts, gearboxes, presses, tanks, pipes), listed one by one so
        // a datapack can take any out; not its sails, belts, water wheels,
        // table cloths and the like, which are cloth and wood (its casings are added below). The list is as of the Create this was generated with.
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.entrySet().stream()
                .filter(entry -> entry.getKey().location().getNamespace().equals("create")
                        && entry.getValue() instanceof com.simibubi.create.content.equipment.wrench.IWrenchable)
                .map(entry -> entry.getKey().location())
                .filter(id -> java.util.stream.Stream.of("sail", "belt", "water_wheel", "windmill", "wooden", "rope", "seat", "table_cloth", "clipboard", "copycat", "_casing").noneMatch(id.getPath()::contains))
                // The owner's answer of 2026-11-10 (page 11-10d): no doors, ladders or scaffolding of Create's; since 2026-11-11 no trapdoors either.
                .filter(id -> !id.getPath().endsWith("_door") && !id.getPath().endsWith("_ladder") && !id.getPath().endsWith("_scaffolding")
                        && !id.getPath().endsWith("_trapdoor"))
                .sorted().forEach(magnetic::addOptional);
        for (String metal : java.util.List.of("iron", "steel", "nickel", "cast_iron", "copper", "gold", "brass", "zinc", "aluminum", "lead")) {
            magnetic.addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "storage_blocks/" + metal));
        }
        for (String casing : java.util.List.of("andesite_casing", "brass_casing", "copper_casing", "railway_casing", "shadow_steel_casing",
                "refined_radiance_casing", "industrial_iron_block", "weathered_iron_block")) {
            magnetic.addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", casing));
        }
        // A pack fills them to fix a block the ghost click rule gets wrong (i016). Of ours, a plate with painted sides holds data and no use of its
        // own but for a dye, so it is printed on as the plain plate is.
        tag(ModBlocks.USED_NEAR_GHOSTS);
        var printedOn = tag(ModBlocks.PRINTED_NEAR_GHOSTS);
        ModBlocks.HULL.values().forEach(set -> printedOn.add(set.stenciled().get()));
        // An empty hand on these is the Waker's: they take only a dye or a cover.
        var withItems = tag(ModBlocks.USED_WITH_ITEMS_ONLY).add(ModBlocks.VIEWPORT.get(), ModBlocks.VIEWPORT_SHAPED.get(), ModBlocks.VIEWPORT_PANE.get(), ModBlocks.DOME_GLASS.get(),
                ModBlocks.MARKING.get());
        ModBlocks.HULL.values().forEach(set -> withItems.add(set.stenciled().get()));
        ModBlocks.COVER_FRAMES.values().forEach(set -> withItems.add(set.block().get(), set.shaped().get()));
        // A deployed schematic used on these loads them, past Create's schematic tools (blueprint/SchematicClicks).
        tag(com.voidreclaimer.registry.ModTags.TAKES_SCHEMATICS).add(ModBlocks.BLUEPRINT_PRINTER.get());
        // A right-click with an item puts it into these (machine/HandFeeding): nothing thrown falls into a Basin in deep space.
        tag(com.voidreclaimer.registry.ModTags.FED_BY_CLICK).addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "basin"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "belt"));
        // A right-click with a bucket pours into these or fills from them (machine/HandFeeding): Create's Spout takes none of its own,
        // and its Fluid Tank only a creative player's.
        tag(com.voidreclaimer.registry.ModTags.FILLED_BY_CLICK).add(com.voidreclaimer.registry.ModBlocks.DUST_TANK.get(), ModBlocks.STRAPPED_FUEL_TANK.get()).addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "spout"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "fluid_tank"));
        // What a pipe at a clamp, collar or cradle fills aboard the vessel it holds (station/DockFill): tanks and engines, not machines, nor
        // blocks that pour or burn off what they get.
        var dockFills = tag(com.voidreclaimer.registry.ModTags.DOCK_FILLS).add(ModBlocks.STRAPPED_FUEL_TANK.get(), ModBlocks.DUST_TANK.get(), ModBlocks.CHEMICAL_THRUSTER.get(), ModBlocks.BIO_ENGINE.get());
        for (String tank : java.util.List.of("create:fluid_tank", "tfmg:steel_fluid_tank", "tfmg:aluminum_fluid_tank", "tfmg:cast_iron_fluid_tank", "createpropulsion:platinum_fluid_tank",
                "createpropulsion:platinum_fluid_vessel", "createpropulsion:thruster", "createpropulsion:vector_thruster", "createpropulsion:liquid_vector_thruster")) {
            dockFills.addOptional(net.minecraft.resources.ResourceLocation.parse(tank));
        }
        // And what a cable there charges (station/DockCharge): batteries and what a vessel flies and lives by. Not Wired Plates, which the
        // batteries feed; nor machines and lamps; nor TFMG's accumulator, which empties its joined blocks when it is laid out anew.
        tag(com.voidreclaimer.registry.ModTags.DOCK_CHARGES).add(ModBlocks.HULL_BATTERY.get(), ModBlocks.HELM.get(), ModBlocks.BUNK.get(), ModBlocks.ION_THRUSTER.get(), ModBlocks.RCS_THRUSTER.get(),
                        ModBlocks.GYROSCOPE.get(), ModBlocks.JUMP_DRIVE.get(), ModBlocks.RELAY.get(), ModBlocks.MAG_CLAMP.get(), ModBlocks.VESSEL_SENSOR.get(), ModBlocks.GRAVITY_GENERATOR.get(), ModBlocks.ARTIFICIAL_MASS.get())
                .addOptional(net.minecraft.resources.ResourceLocation.parse("createaddition:modular_accumulator")).addOptional(net.minecraft.resources.ResourceLocation.parse("createpropulsion:ion_thruster"));
        // Our machines with screens, which open from afar over the network; a pack can add its own (far machine screens).
        tag(ModBlocks.FAR_SCREENS).add(ModBlocks.FABRICATOR.get(), ModBlocks.STATION_CORE.get(), ModBlocks.STATION_ANCHOR.get(),
                ModBlocks.PROBE_LAUNCHER.get(), ModBlocks.GRAVITY_GENERATOR.get(), ModBlocks.ARTIFICIAL_MASS.get(), ModBlocks.DATA_MONOLITH.get());
        // Vanilla's rod takes a Thunderstorm's strikes, on the ground and aboard a ship (earth/Lightning).
        tag(ModBlocks.LIGHTNING_RODS).add(Blocks.LIGHTNING_ROD);
        // The Control Panel's grid lists every block entity but these: a hull's many small carriers (the owner's answer cp-row-filter),
        // and Create's blocks that only carry rotation and have nothing to set (the owner's answer n1203s-grid-hide-create-power), so a
        // big Create ship's power train takes none of the grid's 256 rows. A clutch, gearshift or speed controller has a setting or a
        // redstone state and stays listed. Optional, so the tag loads without Create.
        // Blocks no rename changes (the owner's answer cp-rename-guard): empty, for a datapack to fill.
        tag(ModBlocks.CONTROL_PANEL_NO_RENAME);
        tag(ModBlocks.AIRTIGHT).add(ModBlocks.DOME_GLASS.get());
        tag(ModBlocks.NEVER_AIRTIGHT);
        var hidden = tag(ModBlocks.CONTROL_PANEL_HIDDEN).add(ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), ModBlocks.WIRED_CONDUIT.get(),
                ModBlocks.HULL_LAMP.get(), ModBlocks.HULL_LAMP_SHAPED.get(), ModBlocks.LIGHT_STRIP.get(), ModBlocks.NAV_LIGHT.get(), ModBlocks.ALARM_LIGHT.get());
        for (String carrier : CREATE_POWER_CARRIERS) {
            hidden.addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", carrier));
        }
        // What a world station's grid follows past its own blocks (control/CarrierWalk, n1203g-cp2-joins-scope): our cables and conduit,
        // and Create's item transport, optional so the tag loads without Create (it has no tags of its own for these).
        var carriers = tag(ModBlocks.GRID_CARRIERS).add(ModBlocks.WIRED_HULL_PLATE.get(), ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), ModBlocks.WIRED_CONDUIT.get(),
                ModBlocks.HULL_BATTERY.get(), ModBlocks.STORAGE_LINK_CABLE.get());
        for (String carrier : CREATE_ITEM_CARRIERS) {
            carriers.addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", carrier));
        }
        // Rock needs a drill, and these hold up a working machine or a way home.
        var crashProof = tag(ModBlocks.CRASH_PROOF).add(ModBlocks.PORTAL_FRAME.get(), ModBlocks.SPIRE_COLUMN.get(), ModBlocks.LAUNCH_PAD.get());
        // These hold a constraint between ships, and nothing has shown what breaking one under load does.
        for (String block : com.voidreclaimer.body.CrashRules.HOLDS_A_CONSTRAINT) {
            crashProof.addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", block));
        }
        ModBlocks.TUBES.values().forEach(block -> {
            tag(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE).add(block.get());
            magnetic.add(block.get());
            tag(ModBlocks.TUBE_PIECES).add(block.get());
        });
        // What a Create contraption uses on the way as it does a barrel (the owner's answer of 2026-12-25): its drills fill it, its deployers take from it.
        tag(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "simple_mounted_storage")))
                .add(ModBlocks.CREW_LOCKER.get(), ModBlocks.MEDICINE_CABINET.get(), ModBlocks.PARTS_SHELF.get(), ModBlocks.CARGO_CRATE.get());
        // Create's wrench picks these up whole.
        tag(net.minecraft.tags.BlockTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "wrench_pickup")))
                .add(ModBlocks.CHEMICAL_THRUSTER.get(), ModBlocks.ELECTROLYZER.get(), ModBlocks.SPINNER.get(), ModBlocks.CLOUD_SIPHON.get(),
                        ModBlocks.KINETIC_DRIVE_BASE.get(), ModBlocks.PAYLOAD_CHAMBER.get(), ModBlocks.MAGNETIC_BARREL_NOZZLE.get(), ModBlocks.QUANTUM_RECEIVER.get(),
                        ModBlocks.LAUNCH_CONTROLLER.get(), ModBlocks.SOLAR_TRACKER.get(), ModBlocks.SOLAR_TRACKER_MK2.get(), ModBlocks.STEAM_TURBINE.get(), ModBlocks.POWERED_PRESS.get(), ModBlocks.RECYCLER.get());
        // Blocks an empty-hand sneaking use is for: the click goes to them, not to the body's active tool, in flight too.
        tag(ModBlocks.SNEAK_USE).add(ModBlocks.WALL_SCREEN.get(), ModBlocks.LAUNCH_CONTROLLER.get(), ModBlocks.STATION_CORE.get(), ModBlocks.STATION_ANCHOR.get(),
                ModBlocks.TERRAFORMING_SPIRE.get(), ModBlocks.HOLO_PROJECTOR.get(), ModBlocks.DOCKING_CLAMP.get(), ModBlocks.TUBES.get("docking_collar").get(), ModBlocks.HANGAR_CRADLE.get(), ModBlocks.HELM.get(),
                ModBlocks.HULL_LINK.get(), ModBlocks.DUST_TANK.get(), ModBlocks.ASTEROID_TUG.get(), ModBlocks.BLUEPRINT_PRINTER.get(), ModBlocks.MATTER_EXTRACTOR.get());
        // What a Lifter carries whole (the owner's answers of 2026-12-22 and 25): chests, barrels, our lockers and crates, and our one-block machines. The Dust Tank and the
        // Blueprint Printer answer the same sneaking click themselves, so they are not in it.
        tag(ModBlocks.LIFTER_CAN_CARRY).add(Blocks.CHEST, Blocks.TRAPPED_CHEST,
                        Blocks.BARREL, ModBlocks.CREW_LOCKER.get(), ModBlocks.CARGO_CRATE.get(), ModBlocks.FABRICATOR.get(), ModBlocks.CHARGING_PAD.get(), ModBlocks.ELECTROLYZER.get(),
                        ModBlocks.SPINNER.get(), ModBlocks.CLOUD_SIPHON.get(), ModBlocks.HEATER.get(), ModBlocks.STEAM_TURBINE.get(), ModBlocks.POWERED_PRESS.get(), ModBlocks.RECYCLER.get())
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "item_vault"));
        // What is found by its place, or is a vessel's or a station's own: never carried, whatever a pack adds above.
        tag(ModBlocks.LIFTER_NEVER_CARRIES).add(ModBlocks.HELM.get(), ModBlocks.HELM_TOP.get(), ModBlocks.CREW_STATION.get(), ModBlocks.STATION_CORE.get(), ModBlocks.STATION_ANCHOR.get(),
                ModBlocks.LAUNCH_CONTROLLER.get(), ModBlocks.TERRAFORMING_SPIRE.get(), ModBlocks.DATA_MONOLITH.get(), ModBlocks.DOCKING_CLAMP.get(), ModBlocks.TUBES.get("docking_collar").get(), ModBlocks.HANGAR_CRADLE.get(),
                ModBlocks.BACKUP_CORE.get(), ModBlocks.JUMP_DRIVE.get());
        // The launch complex's ring: our frame blocks, and Create's sturdier casings when Create is there.
        tag(ModBlocks.LAUNCH_FRAME).add(ModBlocks.SCAFFOLD.get(), ModBlocks.PORTAL_FRAME.get())
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "industrial_iron_block"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "andesite_casing"));
        // A Spire tower's frame: the same blocks by default, its own tag so a pack can tell them apart.
        tag(ModBlocks.SPIRE_FRAME).addTag(ModBlocks.LAUNCH_FRAME);
        tag(ModBlocks.MATTER_EXTRACTOR_FRAME).addTag(ModBlocks.LAUNCH_FRAME);
        tag(ModBlocks.PORTAL_FRAMES).add(ModBlocks.PORTAL_FRAME.get());
        tag(ModBlocks.ASTEROID_ORES).add(ModBlocks.ASTEROID_IRON_ORE.get(), ModBlocks.ASTEROID_COPPER_ORE.get(), ModBlocks.ASTEROID_ZINC_ORE.get(), ModBlocks.ASTEROID_GOLD_ORE.get(), ModBlocks.ASTEROID_COAL_ORE.get(), ModBlocks.ASTEROID_LEAD_ORE.get(), ModBlocks.ASTEROID_NICKEL_ORE.get(), ModBlocks.ASTEROID_LITHIUM_ORE.get(), ModBlocks.ASTEROID_VOID_ALLOY_ORE.get(), ModBlocks.ASTEROID_REDSTONE_ORE.get(), ModBlocks.ASTEROID_QUARTZ_ORE.get(), ModBlocks.ASTEROID_PLATINUM_ORE.get());
        tag(ModBlocks.RICH_ROCK).add(ModBlocks.RICH_ASTEROID_SILICATE.get(), ModBlocks.RICH_ASTEROID_ICE.get(), ModBlocks.RICH_ASTEROID_CARBON.get(), ModBlocks.RICH_ASTEROID_METALLIC.get());
        // A rock shower's ores: the early ones, which come in rocks of any size, so a shower never brings a late ore early.
        tag(ModBlocks.SHOWER_ORES).add(ModBlocks.ASTEROID_IRON_ORE.get(), ModBlocks.ASTEROID_COPPER_ORE.get(), ModBlocks.ASTEROID_COAL_ORE.get(), ModBlocks.ASTEROID_QUARTZ_ORE.get());
        tag(ModBlocks.PROSPECTED).addTag(ModBlocks.ASTEROID_ORES).addTag(ModBlocks.RICH_ROCK);
        tag(ModBlocks.ASTEROID_BLOCKS).add(ModBlocks.ASTEROID_SILICATE.get(), ModBlocks.ASTEROID_ICE.get(),
                ModBlocks.ASTEROID_CARBON.get(), ModBlocks.ASTEROID_METALLIC.get())
                // Crystal clusters are rock of their kind: ground by a drill, taken by a tug with their rock (asteroid-crystals).
                .add(ModBlocks.CRYSTAL_SILICATE.get(), ModBlocks.CRYSTAL_ICE.get(), ModBlocks.CRYSTAL_CARBON.get(), ModBlocks.CRYSTAL_METALLIC.get()).addTag(ModBlocks.ASTEROID_ORES).addTag(ModBlocks.RICH_ROCK);
        ModBlocks.ASTEROID_STONES.values().forEach(stone -> tag(ModBlocks.ASTEROID_BLOCKS).add(stone.get()));
        tag(ModBlocks.DRIFTING_ROCK).addTag(ModBlocks.ASTEROID_BLOCKS);
        tag(ModBlocks.DRIFTS_ALONG).add(Blocks.SNOW);
        tag(com.voidreclaimer.registry.ModTags.LEAVES_NO_GHOST).addTag(ModBlocks.ASTEROID_BLOCKS);
        tag(com.voidreclaimer.registry.ModTags.GHOST_KEEPS_DATA).add(ModBlocks.CARVED_BLOCK.get(), ModBlocks.DOME_GLASS.get());
        // A plate put back has its markings again.
        ModBlocks.HULL.values().forEach(set -> tag(com.voidreclaimer.registry.ModTags.GHOST_KEEPS_DATA).add(set.stenciled().get()));
        // A wreck's own blocks hum with its failing electrics when touched (ambience-sounds).
        tag(com.voidreclaimer.registry.ModTags.WRECK_ELECTRICS).add(ModBlocks.RELIC_HULL.get(), ModBlocks.RELIC_SEAT.get(), ModBlocks.RELIC_CASING.get(),
                ModBlocks.RELIC_ARRAY.get(), ModBlocks.RELIC_LOCKER.get(), ModBlocks.RELIC_CORE.get());
        // The rock a black hole's inner band breaks (blackhole/BlackHoleRock): asteroid rock, not what a player builds in the world.
        tag(com.voidreclaimer.registry.ModTags.TORN_BY_BLACK_HOLES).addTag(ModBlocks.ASTEROID_BLOCKS);
        tag(ModBlocks.SALVAGEABLE).add(ModBlocks.RELIC_HULL.get(), ModBlocks.RELIC_SEAT.get(), ModBlocks.RELIC_CASING.get(), ModBlocks.RELIC_ARRAY.get(),
                ModBlocks.RELIC_LOCKER.get(), ModBlocks.RELIC_CORE.get(), ModBlocks.WRECK_NAV_LIGHT.get(), ModBlocks.WRECK_EMERGENCY_LIGHT.get(),
                ModBlocks.WRECK_SPARKS.get());
        tag(ModBlocks.SALVAGEABLE).add(ModBlocks.SCAFFOLD.get(), ModBlocks.TETHER_ANCHOR.get(), ModBlocks.SKY_SENSOR.get(), ModBlocks.SURVEY_SCANNER.get(), ModBlocks.BACKUP_CORE.get(),
                ModBlocks.PORTAL_FRAME.get(), ModBlocks.TERRAFORMING_SPIRE.get());
        tag(ModBlocks.SALVAGEABLE).add(ModBlocks.VESSEL_SENSOR.get());
        // Heavy parts (IDEA-008): only the Heavy Salvage Tool cuts them free.
        tag(ModBlocks.HEAVY_SALVAGE).add(ModBlocks.ENGINE_ASSEMBLY.get(), ModBlocks.REACTOR_HOUSING.get(), ModBlocks.CARGO_CRANE.get());
        tag(ModBlocks.SALVAGEABLE).addTag(ModBlocks.RELIC_PROPS);
        // What a Display Link can read as a device: each block of ours whose block entity registers a Forge Energy or a fluid capability
        // (MachineSetup.registerCapabilities), and the Monolith's stone, which carries the Monolith's own.
        List<Supplier<? extends BlockEntityType<?>>> stores = List.of(ModBlockEntities.STATION_ANCHOR, ModBlockEntities.PROBE_LAUNCHER,
                ModBlockEntities.DATA_MONOLITH, ModBlockEntities.SHIELD_PYLON, ModBlockEntities.SPIRE, ModBlockEntities.ELECTROLYZER,
                ModBlockEntities.CLOUD_SIPHON, ModBlockEntities.CHEMICAL_THRUSTER, ModBlockEntities.BIO_ENGINE, ModBlockEntities.ION_THRUSTER,
                ModBlockEntities.RCS_THRUSTER, ModBlockEntities.GYROSCOPE, ModBlockEntities.RELAY, ModBlockEntities.GRAVITY_GENERATOR,
                ModBlockEntities.ARTIFICIAL_MASS, ModBlockEntities.SHIP_LIGHT, ModBlockEntities.WIRED_PLATE, ModBlockEntities.HULL_BATTERY, ModBlockEntities.STRAPPED_FUEL_TANK, ModBlockEntities.AIR_VENT, ModBlockEntities.CARGO_RAILGUN,
                ModBlockEntities.RAILGUN_CATCHER, ModBlockEntities.CHARGING_PAD, ModBlockEntities.HEATER, ModBlockEntities.SOLAR_PANEL, ModBlockEntities.SOLAR_WING, ModBlockEntities.SWARM_DISH,
                ModBlockEntities.FABRICATOR, ModBlockEntities.BLUEPRINT_PRINTER, ModBlockEntities.GREENHOUSE, ModBlockEntities.POWERED_PRESS, ModBlockEntities.RECYCLER, ModBlockEntities.JUMP_DRIVE,
                ModBlockEntities.MATTER_EXTRACTOR, ModBlockEntities.REPAIR_BAY);
        ModBlocks.BLOCKS.getEntries().forEach(entry -> {
            BlockState state = entry.get().defaultBlockState();
            if (stores.stream().anyMatch(type -> type.get().isValid(state))) {
                tag(ModBlocks.DISPLAY_READABLE).add(entry.get());
            }
        });
        tag(ModBlocks.DISPLAY_READABLE).add(ModBlocks.MONOLITH_STONE.get());
        // What a Display Link reads as a machine: each block a Holo Projector's machine readout reads (ReadoutKinds: helm, thruster, siphon,
        // electrolyzer, spinner, launch_complex, spire, backup_core).
        tag(ModBlocks.DISPLAY_MACHINES).add(ModBlocks.HELM.get(), ModBlocks.CHEMICAL_THRUSTER.get(), ModBlocks.ION_THRUSTER.get(),
                ModBlocks.CLOUD_SIPHON.get(), ModBlocks.ELECTROLYZER.get(), ModBlocks.SPINNER.get(), ModBlocks.LAUNCH_CONTROLLER.get(),
                ModBlocks.TERRAFORMING_SPIRE.get(), ModBlocks.BACKUP_CORE.get());
        // What a Fabricator counts as storage, and nothing it never does (a pack fills the second).
        tag(com.voidreclaimer.registry.ModTags.LINKED_STORAGE).add(ModBlocks.STATION_CORE.get(), ModBlocks.STATION_ANCHOR.get(), ModBlocks.RELIC_LOCKER.get(),
                        ModBlocks.CREW_LOCKER.get(), ModBlocks.MEDICINE_CABINET.get(), ModBlocks.PARTS_SHELF.get(), ModBlocks.CARGO_CRATE.get())
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "chests"))
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "barrels"))
                // Vanilla's own tag: NeoForge has no c:shulker_boxes for blocks, only for items, so that one alone named no box at all.
                .addTag(net.minecraft.tags.BlockTags.SHULKER_BOXES)
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "shulker_boxes"))
                .addOptionalTag(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "toolboxes"))
                .addOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "item_vault"));
        tag(com.voidreclaimer.registry.ModTags.NOT_LINKED);
        tag(com.voidreclaimer.registry.ModTags.STORAGE_LINK_CABLES).add(ModBlocks.STORAGE_LINK_CABLE.get());
        tag(com.voidreclaimer.registry.ModTags.READS_STORAGE_LINKS).add(ModBlocks.FABRICATOR.get(), ModBlocks.BLUEPRINT_PRINTER.get(), ModBlocks.REPAIR_BAY.get());
    }
}
