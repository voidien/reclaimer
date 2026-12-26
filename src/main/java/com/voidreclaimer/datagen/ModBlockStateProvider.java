package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModItems;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModBlockStateProvider extends BlockStateProvider {
    public ModBlockStateProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, VoidReclaimer.MOD_ID, helper);
    }

    /** A pod that sinks as its four petals fold out. */
    /** One of the wreck plate's other faces. */
    private net.neoforged.neoforge.client.model.generators.ModelFile wreckPlate(String face) {
        return models().cubeAll("relic_hull_" + face, modLoc("block/relic_hull_" + face));
    }

    private net.neoforged.neoforge.client.model.generators.ModelFile capsuleStage(int stage) {
        var texture = modLoc("block/probe_capsule");
        int pod = 14 - 4 * stage;
        int reach = Math.min(5, 2 * stage);
        var model = models().getBuilder("block/probe_capsule_" + stage).parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", texture).texture("all", texture);
        model.element().from(5, 0, 5).to(11, pod, 11).allFaces((direction, face) -> face.texture("#all")).end();
        if (reach > 0) {
            model.element().from(5 - reach, 0, 6).to(5, 1, 10).allFaces((direction, face) -> face.texture("#all")).end();
            model.element().from(11, 0, 6).to(11 + reach, 1, 10).allFaces((direction, face) -> face.texture("#all")).end();
            model.element().from(6, 0, 5 - reach).to(10, 1, 5).allFaces((direction, face) -> face.texture("#all")).end();
            model.element().from(6, 0, 11).to(10, 1, 11 + reach).allFaces((direction, face) -> face.texture("#all")).end();
        }
        return model;
    }

    /**
     * A full block that wears ({@code api.blockwear.BlockWearStage.STAGE}): whole it is {@code whole}; worn, damaged and failing it is the
     * same cube with the stage's crack drawn over it ({@code textures/block/wear_crack_1} to {@code _3}, placeholders), a second element
     * of the same size, as grass's side overlay is, cut out so the crack's clear pixels show the block (block wear PR 4a).
     */
    private net.neoforged.neoforge.client.model.generators.ModelFile wearCubeParent;

    private void wearingCube(net.minecraft.world.level.block.Block block, net.neoforged.neoforge.client.model.generators.ModelFile whole,
            net.minecraft.resources.ResourceLocation texture) {
        if (wearCubeParent == null) {
            var parent = models().getBuilder("block/wear_cube").parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", "#all");
            parent.element().from(0, 0, 0).to(16, 16, 16).allFaces((direction, face) -> face.texture("#all").cullface(direction)).end();
            parent.element().from(0, 0, 0).to(16, 16, 16).allFaces((direction, face) -> face.texture("#crack").cullface(direction)).end();
            wearCubeParent = parent;
        }
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
        var stages = new net.neoforged.neoforge.client.model.generators.ModelFile[4];
        stages[0] = whole;
        for (int stage = 1; stage <= 3; stage++) {
            stages[stage] = models().getBuilder("block/" + name + "_wear_" + stage).parent(wearCubeParent)
                    .texture("all", texture).texture("crack", modLoc("block/wear_crack_" + stage)).renderType("cutout");
        }
        // A window's tint is the drawing code's (client/render/WindowModel).
        getVariantBuilder(block).forAllStatesExcept(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(stages[state.getValue(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE)]).build(), com.voidreclaimer.hull.GlassTint.TINT);
        simpleBlockItem(block, whole);
    }

    /**
     * A slab that wears: whole it is its own bottom, top and double models; worn, damaged and failing each half is the same half with the
     * stage's crack drawn over it, cut out ({@code block/wear_slab}, {@code block/wear_slab_top}), and a double slab is its full block's
     * stage model ({@link #wearingCube}) (block wear PR 4b).
     */
    private net.neoforged.neoforge.client.model.generators.ModelFile[] wearSlabParents;
    /** The stairs' three shapes in each stage's crack, shared by every stairs that wears: [stage - 1][straight, inner, outer]. */
    private net.neoforged.neoforge.client.model.generators.ModelFile[][] wearStairsCracks;

    private void wearingSlab(net.minecraft.world.level.block.SlabBlock block, net.neoforged.neoforge.client.model.generators.ModelFile bottom,
            net.neoforged.neoforge.client.model.generators.ModelFile top, String full, net.minecraft.resources.ResourceLocation texture) {
        if (wearSlabParents == null) {
            var lower = models().getBuilder("block/wear_slab").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", "#all");
            var upper = models().getBuilder("block/wear_slab_top").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", "#all");
            for (String layer : new String[] {"#all", "#crack"}) {
                lower.element().from(0, 0, 0).to(16, 8, 16)
                        .allFaces((direction, face) -> {
                            face.texture(layer);
                            if (direction != net.minecraft.core.Direction.UP) {
                                face.cullface(direction);
                            }
                        }).end();
                upper.element().from(0, 8, 0).to(16, 16, 16)
                        .allFaces((direction, face) -> {
                            face.texture(layer);
                            if (direction != net.minecraft.core.Direction.DOWN) {
                                face.cullface(direction);
                            }
                        }).end();
            }
            wearSlabParents = new net.neoforged.neoforge.client.model.generators.ModelFile[] {lower, upper};
        }
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
        var models = new net.neoforged.neoforge.client.model.generators.ModelFile[3][4];
        models[0][0] = bottom;
        models[1][0] = top;
        models[2][0] = models().getExistingFile(modLoc("block/" + full));
        for (int stage = 1; stage <= 3; stage++) {
            var crack = modLoc("block/wear_crack_" + stage);
            models[0][stage] = models().getBuilder("block/" + name + "_wear_" + stage).parent(wearSlabParents[0])
                    .texture("all", texture).texture("crack", crack).renderType("cutout");
            models[1][stage] = models().getBuilder("block/" + name + "_top_wear_" + stage).parent(wearSlabParents[1])
                    .texture("all", texture).texture("crack", crack).renderType("cutout");
            models[2][stage] = models().getExistingFile(modLoc("block/" + full + "_wear_" + stage));
        }
        getVariantBuilder(block).forAllStatesExcept(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(models[switch (state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)) {
                    case BOTTOM -> 0;
                    case TOP -> 1;
                    case DOUBLE -> 2;
                }][state.getValue(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE)]).build(),
                net.minecraft.world.level.block.SlabBlock.WATERLOGGED);
    }

    /**
     * A pillar that wears (the hull frame): its axis models stay as they are, and at each stage a crack cube is drawn over them, cut out, as
     * a part of its own ({@code block/wear_crack_cube_<stage>}, a full cube of the stage's crack and nothing else). A part beside the axis
     * parts keeps the column's own faces and turns, and needs no copy of the column's model (block wear PR 4c).
     */
    private void wearingPillar(net.minecraft.world.level.block.RotatedPillarBlock block, net.neoforged.neoforge.client.model.generators.ModelFile vertical,
            net.neoforged.neoforge.client.model.generators.ModelFile horizontal) {
        var axis = net.minecraft.world.level.block.RotatedPillarBlock.AXIS;
        var parts = getMultipartBuilder(block);
        parts.part().modelFile(vertical).addModel().condition(axis, net.minecraft.core.Direction.Axis.Y).end();
        parts.part().modelFile(horizontal).rotationX(90).addModel().condition(axis, net.minecraft.core.Direction.Axis.Z).end();
        parts.part().modelFile(horizontal).rotationX(90).rotationY(90).addModel().condition(axis, net.minecraft.core.Direction.Axis.X).end();
        for (int stage = 1; stage <= 3; stage++) {
            var crack = models().getBuilder("block/wear_crack_cube_" + stage).parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", "#crack").texture("crack", modLoc("block/wear_crack_" + stage)).renderType("cutout");
            crack.element().from(0, 0, 0).to(16, 16, 16).allFaces((direction, face) -> face.texture("#crack").cullface(direction)).end();
            parts.part().modelFile(crack).addModel().condition(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE, stage).end();
        }
    }

    /**
     * Stairs that wear (the hull plating's): its three shapes, turned as {@code stairsBlock} turns them, and at each stage the same shape
     * again with the stage's crack as every texture, cut out, a part of its own that also asks for that stage (block wear PR 4d). A
     * multipart, as the pane's, because a variant draws one model and the crack must keep the stairs' own shape, not a cube's.
     */
    private void wearingStairs(net.minecraft.world.level.block.StairBlock block, net.minecraft.resources.ResourceLocation texture) {
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (wearStairsCracks == null) {
            wearStairsCracks = new net.neoforged.neoforge.client.model.generators.ModelFile[3][];
            for (int stage = 1; stage <= 3; stage++) {
                var crack = modLoc("block/wear_crack_" + stage);
                String base = "wear_stairs_crack_" + stage;
                wearStairsCracks[stage - 1] = new net.neoforged.neoforge.client.model.generators.ModelFile[] {
                        models().stairs(base, crack, crack, crack).renderType("cutout"),
                        models().stairsInner(base + "_inner", crack, crack, crack).renderType("cutout"),
                        models().stairsOuter(base + "_outer", crack, crack, crack).renderType("cutout")};
            }
        }
        var own = new net.neoforged.neoforge.client.model.generators.ModelFile[] {models().stairs(name, texture, texture, texture),
                models().stairsInner(name + "_inner", texture, texture, texture), models().stairsOuter(name + "_outer", texture, texture, texture)};
        var parts = getMultipartBuilder(block);
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (net.minecraft.world.level.block.state.properties.Half half : net.minecraft.world.level.block.state.properties.Half.values()) {
                for (net.minecraft.world.level.block.state.properties.StairsShape shape : net.minecraft.world.level.block.state.properties.StairsShape.values()) {
                    // As stairsBlock turns them: the model faces east, a left corner is a quarter turn back, an upside-down corner a quarter on.
                    int yRot = (int) facing.getClockWise().toYRot();
                    boolean left = shape == net.minecraft.world.level.block.state.properties.StairsShape.INNER_LEFT
                            || shape == net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT;
                    boolean straight = shape == net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT;
                    boolean top = half == net.minecraft.world.level.block.state.properties.Half.TOP;
                    yRot = (yRot + (left ? 270 : 0) + (!straight && top ? 90 : 0)) % 360;
                    int which = straight ? 0 : shape == net.minecraft.world.level.block.state.properties.StairsShape.INNER_LEFT
                            || shape == net.minecraft.world.level.block.state.properties.StairsShape.INNER_RIGHT ? 1 : 2;
                    for (int stage = 0; stage <= 3; stage++) {
                        var part = parts.part().modelFile(stage == 0 ? own[which] : wearStairsCracks[stage - 1][which]).rotationX(top ? 180 : 0)
                                .rotationY(yRot).uvLock(yRot != 0 || top).addModel()
                                .condition(net.minecraft.world.level.block.StairBlock.FACING, facing)
                                .condition(net.minecraft.world.level.block.StairBlock.HALF, half)
                                .condition(net.minecraft.world.level.block.StairBlock.SHAPE, shape);
                        if (stage > 0) {
                            part.condition(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE, stage);
                        }
                        part.end();
                    }
                }
            }
        }
    }

    /**
     * A pane that wears (the viewport pane): its own parts stay, and at each stage the same nine parts are drawn again with the stage's crack
     * as both textures, cut out, each also asking for that stage (block wear PR 4d). Call it after the pane's own block state.
     */
    private void wearingPaneCracks(net.minecraft.world.level.block.IronBarsBlock block) {
        var parts = getMultipartBuilder(block);
        for (int stage = 1; stage <= 3; stage++) {
            var crack = modLoc("block/wear_crack_" + stage);
            String name = "block/wear_pane_crack_" + stage;
            var post = models().panePost(name + "_post", crack, crack).renderType("cutout");
            var side = models().paneSide(name + "_side", crack, crack).renderType("cutout");
            var sideAlt = models().paneSideAlt(name + "_side_alt", crack, crack).renderType("cutout");
            var noSide = models().paneNoSide(name + "_noside", crack).renderType("cutout");
            var noSideAlt = models().paneNoSideAlt(name + "_noside_alt", crack).renderType("cutout");
            var wear = com.voidreclaimer.api.blockwear.BlockWearStage.STAGE;
            parts.part().modelFile(post).addModel().condition(wear, stage).end();
            for (var entry : net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.entrySet()) {
                var dir = entry.getKey();
                if (!dir.getAxis().isHorizontal()) {
                    continue;
                }
                boolean alt = dir == net.minecraft.core.Direction.SOUTH;
                parts.part().modelFile(alt || dir == net.minecraft.core.Direction.WEST ? sideAlt : side)
                        .rotationY(dir.getAxis() == net.minecraft.core.Direction.Axis.X ? 90 : 0).addModel()
                        .condition(entry.getValue(), true).condition(wear, stage).end();
                parts.part().modelFile(alt || dir == net.minecraft.core.Direction.EAST ? noSideAlt : noSide)
                        .rotationY(dir == net.minecraft.core.Direction.WEST ? 270 : dir == net.minecraft.core.Direction.SOUTH ? 90 : 0).addModel()
                        .condition(entry.getValue(), false).condition(wear, stage).end();
            }
        }
    }

    @Override
    protected void registerStatesAndModels() {
        // Our fluids' blocks take water's own model, which is only its particle: the fluid renderer draws them.
        for (var fluid : com.voidreclaimer.registry.ModFluids.ALL) {
            simpleBlock(fluid.block().get(), models().getExistingFile(mcLoc("block/water")));
        }
        simpleBlockWithItem(ModBlocks.SCAFFOLD.get(), cubeAll(ModBlocks.SCAFFOLD.get()));
        simpleBlockWithItem(ModBlocks.AIRSHIP_ENVELOPE.get(), cubeAll(ModBlocks.AIRSHIP_ENVELOPE.get()));
        wearingCube(ModBlocks.GONDOLA_HULL.get(), cubeAll(ModBlocks.GONDOLA_HULL.get()), modLoc("block/gondola_hull"));
        var wired = models().cubeColumn("wired_hull_plate", modLoc("block/wired_hull_plate"), modLoc("block/wired_hull_plate_end"));
        simpleBlockWithItem(ModBlocks.WIRED_HULL_PLATE.get(), wired);
        simpleBlock(ModBlocks.WIRED_HULL_PLATE_SHAPED.get(), wired);
        simpleBlockWithItem(ModBlocks.HULL_BATTERY.get(), cubeAll(ModBlocks.HULL_BATTERY.get()));
        simpleBlockWithItem(ModBlocks.JUMP_DRIVE.get(), cubeAll(ModBlocks.JUMP_DRIVE.get()));
        var matterExtractor = models().orientable("matter_extractor", modLoc("block/matter_extractor_side"), modLoc("block/matter_extractor_front"),
                modLoc("block/matter_extractor_top"));
        horizontalBlock(ModBlocks.MATTER_EXTRACTOR.get(), matterExtractor);
        simpleBlockItem(ModBlocks.MATTER_EXTRACTOR.get(), matterExtractor);
        wiredConduit();
        storageLinkCable();
        storageLabel();
        var bioEngine = models().cubeBottomTop("bio_engine", modLoc("block/bio_engine_side"), modLoc("block/bio_engine_back"), modLoc("block/bio_engine_nozzle"));
        directionalBlock(ModBlocks.BIO_ENGINE.get(), bioEngine);
        simpleBlockItem(ModBlocks.BIO_ENGINE.get(), bioEngine);
        // The hub and the blades are the Andesite Propeller's, placeholders until our art.
        var hub = new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "block/andesite_propeller/block"));
        directionalBlock(ModBlocks.AIRSHIP_PROPELLER.get(), hub);
        simpleBlockItem(ModBlocks.AIRSHIP_PROPELLER.get(), new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aeronautics", "block/andesite_propeller/item")));
        simpleBlockWithItem(ModBlocks.VESSEL_SENSOR.get(), cubeAll(ModBlocks.VESSEL_SENSOR.get()));
        simpleBlockWithItem(ModBlocks.TETHER_ANCHOR.get(), models().getExistingFile(modLoc("block/tether_anchor")));
        simpleBlockWithItem(ModBlocks.SKY_SENSOR.get(), cubeAll(ModBlocks.SKY_SENSOR.get()));
        simpleBlockWithItem(ModBlocks.SURVEY_SCANNER.get(), cubeAll(ModBlocks.SURVEY_SCANNER.get()));
        simpleBlockWithItem(ModBlocks.BACKUP_CORE.get(), cubeAll(ModBlocks.BACKUP_CORE.get()));
        kineticModel(ModBlocks.ELECTROLYZER.get(), kitWhole("electrolyzer"), null);
        machine(ModBlocks.SPINNER.get(), "spinner");
        kineticModel(ModBlocks.CLOUD_SIPHON.get(), kitWhole("cloud_siphon"), null);
        machine(ModBlocks.KINETIC_DRIVE_BASE.get(), "kinetic_drive_base");
        // The launch complex: the controller faces the pad; the pad filler is invisible (a model with no faces).
        var launchController = models().orientable("launch_controller", modLoc("block/launch_controller_side"),
                modLoc("block/launch_controller_front"), modLoc("block/launch_controller_top"));
        horizontalBlock(ModBlocks.LAUNCH_CONTROLLER.get(), launchController);
        simpleBlockItem(ModBlocks.LAUNCH_CONTROLLER.get(), launchController);
        simpleBlock(ModBlocks.LAUNCH_PAD.get(), models().getBuilder("launch_pad").texture("particle", modLoc("block/launch_controller_side")));
        kineticModel(ModBlocks.QUANTUM_RECEIVER.get(), kitWhole("quantum_receiver", "mount", "dish", "focus"), kitWhole("quantum_receiver_upright", "dish", "focus"));
        kineticModel(ModBlocks.SOLAR_TRACKER.get(), kitWhole("solar_tracker", "yoke"), kitWhole("solar_tracker_upright", "yoke"));
        kineticModel(ModBlocks.SOLAR_TRACKER_MK2.get(), kitWhole("solar_tracker_mk2", "yoke"), kitWhole("solar_tracker_mk2_upright", "yoke"));
        kineticModel(ModBlocks.STEAM_TURBINE.get(), kitWhole("steam_turbine", "fire"), kitWhole("steam_turbine_upright", "fire"));
        // A half-height panel: cells on top, a metal frame round the sides and under it.
        var panel = models().slab("solar_panel", modLoc("block/solar_panel_side"), modLoc("block/solar_panel_bottom"), modLoc("block/solar_panel_top"));
        simpleBlock(ModBlocks.SOLAR_PANEL.get(), panel);
        simpleBlockItem(ModBlocks.SOLAR_PANEL.get(), panel);
        // The Folded Solar Wing: a plate on the wall and a brass housing, opening south; its sheets are drawn by SolarWingRenderer, and stand folded on its item.
        for (String part : java.util.List.of("folded_solar_wing", "folded_solar_wing_item")) {
            var wing = models().withExistingParent(part, "minecraft:block/block").texture("particle", modLoc("block/solar_wing_root")).texture("root", modLoc("block/solar_wing_root"))
                    .texture("back", modLoc("block/solar_wing_back")).texture("cells", modLoc("block/solar_wing_cells"));
            wing.element().from(0, 3, 0).to(16, 13, 2).allFaces((side, face) -> face.texture("#back")).end();
            wing.element().from(1, 4, 2).to(15, 12, 5).allFaces((side, face) -> face.texture("#root")).end();
            wing.element().from(0, 5, 2).to(1, 11, 8).allFaces((side, face) -> face.texture("#root")).end();
            wing.element().from(15, 5, 2).to(16, 11, 8).allFaces((side, face) -> face.texture("#root")).end();
            wing.element().from(5, 2, 1).to(11, 5, 7).allFaces((side, face) -> face.texture("#back")).end();
            if (part.endsWith("_item")) {
                for (int sheet = 0; sheet < 5; sheet++) {
                    wing.element().from(1, 4, 8 + sheet * 1.6f).to(15, 12, 8.8f + sheet * 1.6f).allFaces((side, face) -> face.texture("#cells")).end();
                }
                simpleBlockItem(ModBlocks.SOLAR_WING.get(), wing);
            } else {
                getVariantBuilder(ModBlocks.SOLAR_WING.get()).forAllStatesExcept(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(wing)
                        .rotationY((int) state.getValue(com.voidreclaimer.machine.SolarWingBlock.FACING).toYRot()).build(),
                        com.voidreclaimer.machine.SolarWingBlock.OPEN, com.voidreclaimer.machine.SolarWingBlock.POWERED);
            }
        }
        simpleBlock(ModBlocks.SOLAR_WING_SHEET.get(), models().getBuilder("solar_wing_sheet").texture("particle", modLoc("block/solar_wing_cells")));
        // The Swarm Dish: the Solar Panel's half-height shape, with placeholder faces copied from it until its own art (docs/art/ASSETS.md).
        var dish = models().slab("swarm_dish", modLoc("block/swarm_dish_side"), modLoc("block/swarm_dish_bottom"), modLoc("block/swarm_dish_top"));
        simpleBlock(ModBlocks.SWARM_DISH.get(), dish);
        simpleBlockItem(ModBlocks.SWARM_DISH.get(), dish);
        // Without its ram, which PoweredPressRenderer draws; the item is whole, its ram up and its lights on.
        var press = models().getExistingFile(modLoc("block/powered_press"));
        var pressOff = models().getExistingFile(modLoc("block/powered_press_off"));
        getVariantBuilder(ModBlocks.POWERED_PRESS.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.voidreclaimer.machine.press.PoweredPressBlock.LIT) ? press : pressOff).build());
        simpleBlockItem(ModBlocks.POWERED_PRESS.get(), kitWhole("powered_press", "ram"));
        // A placeholder until its own art: the press's open frame, with no ram in it.
        // Without its rollers, which RecyclerRenderer draws; the item is whole, its lights on.
        var recycler = models().getExistingFile(modLoc("block/recycler"));
        var recyclerOff = models().getExistingFile(modLoc("block/recycler_off"));
        getVariantBuilder(ModBlocks.RECYCLER.get()).forAllStates(state -> ConfiguredModel.builder()
                .modelFile(state.getValue(com.voidreclaimer.recycler.RecyclerBlock.LIT) ? recycler : recyclerOff).build());
        simpleBlockItem(ModBlocks.RECYCLER.get(), kitWhole("recycler", "front_roller", "back_roller"));
        // A glass dome over a planted bed; the model names its own translucent render type.
        var greenhouse = models().getExistingFile(modLoc("block/greenhouse"));
        simpleBlock(ModBlocks.GREENHOUSE.get(), greenhouse);
        simpleBlockItem(ModBlocks.GREENHOUSE.get(), greenhouse);
        simpleBlockWithItem(ModBlocks.PAYLOAD_CHAMBER.get(), cubeAll(ModBlocks.PAYLOAD_CHAMBER.get()));
        simpleBlockWithItem(ModBlocks.MAGNETIC_BARREL_NOZZLE.get(), cubeAll(ModBlocks.MAGNETIC_BARREL_NOZZLE.get()));
        simpleBlockWithItem(ModBlocks.PORTAL_FRAME.get(), cubeAll(ModBlocks.PORTAL_FRAME.get()));
        // The Spire faces its tower; the column filler is invisible (a model with no faces).
        var spire = cubeAll(ModBlocks.TERRAFORMING_SPIRE.get());
        horizontalBlock(ModBlocks.TERRAFORMING_SPIRE.get(), spire);
        simpleBlockItem(ModBlocks.TERRAFORMING_SPIRE.get(), spire);
        simpleBlock(ModBlocks.SPIRE_COLUMN.get(), models().getBuilder("spire_column").texture("particle", modLoc("block/terraforming_spire")));
        var thruster = models().getExistingFile(modLoc("block/chemical_thruster"));
        directionalBlock(ModBlocks.CHEMICAL_THRUSTER.get(), thruster);
        simpleBlockItem(ModBlocks.CHEMICAL_THRUSTER.get(), thruster);
        var ion = models().getExistingFile(modLoc("block/ion_thruster"));
        directionalBlock(ModBlocks.ION_THRUSTER.get(), ion);
        simpleBlockItem(ModBlocks.ION_THRUSTER.get(), ion);
        // Like the RCS Thruster, the Gyroscope's item keeps its flat icon: only the placed block needs a model.
        simpleBlock(ModBlocks.GYROSCOPE.get(), kitWhole("reaction_wheel_gyroscope", "wheel", "ring"));
        // The RCS Thruster's item keeps its flat icon (a material): only the placed block needs a model here.
        directionalBlock(ModBlocks.RCS_THRUSTER.get(), models().getExistingFile(modLoc("block/rcs_thruster")));
        // The Helm is drawn by GeckoLib; the blockstate points at an empty model and the item at a flat icon.
        getVariantBuilder(ModBlocks.HELM.get()).forAllStates(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(models().getBuilder("helm").texture("particle", modLoc("block/helm_particle"))).build());
        itemModels().basicItem(ModItems.HELM.get());
        simpleBlock(ModBlocks.HELM_TOP.get(), models().getBuilder("helm_top").texture("particle", modLoc("block/helm_particle")));
        var stationCore = models().cubeBottomTop("station_core", modLoc("block/station_core_side"), modLoc("block/station_core_bottom"), modLoc("block/station_core_top"));
        horizontalBlock(ModBlocks.STATION_CORE.get(), stationCore);
        simpleBlockItem(ModBlocks.STATION_CORE.get(), stationCore);
        var stationAnchor = models().cubeBottomTop("station_anchor", modLoc("block/station_anchor_side"), modLoc("block/station_anchor_bottom"), modLoc("block/station_anchor_top"));
        horizontalBlock(ModBlocks.STATION_ANCHOR.get(), stationAnchor);
        simpleBlockItem(ModBlocks.STATION_ANCHOR.get(), stationAnchor);
        var clamp = kitWhole("docking_clamp", "jaw_n", "jaw_e", "jaw_s", "jaw_w");
        directionalBlock(ModBlocks.DOCKING_CLAMP.get(), clamp);
        simpleBlockItem(ModBlocks.DOCKING_CLAMP.get(), clamp);
        simpleBlockWithItem(ModBlocks.REPAIR_BAY.get(), cubeAll(ModBlocks.REPAIR_BAY.get()));
        simpleBlockWithItem(ModBlocks.REPAIR_BAY_FRAME.get(), cubeAll(ModBlocks.REPAIR_BAY_FRAME.get()));
        var magClamp = models().getExistingFile(modLoc("block/mag_clamp"));
        directionalBlock(ModBlocks.MAG_CLAMP.get(), magClamp);
        simpleBlockItem(ModBlocks.MAG_CLAMP.get(), magClamp);
        var tug = models().cubeBottomTop("asteroid_tug", modLoc("block/asteroid_tug_side"), modLoc("block/asteroid_tug_back"), modLoc("block/asteroid_tug_face"));
        directionalBlock(ModBlocks.ASTEROID_TUG.get(), tug);
        simpleBlockItem(ModBlocks.ASTEROID_TUG.get(), tug);
        var gravity = models().cubeBottomTop("gravity_generator", modLoc("block/gravity_generator_side"), modLoc("block/gravity_generator_back"), modLoc("block/gravity_generator_face"));
        var gravityLit = models().cubeBottomTop("gravity_generator_lit", modLoc("block/gravity_generator_side"), modLoc("block/gravity_generator_back"), modLoc("block/gravity_generator_face_lit"));
        directionalBlock(ModBlocks.GRAVITY_GENERATOR.get(), state -> state.getValue(com.voidreclaimer.station.GravityGeneratorBlock.LIT) ? gravityLit : gravity);
        simpleBlockItem(ModBlocks.GRAVITY_GENERATOR.get(), gravity);
        var mass = models().cubeAll("artificial_mass", modLoc("block/artificial_mass"));
        var massLit = models().cubeAll("artificial_mass_lit", modLoc("block/artificial_mass_lit"));
        getVariantBuilder(ModBlocks.ARTIFICIAL_MASS.get()).forAllStatesExcept(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(state.getValue(com.voidreclaimer.station.ArtificialMassBlock.LIT) ? massLit : mass).build(), com.voidreclaimer.station.ArtificialMassBlock.POWERED);
        simpleBlockItem(ModBlocks.ARTIFICIAL_MASS.get(), mass);
        // Its front is the model's north side.
        var crewStation = kitWhole("crew_station");
        horizontalBlock(ModBlocks.CREW_STATION.get(), crewStation);
        simpleBlockItem(ModBlocks.CREW_STATION.get(), crewStation);
        var uplinkSeat = kitWhole("uplink_seat");
        horizontalBlock(ModBlocks.UPLINK_SEAT.get(), uplinkSeat);
        simpleBlockItem(ModBlocks.UPLINK_SEAT.get(), uplinkSeat);
        simpleBlockWithItem(ModBlocks.CHARGING_PAD.get(), models().slab("charging_pad", modLoc("block/charging_pad_side"), modLoc("block/charging_pad_side"), modLoc("block/charging_pad_top")));
        // The Heater: one model per heat, the grille dark, orange (heated) or cyan (superheated).
        var heaterCold = models().cubeBottomTop("heater", modLoc("block/heater_side"), modLoc("block/heater_top"), modLoc("block/heater_top"));
        var heaterHeated = models().cubeBottomTop("heater_heated", modLoc("block/heater_side_heated"), modLoc("block/heater_top"), modLoc("block/heater_top"));
        var heaterSuper = models().cubeBottomTop("heater_superheated", modLoc("block/heater_side_superheated"), modLoc("block/heater_top"), modLoc("block/heater_top"));
        getVariantBuilder(ModBlocks.HEATER.get()).forAllStates(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(switch (state.getValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL)) {
                    case SEETHING -> heaterSuper;
                    case FADING, KINDLED -> heaterHeated;
                    case NONE, SMOULDERING -> heaterCold;
                }).build());
        simpleBlockItem(ModBlocks.HEATER.get(), heaterCold);
        var fabricator = models().getExistingFile(modLoc("block/fabricator"));
        simpleBlock(ModBlocks.FABRICATOR.get(), fabricator);
        simpleBlockItem(ModBlocks.FABRICATOR.get(), fabricator);
        simpleBlockWithItem(ModBlocks.DUST_TANK.get(), cubeAll(ModBlocks.DUST_TANK.get()));
        simpleBlockWithItem(ModBlocks.BLUEPRINT_PRINTER.get(), models().cubeColumn("blueprint_printer", modLoc("block/blueprint_printer_side"), modLoc("block/blueprint_printer_top")));
        var relay = models().getExistingFile(modLoc("block/relay"));
        var relayLit = models().getExistingFile(modLoc("block/relay_lit"));
        getVariantBuilder(ModBlocks.RELAY.get()).forAllStates(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(state.getValue(com.voidreclaimer.link.RelayBlock.LIT) ? relayLit : relay).build());
        simpleBlockItem(ModBlocks.RELAY.get(), relay);
        simpleBlockWithItem(ModBlocks.MONOLITH_STONE.get(), cubeAll(ModBlocks.MONOLITH_STONE.get()));
        simpleBlockWithItem(ModBlocks.PYLON_STONE.get(), cubeAll(ModBlocks.PYLON_STONE.get()));
        simpleBlockWithItem(ModBlocks.CARGO_RAILGUN.get(), cubeAll(ModBlocks.CARGO_RAILGUN.get()));
        simpleBlockWithItem(ModBlocks.RAILGUN_CATCHER.get(), cubeAll(ModBlocks.RAILGUN_CATCHER.get()));
        simpleBlockWithItem(ModBlocks.PROBE_LAUNCHER.get(), cubeAll(ModBlocks.PROBE_LAUNCHER.get()));
        getVariantBuilder(ModBlocks.PROBE_CAPSULE.get()).forAllStates(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(capsuleStage(state.getValue(com.voidreclaimer.probe.ProbeCapsuleBlock.STAGE))).build());
        // Four faces, one for each place: the rusty one is the item's and one block in six.
        var rusty = cubeAll(ModBlocks.RELIC_HULL.get());
        simpleBlock(ModBlocks.RELIC_HULL.get(), net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(rusty)
                .nextModel().modelFile(wreckPlate("plain")).weight(3).nextModel().modelFile(wreckPlate("worn")).nextModel().modelFile(wreckPlate("patched")).build());
        simpleBlockItem(ModBlocks.RELIC_HULL.get(), rusty);
        simpleBlockWithItem(ModBlocks.RELIC_CASING.get(), cubeAll(ModBlocks.RELIC_CASING.get()));
        simpleBlockWithItem(ModBlocks.RELIC_ARRAY.get(), cubeAll(ModBlocks.RELIC_ARRAY.get()));
        simpleBlockWithItem(ModBlocks.ENGINE_ASSEMBLY.get(), cubeAll(ModBlocks.ENGINE_ASSEMBLY.get()));
        simpleBlockWithItem(ModBlocks.REACTOR_HOUSING.get(), cubeAll(ModBlocks.REACTOR_HOUSING.get()));
        simpleBlockWithItem(ModBlocks.CARGO_CRANE.get(), cubeAll(ModBlocks.CARGO_CRANE.get()));
        simpleBlockWithItem(ModBlocks.RELIC_SMASHED_INSTRUMENTS.get(), cubeAll(ModBlocks.RELIC_SMASHED_INSTRUMENTS.get()));
        simpleBlockWithItem(ModBlocks.RELIC_POD_CRADLE.get(), cubeAll(ModBlocks.RELIC_POD_CRADLE.get()));
        simpleBlockWithItem(ModBlocks.RELIC_CARGO_RACK.get(), cubeAll(ModBlocks.RELIC_CARGO_RACK.get()));
        simpleBlockWithItem(ModBlocks.RELIC_CROSSED_CHART.get(), cubeAll(ModBlocks.RELIC_CROSSED_CHART.get()));
        simpleBlockWithItem(ModBlocks.WRECK_NAV_LIGHT.get(), cubeAll(ModBlocks.WRECK_NAV_LIGHT.get()));
        simpleBlockWithItem(ModBlocks.WRECK_EMERGENCY_LIGHT.get(), cubeAll(ModBlocks.WRECK_EMERGENCY_LIGHT.get()));
        simpleBlockWithItem(ModBlocks.WRECK_SPARKS.get(), cubeAll(ModBlocks.WRECK_SPARKS.get()));
        // The wreck door: a whole block of plate, its two halves gone into the walls but for their edges once it is open. It faces out.
        var doorShut = models().cube("wreck_door", modLoc("block/relic_casing"), modLoc("block/relic_casing"), modLoc("block/wreck_door"),
                modLoc("block/wreck_door_inside"), modLoc("block/relic_casing"), modLoc("block/relic_casing")).texture("particle", modLoc("block/relic_casing"));
        var doorOpen = models().getBuilder("wreck_door_open").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/relic_casing")).texture("edge", modLoc("block/relic_casing"))
                .element().from(0, 0, 5).to(2, 16, 11).allFaces((direction, face) -> face.texture("#edge")).end()
                .element().from(14, 0, 5).to(16, 16, 11).allFaces((direction, face) -> face.texture("#edge")).end();
        horizontalBlock(ModBlocks.WRECK_DOOR.get(), state -> state.getValue(com.voidreclaimer.relic.WreckDoorBlock.OPEN) ? doorOpen : doorShut);
        simpleBlockItem(ModBlocks.WRECK_DOOR.get(), doorShut);
        simpleBlockWithItem(ModBlocks.RELIC_LOCKER.get(), cubeAll(ModBlocks.RELIC_LOCKER.get()));
        simpleBlock(ModBlocks.RELIC_CORE.get(), cubeAll(ModBlocks.RELIC_CORE.get()));
        stairsBlock(ModBlocks.RELIC_SEAT.get(), modLoc("block/relic_seat"));
        simpleBlockItem(ModBlocks.RELIC_SEAT.get(), new net.neoforged.neoforge.client.model.generators.ModelFile.UncheckedModelFile(modLoc("block/relic_seat")));
        horizontalBlock(ModBlocks.SHIELD_PYLON.get(), cubeAll(ModBlocks.SHIELD_PYLON.get()));
        simpleBlockItem(ModBlocks.SHIELD_PYLON.get(), cubeAll(ModBlocks.SHIELD_PYLON.get()));
        var monolith = models().cubeAll("data_monolith", modLoc("block/data_monolith"));
        var monolithLit = models().cubeAll("data_monolith_lit", modLoc("block/data_monolith_lit"));
        getVariantBuilder(ModBlocks.DATA_MONOLITH.get()).forAllStates(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(state.getValue(com.voidreclaimer.monolith.MonolithBlock.LIT) ? monolithLit : monolith).build());
        simpleBlockItem(ModBlocks.DATA_MONOLITH.get(), monolith);
        var holo = models().getExistingFile(modLoc("block/holo_projector"));
        horizontalBlock(ModBlocks.HOLO_PROJECTOR.get(), holo);
        simpleBlockItem(ModBlocks.HOLO_PROJECTOR.get(), holo);
        portal();
        simpleBlockWithItem(ModBlocks.ASHEN_SLAG.get(), cubeAll(ModBlocks.ASHEN_SLAG.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_SILICATE.get(),cubeAll(ModBlocks.ASTEROID_SILICATE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_ICE.get(), cubeAll(ModBlocks.ASTEROID_ICE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_CARBON.get(), cubeAll(ModBlocks.ASTEROID_CARBON.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_METALLIC.get(), cubeAll(ModBlocks.ASTEROID_METALLIC.get()));
        // Crystal clusters: a cross of crystals in the middle of the cell, the item drawn flat from the same texture (asteroid-crystals).
        for (var crystal : java.util.List.of(ModBlocks.CRYSTAL_SILICATE, ModBlocks.CRYSTAL_ICE, ModBlocks.CRYSTAL_CARBON, ModBlocks.CRYSTAL_METALLIC)) {
            String name = crystal.getId().getPath();
            simpleBlock(crystal.get(), models().cross(name, modLoc("block/" + name)).renderType("cutout"));
            itemModels().withExistingParent(name, mcLoc("item/generated")).texture("layer0", modLoc("block/" + name));
        }
        simpleBlockWithItem(ModBlocks.ASTEROID_IRON_ORE.get(), cubeAll(ModBlocks.ASTEROID_IRON_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_COPPER_ORE.get(), cubeAll(ModBlocks.ASTEROID_COPPER_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_ZINC_ORE.get(), cubeAll(ModBlocks.ASTEROID_ZINC_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_GOLD_ORE.get(), cubeAll(ModBlocks.ASTEROID_GOLD_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_COAL_ORE.get(), cubeAll(ModBlocks.ASTEROID_COAL_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_LEAD_ORE.get(), cubeAll(ModBlocks.ASTEROID_LEAD_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_NICKEL_ORE.get(), cubeAll(ModBlocks.ASTEROID_NICKEL_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_LITHIUM_ORE.get(), cubeAll(ModBlocks.ASTEROID_LITHIUM_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_VOID_ALLOY_ORE.get(), cubeAll(ModBlocks.ASTEROID_VOID_ALLOY_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_REDSTONE_ORE.get(), cubeAll(ModBlocks.ASTEROID_REDSTONE_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_QUARTZ_ORE.get(), cubeAll(ModBlocks.ASTEROID_QUARTZ_ORE.get()));
        simpleBlockWithItem(ModBlocks.ASTEROID_PLATINUM_ORE.get(), cubeAll(ModBlocks.ASTEROID_PLATINUM_ORE.get()));
        // Drawn with the real block's texture: no art of our own until the owner wants some.
        // Create's and TFMG's textures ship in their jars, which datagen's file check doesn't read, so they are vouched for here.
        ModBlocks.STONE_TYPES.forEach(stone -> {
            if (!stone.texture().getNamespace().equals("minecraft")) {
                models().existingFileHelper.trackGenerated(stone.texture(), net.neoforged.neoforge.client.model.generators.ModelProvider.TEXTURE);
            }
            simpleBlockWithItem(ModBlocks.ASTEROID_STONES.get(stone.name()).get(), models().cubeAll(stone.id(), stone.texture()));
        });
        simpleBlockWithItem(ModBlocks.RICH_ASTEROID_SILICATE.get(), cubeAll(ModBlocks.RICH_ASTEROID_SILICATE.get()));
        // Hull plating: each grade's block, slab and stairs share its plate texture.
        ModBlocks.HULL.values().forEach(set -> {
            var texture = modLoc("block/" + set.grade().name());
            var full = models().cubeAll(set.grade().name(), texture);
            wearingCube(set.block().get(), full, texture);
            // The same with markings painted into its sides: client/render/StenciledPlateModel draws those over it.
            getVariantBuilder(set.stenciled().get()).forAllStatesExcept(state -> {
                int stage = state.getValue(com.voidreclaimer.api.blockwear.BlockWearStage.STAGE);
                return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                        .modelFile(stage == 0 ? full : models().getExistingFile(modLoc("block/" + set.grade().name() + "_wear_" + stage))).build();
            }, com.voidreclaimer.hull.MarkingBlock.FACING, com.voidreclaimer.hull.MarkingBlock.TURN, com.voidreclaimer.hull.MarkingBlock.FLIPPED);
            String slab = set.grade().slab();
            wearingSlab(set.slab().get(), models().slab(slab, texture, texture, texture), models().slabTop(slab + "_top", texture, texture, texture),
                    set.grade().name(), texture);
            simpleBlockItem(set.slab().get(), models().getExistingFile(modLoc("block/" + set.grade().slab())));
            wearingStairs(set.stairs().get(), texture);
            simpleBlockItem(set.stairs().get(), models().getExistingFile(modLoc("block/" + set.grade().stairs())));
            // The other shapes are drawn in code (client/render/ShapedPlateModel puts itself in this plain plate's place), worn ones too.
            simpleBlock(set.shaped().get(), full);
        });
        // A Carved Block: its pieces are drawn by client/render/CarvedModel; this is what a piece of a mod that is gone looks like.
        simpleBlockWithItem(ModBlocks.CARVED_BLOCK.get(), models().cubeAll("carved_block", modLoc("block/hull_plating")));
        // Cover Frames: bare as they are here; client/render/CoverFrameModel puts a cover's own model in their place.
        ModBlocks.COVER_FRAMES.values().forEach(set -> {
            var texture = modLoc("block/" + set.name());
            var full = models().cubeAll(set.name(), texture);
            wearingCube(set.block().get(), full, texture);
            simpleBlock(set.shaped().get(), full);
        });
        // Viewports and grating: see-through, drawn cut out.
        var viewport = modLoc("block/viewport");
        wearingCube(ModBlocks.VIEWPORT.get(), models().cubeAll("viewport", viewport).renderType("cutout"), viewport);
        simpleBlock(ModBlocks.VIEWPORT_SHAPED.get(), models().getExistingFile(modLoc("block/viewport")));
        // Drawn by client/render/DomeModel.
        simpleBlock(ModBlocks.DOME_GLASS.get(), models().getExistingFile(modLoc("block/viewport")));
        paneBlockWithRenderType(ModBlocks.VIEWPORT_PANE.get(), viewport, modLoc("block/viewport_pane_top"), "cutout");
        wearingPaneCracks(ModBlocks.VIEWPORT_PANE.get());
        itemModels().withExistingParent("viewport_pane", mcLoc("item/generated")).texture("layer0", viewport).renderType("cutout");
        var grating = modLoc("block/deck_grating");
        wearingCube(ModBlocks.DECK_GRATING.get(), models().cubeAll("deck_grating", grating).renderType("cutout"), grating);
        wearingSlab(ModBlocks.DECK_GRATING_SLAB.get(),
                models().slab("deck_grating_slab", grating, grating, grating).renderType("cutout"),
                models().slabTop("deck_grating_slab_top", grating, grating, grating).renderType("cutout"), "deck_grating", grating);
        simpleBlockItem(ModBlocks.DECK_GRATING_SLAB.get(), models().getExistingFile(modLoc("block/deck_grating_slab")));
        // Frames along an axis, end grain on the ends; the truss is cut out.
        wearingPillar(ModBlocks.HULL_FRAME.get(), models().cubeColumn("hull_frame", modLoc("block/hull_frame"), modLoc("block/hull_frame_end")),
                models().cubeColumnHorizontal("hull_frame_horizontal", modLoc("block/hull_frame"), modLoc("block/hull_frame_end")));
        simpleBlockItem(ModBlocks.HULL_FRAME.get(), models().getExistingFile(modLoc("block/hull_frame")));
        wearingCube(ModBlocks.HULL_TRUSS.get(), models().cubeAll("hull_truss", modLoc("block/hull_truss")).renderType("cutout"),
                modLoc("block/hull_truss"));
        trim(ModBlocks.BRASS_TRIM_STRIP.get(), "brass_trim_strip");
        trim(ModBlocks.COPPER_TRIM_STRIP.get(), "copper_trim_strip");
        // Every marking in one empty model: MarkingModel draws what the block entity says.
        simpleBlock(ModBlocks.MARKING.get(), models().getBuilder("marking").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/marking/line")).renderType("cutout"));
        itemModels().basicItem(ModBlocks.MARKING.asItem());
        railing();
        rungs();
        outside();
        // An Engine Housing: the client cuts it to what it touches (HousingModel); the whole block stands in, and is what the item shows.
        simpleBlockWithItem(ModBlocks.ENGINE_HOUSING.get(), models().cubeColumn("engine_housing", modLoc("block/engine_housing"), modLoc("block/engine_housing_end")));
        // An Engine Bell: only its mount is the block's model, the same for every place in a bell; its renderer draws the rest.
        var mount = models().getBuilder("engine_bell").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/engine_bell_mount")).texture("mount", modLoc("block/engine_bell_mount"))
                .element().from(0, 0, 0).to(16, com.voidreclaimer.hull.BellShape.MOUNT, 16)
                .allFaces((direction, face) -> {
                    face.texture("#mount").uvs(0, direction.getAxis().isHorizontal() ? 16 - com.voidreclaimer.hull.BellShape.MOUNT : 0, 16, 16);
                    if (direction != net.minecraft.core.Direction.UP) {
                        face.cullface(direction);
                    }
                }).end();
        getVariantBuilder(ModBlocks.ENGINE_BELL.get()).forAllStatesExcept(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.EngineBellBlock.FACING);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(mount)
                    .rotationX(facing == net.minecraft.core.Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360).build();
        }, com.voidreclaimer.hull.EngineBellBlock.SIZE, com.voidreclaimer.hull.EngineBellBlock.ACROSS, com.voidreclaimer.hull.EngineBellBlock.UP);
        simpleBlockItem(ModBlocks.ENGINE_BELL.get(), mount);
        // A Strapped Fuel Tank: the client draws it round (StrappedTankModel); the whole block stands in, for its break dust and how it is held.
        simpleBlockWithItem(ModBlocks.STRAPPED_FUEL_TANK.get(), cubeAll(ModBlocks.STRAPPED_FUEL_TANK.get()));
        // An Intake: one model with its mouth to the north and one to the west, and turns of those for every face and side.
        var scoop = models().getExistingFile(modLoc("block/intake"));
        var across = models().getExistingFile(modLoc("block/intake_across"));
        getVariantBuilder(ModBlocks.INTAKE.get()).forAllStates(state -> {
            var laid = com.voidreclaimer.hull.IntakeBlock.Laid.of(state);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(laid.across() ? across : scoop).rotationX(laid.x()).rotationY(laid.y()).build();
        });
        simpleBlockItem(ModBlocks.INTAKE.get(), scoop);
        // Station tubes: the client makes each piece's sides (TubeModel); a cube stands in, and gives the item its turns in the hand.
        var tube = models().cubeAll("tube_piece", modLoc("block/tube_plate"));
        ModBlocks.TUBES.values().forEach(block -> simpleBlock(block.get(), tube));
        com.voidreclaimer.registry.ModItems.TUBES.keySet().forEach(name -> itemModels().withExistingParent(name, modLoc("block/tube_piece")));
        vents();
        // Doors and hatches, cut out for the window.
        doorBlockWithRenderType(ModBlocks.HULL_DOOR.get(), modLoc("block/hull_door_bottom"), modLoc("block/hull_door_top"), "cutout");
        itemModels().basicItem(ModItems.HULL_DOOR.get());
        doorBlockWithRenderType(ModBlocks.PRESSURE_DOOR.get(), modLoc("block/pressure_door_bottom"), modLoc("block/pressure_door_top"), "cutout");
        itemModels().basicItem(ModItems.PRESSURE_DOOR.get());
        // The hatch: one 3 px panel, turned to lie on whichever face it is against, its side when closed and its hinge when open.
        var hatch = models().getBuilder("hull_hatch").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/hull_hatch")).texture("panel", modLoc("block/hull_hatch")).texture("edge", modLoc("block/hull_plating"))
                .element().from(0, 0, 0).to(16, 3, 16)
                .allFaces((direction, face) -> {
                    face.texture(direction.getAxis() == net.minecraft.core.Direction.Axis.Y ? "#panel" : "#edge");
                    if (direction.getAxis().isHorizontal()) {
                        face.uvs(0, 13, 16, 16);
                    }
                })
                .end();
        getVariantBuilder(ModBlocks.HULL_HATCH.get()).forAllStates(state -> {
            net.minecraft.core.Direction face = com.voidreclaimer.hull.HullHatchBlock.panelFace(state);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(hatch)
                    .rotationX(face == net.minecraft.core.Direction.DOWN ? 0 : face == net.minecraft.core.Direction.UP ? 180 : 90)
                    .rotationY(face.getAxis().isHorizontal() ? (int) face.toYRot() : 0).build();
        });
        simpleBlockItem(ModBlocks.HULL_HATCH.get(), hatch);
        // The sliding hatch's panel, across the middle; every state shows it. Its renderer slides it, and a shut, still door is in the chunk
        // mesh (SlidingHatchModel), lit as the renderer lights it (no ambient occlusion, no shading by face) and cut out as it draws, so the
        // two look the same; its edges cull against the next panel of its door (SlidingHatchBlock.skipRendering).
        var sliding = models().getBuilder("sliding_hatch").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/sliding_hatch")).texture("panel", modLoc("block/sliding_hatch")).texture("edge", modLoc("block/hull_plating"))
                .ao(false).renderType("cutout")
                .element().from(0, 0, 6).to(16, 16, 10).shade(false)
                .allFaces((direction, face) -> {
                    face.texture(direction.getAxis() == net.minecraft.core.Direction.Axis.Z ? "#panel" : "#edge");
                    if (direction.getAxis() != net.minecraft.core.Direction.Axis.Z) {
                        face.uvs(direction.getAxis() == net.minecraft.core.Direction.Axis.X ? 6 : 0, 6, direction.getAxis() == net.minecraft.core.Direction.Axis.X ? 10 : 16, 10);
                        face.cullface(direction);
                    }
                })
                .end();
        getVariantBuilder(ModBlocks.SLIDING_HATCH.get()).forAllStates(state -> {
            var axis = state.getValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(sliding)
                    .rotationX(axis == net.minecraft.core.Direction.Axis.Y ? 90 : 0).rotationY(axis == net.minecraft.core.Direction.Axis.X ? 90 : 0).build();
        });
        simpleBlockItem(ModBlocks.SLIDING_HATCH.get(), sliding);
        // The blast door: ten texels thick, its two ribs a texel prouder than the rest, drawn as the sliding hatch is.
        var blast = models().getBuilder("blast_door").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/blast_door")).texture("panel", modLoc("block/blast_door")).texture("edge", modLoc("block/hull_plating"))
                .ao(false).renderType("cutout");
        for (int[] part : new int[][] {{0, 16, 4}, {10, 15, 3}, {1, 6, 3}}) {
            int bottom = part[0];
            int top = part[1];
            int from = part[2];
            blast.element().from(0, bottom, from).to(16, top, 16 - from).shade(false).allFaces((direction, face) -> {
                boolean flat = direction.getAxis() == net.minecraft.core.Direction.Axis.Z;
                face.texture(flat ? "#panel" : "#edge");
                if (flat) {
                    face.uvs(0, 16 - top, 16, 16 - bottom);
                } else if (direction.getAxis() == net.minecraft.core.Direction.Axis.X) {
                    face.uvs(from, 16 - top, 16 - from, 16 - bottom).cullface(direction);
                } else {
                    face.uvs(0, from, 16, 16 - from);
                    if (from == 4) {
                        face.cullface(direction);
                    }
                }
            }).end();
        }
        getVariantBuilder(ModBlocks.BLAST_DOOR.get()).forAllStates(state -> {
            var axis = state.getValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(blast)
                    .rotationX(axis == net.minecraft.core.Direction.Axis.Y ? 90 : 0).rotationY(axis == net.minecraft.core.Direction.Axis.X ? 90 : 0).build();
        });
        simpleBlockItem(ModBlocks.BLAST_DOOR.get(), blast);
        hangarDoor();
        // The airlock's panel: one model a lamp, upright and across.
        getVariantBuilder(ModBlocks.AIRLOCK_PANEL.get()).forAllStatesExcept(state -> {
            var look = state.getValue(com.voidreclaimer.hull.AirlockPanelBlock.LOOK);
            var facing = state.getValue(com.voidreclaimer.hull.FacePieceBlock.FACING);
            String model = "block/airlock_panel" + (look == com.voidreclaimer.hull.AirlockCycle.Look.OFF ? "" : "_" + look.getSerializedName())
                    + (state.getValue(com.voidreclaimer.hull.FacePieceBlock.ACROSS) ? "_across" : "");
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(models().getExistingFile(modLoc(model)))
                    .rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        }, com.voidreclaimer.hull.AirlockPanelBlock.POWERED);
        simpleBlockItem(ModBlocks.AIRLOCK_PANEL.get(), models().getExistingFile(modLoc("block/airlock_panel_ready")));
        // The link: which way it goes and whether it carries a signal, upright and across.
        getVariantBuilder(ModBlocks.HULL_LINK.get()).forAllStates(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.FacePieceBlock.FACING);
            String model = "block/hull_link" + (state.getValue(com.voidreclaimer.hull.HullLinkBlock.RECEIVER) ? "_in" : "")
                    + (state.getValue(com.voidreclaimer.hull.HullLinkBlock.POWERED) ? "_on" : "") + (state.getValue(com.voidreclaimer.hull.FacePieceBlock.ACROSS) ? "_across" : "");
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(models().getExistingFile(modLoc(model)))
                    .rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        });
        simpleBlockItem(ModBlocks.HULL_LINK.get(), models().getExistingFile(modLoc("block/hull_link_on")));
        // The iris: its block entity draws the blades; the model is for the item, the particles and the block's own breaking.
        var iris = models().getBuilder("iris_hatch").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/iris_hatch")).texture("panel", modLoc("block/iris_hatch")).texture("edge", modLoc("block/hull_plating"))
                .element().from(0, 0, 6).to(16, 16, 10)
                .allFaces((direction, face) -> {
                    face.texture(direction.getAxis() == net.minecraft.core.Direction.Axis.Z ? "#panel" : "#edge");
                    if (direction.getAxis() != net.minecraft.core.Direction.Axis.Z) {
                        face.uvs(direction.getAxis() == net.minecraft.core.Direction.Axis.X ? 6 : 0, 6, direction.getAxis() == net.minecraft.core.Direction.Axis.X ? 10 : 16, 10);
                    }
                })
                .end();
        getVariantBuilder(ModBlocks.IRIS_HATCH.get()).forAllStates(state -> {
            var axis = state.getValue(com.voidreclaimer.hull.IrisHatchBlock.AXIS);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(iris)
                    .rotationX(axis == net.minecraft.core.Direction.Axis.Y ? 90 : 0).rotationY(axis == net.minecraft.core.Direction.Axis.X ? 90 : 0).build();
        });
        simpleBlockItem(ModBlocks.IRIS_HATCH.get(), iris);
        // Ship lights: dark and lit models; the strip is a 2 px panel, turned to face away from what holds it. The lit face carries tint index 0,
        // which a dye colours (VoidReclaimerClient, LightTint), so one model serves every dye and the variants leave the colour out.
        var lamp = lightCube("hull_lamp", modLoc("block/hull_lamp"));
        var lampOn = lightCube("hull_lamp_on", modLoc("block/hull_lamp_on"));
        getVariantBuilder(ModBlocks.HULL_LAMP.get()).forAllStatesExcept(state -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT) ? lampOn : lamp).build(), com.voidreclaimer.hull.ShipLightBlock.COLOR);
        simpleBlockItem(ModBlocks.HULL_LAMP.get(), lamp);
        // In a shape: the client makes the model from the shape (ShapedPlateModel); the whole block's stands in, for the particles and a missing client.
        simpleBlock(ModBlocks.HULL_LAMP_SHAPED.get(), lamp);
        var strip = lightStrip("light_strip", modLoc("block/light_strip"));
        var stripOn = lightStrip("light_strip_on", modLoc("block/light_strip_on"));
        getVariantBuilder(ModBlocks.LIGHT_STRIP.get()).forAllStatesExcept(state -> {
            net.minecraft.core.Direction facing = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                    .modelFile(state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT) ? stripOn : strip)
                    .rotationX(facing == net.minecraft.core.Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : (((int) facing.toYRot()) + 180) % 360).build();
        }, com.voidreclaimer.hull.ShipLightBlock.COLOR);
        simpleBlockItem(ModBlocks.LIGHT_STRIP.get(), strip);
        // The Nav Light: a dome on a small foot. Lit, its lens shines by itself; flashing, the lens's texture does the flashing.
        var nav = navLight("nav_light", "nav_light", false);
        var navOn = navLight("nav_light_on", "nav_light_on", true);
        var navFlash = navLight("nav_light_flash", "nav_light_flash", true);
        getVariantBuilder(ModBlocks.NAV_LIGHT.get()).forAllStatesExcept(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.LightStripBlock.FACING);
            var model = !state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT) ? nav : state.getValue(com.voidreclaimer.hull.NavLightBlock.FLASHING) ? navFlash : navOn;
            return ConfiguredModel.builder().modelFile(model).rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        }, com.voidreclaimer.hull.ShipLightBlock.COLOR, com.voidreclaimer.hull.ShipLightBlock.POWERED);
        simpleBlockItem(ModBlocks.NAV_LIGHT.get(), navOn);
        // The Alarm Light: a taller glass on the same foot, under two iron hoops; the beam goes round in the lit glass's texture.
        var alarm = alarmLight("alarm_light", false);
        var alarmOn = alarmLight("alarm_light_on", true);
        getVariantBuilder(ModBlocks.ALARM_LIGHT.get()).forAllStatesExcept(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.LightStripBlock.FACING);
            return ConfiguredModel.builder().modelFile(state.getValue(com.voidreclaimer.hull.ShipLightBlock.LIT) ? alarmOn : alarm)
                    .rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        }, com.voidreclaimer.hull.ShipLightBlock.COLOR, com.voidreclaimer.hull.ShipLightBlock.POWERED);
        simpleBlockItem(ModBlocks.ALARM_LIGHT.get(), alarmOn);
        // An Air Vent: one square model, laid on any face, whatever it is set to do.
        getVariantBuilder(ModBlocks.AIR_VENT.get()).forAllStatesExcept(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.air.AirVentBlock.FACING);
            return ConfiguredModel.builder().modelFile(models().getExistingFile(modLoc("block/air_vent"))).rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        }, com.voidreclaimer.hull.air.AirVentBlock.MODE);
        simpleBlockItem(ModBlocks.AIR_VENT.get(), models().getExistingFile(modLoc("block/air_vent")));
        // The Alarm Light's panel: one model for quiet and one for sounding, upright and across.
        getVariantBuilder(ModBlocks.ALARM_PANEL.get()).forAllStates(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.FacePieceBlock.FACING);
            String model = "block/alarm_panel" + (state.getValue(com.voidreclaimer.hull.AlarmPanelBlock.SOUNDING) ? "_on" : "")
                    + (state.getValue(com.voidreclaimer.hull.FacePieceBlock.ACROSS) ? "_across" : "");
            return ConfiguredModel.builder().modelFile(models().getExistingFile(modLoc(model))).rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        });
        simpleBlockItem(ModBlocks.ALARM_PANEL.get(), models().getExistingFile(modLoc("block/alarm_panel")));
        // The Hull Camera: a small box on the face it was placed on, its lens on the face away from it, turned as the strip is.
        var camera = hullCamera();
        getVariantBuilder(ModBlocks.HULL_CAMERA.get()).forAllStates(state -> {
            net.minecraft.core.Direction facing = state.getValue(com.voidreclaimer.shipcam.HullCameraBlock.FACING);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(camera)
                    .rotationX(facing == net.minecraft.core.Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : (((int) facing.toYRot()) + 180) % 360).build();
        });
        simpleBlockItem(ModBlocks.HULL_CAMERA.get(), camera);
        // The Video Screen: a cube in hull plate, its dark screen on the face toward the viewer; joined screens draw one picture over
        // their faces (client/render/VideoScreenRenderer).
        var screen = models().orientable("video_screen", modLoc("block/hull_plating"), modLoc("block/video_screen"), modLoc("block/hull_plating"));
        // A wall's picture faces FACING (the model's front is north); a floor's or a ceiling's faces up or down, its up edge (the
        // front's top) turned to FACING (cam-screen-six-faces).
        hung(ModBlocks.VIDEO_SCREEN.get(), state -> screen);
        simpleBlockItem(ModBlocks.VIDEO_SCREEN.get(), screen);
        // The Wall Screen: the same face on a panel two thick, its back to what is behind it.
        var thinScreen = models().getBuilder("wall_screen").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", modLoc("block/hull_plating"))
                .texture("side", modLoc("block/hull_plating")).texture("front", modLoc("block/video_screen"))
                .element().from(0, 0, 14).to(16, 16, 16).allFaces((side, face) -> face.texture(side == net.minecraft.core.Direction.NORTH ? "#front" : "#side")).end();
        hung(ModBlocks.WALL_SCREEN.get(), state -> thinScreen);
        // In a slot the panel itself is black on black: a small picture of one, as the other panes have.
        itemModels().withExistingParent("wall_screen", mcLoc("item/generated")).texture("layer0", modLoc("item/wall_screen"));
        // The state's model is drawn by the renderer alone (FloatingClutterRenderer), where the thing has drifted.
        getVariantBuilder(ModBlocks.FLOATING_CLUTTER.get()).forAllStates(state -> ConfiguredModel.builder().modelFile(models().getExistingFile(
                modLoc("block/floating_clutter_" + state.getValue(com.voidreclaimer.hull.FloatingClutterBlock.LOOK).getSerializedName()))).build());
        // The mug lies low and small in its block: drawn up to fill a slot.
        itemModels().withExistingParent("floating_clutter", modLoc("block/floating_clutter_mug")).transforms()
                .transform(net.minecraft.world.item.ItemDisplayContext.GUI).rotation(30, 225, 0).translation(1, 9.5f, 0).scale(1.9f).end().end();
        horizontalBlock(ModBlocks.PLANT_TRAY.get(), state -> models().getExistingFile(modLoc("block/plant_tray_" + state.getValue(com.voidreclaimer.hull.PlantTrayBlock.PLANTS).getSerializedName())));
        simpleBlockItem(ModBlocks.PLANT_TRAY.get(), models().getExistingFile(modLoc("block/plant_tray_greens")));
        horizontalBlock(ModBlocks.SUIT_RACK.get(), state -> models().getExistingFile(modLoc(state.getValue(com.voidreclaimer.hull.SuitRackBlock.HALF)
                == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? "block/suit_rack_upper" : "block/suit_rack")));
        simpleBlockItem(ModBlocks.SUIT_RACK.get(), models().getExistingFile(modLoc("block/suit_rack_whole")));
        // The Posters: one thin sheet, printed eight ways, its back and its edges plain paper.
        java.util.Map<com.voidreclaimer.hull.PosterBlock.Picture, net.neoforged.neoforge.client.model.generators.ModelFile> prints = new java.util.EnumMap<>(com.voidreclaimer.hull.PosterBlock.Picture.class);
        for (var picture : com.voidreclaimer.hull.PosterBlock.Picture.values()) {
            String print = "poster_" + picture.getSerializedName();
            prints.put(picture, models().getBuilder(print).parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", modLoc("block/poster_back"))
                    .texture("back", modLoc("block/poster_back")).texture("front", modLoc("block/" + print))
                    .element().from(2, 0, 15.5f).to(14, 16, 16).allFaces((side, face) -> face.texture(side == net.minecraft.core.Direction.NORTH ? "#front" : "#back")).end());
        }
        hung(ModBlocks.POSTER.get(), state -> prints.get(state.getValue(com.voidreclaimer.hull.PosterBlock.PICTURE)));
        itemModels().withExistingParent("poster", mcLoc("item/generated")).texture("layer0", modLoc("block/poster_gap"));
        simpleBlockWithItem(ModBlocks.RICH_ASTEROID_ICE.get(), cubeAll(ModBlocks.RICH_ASTEROID_ICE.get()));
        simpleBlockWithItem(ModBlocks.RICH_ASTEROID_CARBON.get(), cubeAll(ModBlocks.RICH_ASTEROID_CARBON.get()));
        simpleBlockWithItem(ModBlocks.RICH_ASTEROID_METALLIC.get(), cubeAll(ModBlocks.RICH_ASTEROID_METALLIC.get()));
        simpleBlockWithItem(ModBlocks.DENSE_CORE.get(), cubeAll(ModBlocks.DENSE_CORE.get()));
        // A poured pool of dust takes water's model, only its particle: the fluid renderer draws it.
        simpleBlock(ModBlocks.DUST_POOL.get(), models().getExistingFile(mcLoc("block/water")));
    }

    /** A ship light's cube: what {@code cubeAll} makes, with tint index 0 on every face for a dye to colour. */
    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder lightCube(String name, net.minecraft.resources.ResourceLocation texture) {
        return models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", texture).texture("all", texture)
                .element().from(0, 0, 0).to(16, 16, 16)
                .allFaces((direction, builder) -> builder.texture("#all").cullface(direction).tintindex(0))
                .end();
    }

    /** A light strip's model: a panel 2 px thick on the floor, its face up (tint index 0, for a dye), its edges in hull plate. */
    /** The Hull Camera's model, looking up: a 6 x 6 x 6 px box on the floor, the lens on its top, plating round it. */
    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder hullCamera() {
        var lens = modLoc("block/hull_camera");
        var edge = modLoc("block/hull_plating");
        return models().getBuilder("hull_camera").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", edge).texture("lens", lens).texture("edge", edge)
                .element().from(5, 0, 5).to(11, 6, 11)
                .allFaces((direction, builder) -> {
                    builder.texture(direction == net.minecraft.core.Direction.UP ? "#lens" : "#edge");
                    if (direction == net.minecraft.core.Direction.UP) {
                        builder.uvs(5, 5, 11, 11);
                    } else if (direction == net.minecraft.core.Direction.DOWN) {
                        builder.uvs(5, 5, 11, 11).cullface(net.minecraft.core.Direction.DOWN);
                    } else {
                        builder.uvs(5, 10, 11, 16);
                    }
                })
                .end();
    }

    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder lightStrip(String name, net.minecraft.resources.ResourceLocation face) {
        var edge = modLoc("block/hull_plating");
        return models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", face).texture("face", face).texture("edge", edge)
                .element().from(0, 0, 0).to(16, 2, 16)
                .allFaces((direction, builder) -> {
                    builder.texture(direction == net.minecraft.core.Direction.UP ? "#face" : "#edge");
                    if (direction == net.minecraft.core.Direction.UP) {
                        builder.tintindex(0);
                    }
                    if (direction == net.minecraft.core.Direction.DOWN) {
                        builder.cullface(net.minecraft.core.Direction.DOWN);
                    } else if (direction.getAxis().isHorizontal()) {
                        builder.uvs(0, 14, 16, 16).cullface(direction);
                    }
                })
                .end();
    }

    /** A Nav Light: an andesite foot, a brass collar and two steps of glass that carry tint index 0. */
    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder navLight(String name, String lens, boolean lit) {
        var foot = modLoc("block/nav_light_foot");
        var model = models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", foot).texture("foot", foot).texture("lens", modLoc("block/" + lens));
        model.element().from(4, 0, 4).to(12, 1, 12).allFaces((side, face) -> face.texture("#foot")).end();
        model.element().from(5, 1, 5).to(11, 2, 11).allFaces((side, face) -> face.texture("#foot").uvs(0, 0, 6, side.getAxis().isVertical() ? 6 : 1)).end();
        for (float[] step : new float[][] {{5.5f, 2, 4}, {6.5f, 4, 5}}) {
            float in = step[0];
            var dome = model.element().from(in, step[1], in).to(16 - in, step[2], 16 - in).allFaces((side, face) -> {
                face.texture("#lens").tintindex(0);
                if (side.getAxis().isHorizontal()) {
                    face.uvs(in, 14 - step[2], 16 - in, 14 - step[1]);
                }
                if (lit) {
                    face.emissivity(15, 15);
                }
            });
            (lit ? dome.shade(false) : dome).end();
        }
        return model;
    }

    /** An Alarm Light: a Nav Light's foot and a tall glass that carries tint index 0, under two iron hoops. */
    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder alarmLight(String name, boolean lit) {
        var foot = modLoc("block/nav_light_foot");
        var model = models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", foot).texture("foot", foot).texture("lens", modLoc("block/" + name));
        model.element().from(4, 0, 4).to(12, 1, 12).allFaces((side, face) -> face.texture("#foot")).end();
        model.element().from(5, 1, 5).to(11, 2, 11).allFaces((side, face) -> face.texture("#foot").uvs(0, 0, 6, side.getAxis().isVertical() ? 6 : 1)).end();
        var glass = model.element().from(5.5f, 2, 5.5f).to(10.5f, 7, 10.5f);
        for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            // Each side shows its own strip of the sheet, so the beam comes round to it a quarter later than to the one before.
            int strip = side.get2DDataValue() * 4;
            var face = glass.face(side).texture("#lens").tintindex(0).uvs(strip, 0, strip + 4, 16);
            if (lit) {
                face.emissivity(15, 15);
            }
        }
        // Its end is what you see of one on a wall from in front: the beam sweeps across it once a round.
        var end = glass.face(net.minecraft.core.Direction.UP).texture("#lens").tintindex(0).uvs(0, 0, 4, 5);
        if (lit) {
            end.emissivity(15, 15);
        }
        (lit ? glass.shade(false) : glass).end();
        // Two iron hoops guard it, one a little under the other.
        for (boolean along : new boolean[] {true, false}) {
            float top = along ? 7.5f : 7.25f;
            hoop(model, along, 5, 2, 11, 7, top);
        }
        return model;
    }

    /** An iron hoop over a glass, a pixel wide: its two legs from {@code foot} up to {@code under}, and the bar across them to {@code top}. */
    private static void hoop(net.neoforged.neoforge.client.model.generators.BlockModelBuilder model, boolean alongX, float from, float foot, float to, float under, float top) {
        for (float leg : new float[] {from, to - 0.5f}) {
            model.element().from(alongX ? leg : 7.5f, foot, alongX ? 7.5f : leg).to(alongX ? leg + 0.5f : 8.5f, under, alongX ? 8.5f : leg + 0.5f)
                    .allFaces((side, face) -> face.texture("#foot").uvs(12, 6, 13, 11)).end();
        }
        model.element().from(alongX ? from : 7.5f, under, alongX ? 7.5f : from).to(alongX ? to : 8.5f, top, alongX ? 8.5f : to)
                .allFaces((side, face) -> face.texture("#foot").uvs(8, 13, 14, 14)).end();
    }

    /**
     * The wired conduit: a post in the middle and an arm toward each side the block says it joins (the north arm turned to every side).
     * The item is the post with an arm either side.
     */
    private void wiredConduit() {
        connectingPost(ModBlocks.WIRED_CONDUIT.get(), "wired_conduit", com.voidreclaimer.hull.WiredConduitBlock::side);
    }

    /** The Storage Link Cable: the same post and arms as the conduit, in its own texture. */
    private void storageLinkCable() {
        connectingPost(ModBlocks.STORAGE_LINK_CABLE.get(), "storage_link_cable", com.voidreclaimer.fabricator.StorageLinkCableBlock::side);
    }

    /** The Storage Label: a plate 14 pixels wide and 2 thick, turned to face away from its container, in one texture plain and one for overflow. */
    private void storageLabel() {
        var plain = labelPlate("storage_label");
        var overflow = labelPlate("storage_label_overflow");
        getVariantBuilder(ModBlocks.STORAGE_LABEL.get()).forAllStatesExcept(state -> {
            net.minecraft.core.Direction facing = state.getValue(com.voidreclaimer.fabricator.StorageLabelBlock.FACING);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                    .modelFile(state.getValue(com.voidreclaimer.fabricator.StorageLabelBlock.OVERFLOW) ? overflow : plain)
                    .rotationX(facing == net.minecraft.core.Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : (((int) facing.toYRot()) + 180) % 360).build();
        }, com.voidreclaimer.fabricator.StorageLabelBlock.WATERLOGGED);
        simpleBlockItem(ModBlocks.STORAGE_LABEL.get(), plain);
    }

    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder labelPlate(String name) {
        var face = modLoc("block/" + name);
        return models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", face).texture("face", face)
                .element().from(1, 0, 1).to(15, 2, 15)
                .allFaces((direction, builder) -> {
                    builder.texture("#face");
                    if (direction == net.minecraft.core.Direction.DOWN) {
                        builder.cullface(net.minecraft.core.Direction.DOWN);
                    } else if (direction.getAxis().isHorizontal()) {
                        builder.uvs(1, 13, 15, 15);
                    }
                })
                .end();
    }

    /**
     * A post with an arm toward each side the block says it joins ({@code side} gives the property of each): its models and texture are
     * named {@code name}, so the conduit's files are the ones it always wrote.
     */
    private void connectingPost(net.minecraft.world.level.block.Block block, String name,
                                java.util.function.Function<net.minecraft.core.Direction, net.minecraft.world.level.block.state.properties.BooleanProperty> sideProperty) {
        var texture = modLoc("block/" + name);
        var core = conduitModel(name + "_core", texture, new int[] {5, 5, 5, 11, 11, 11});
        var arm = conduitModel(name + "_arm", texture, new int[] {5, 5, 0, 11, 11, 5});
        var builder = getMultipartBuilder(block);
        builder.part().modelFile(core).addModel().end();
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            // A model that points north, turned as the dispenser's blockstate turns it.
            int x = side == net.minecraft.core.Direction.UP ? 270 : side == net.minecraft.core.Direction.DOWN ? 90 : 0;
            int y = switch (side) {
                case EAST -> 90;
                case SOUTH -> 180;
                case WEST -> 270;
                default -> 0;
            };
            builder.part().modelFile(arm).rotationX(x).rotationY(y).addModel().condition(sideProperty.apply(side), true).end();
        }
        simpleBlockItem(block, conduitModel(name + "_item", texture,
                new int[] {5, 5, 5, 11, 11, 11}, new int[] {5, 5, 0, 11, 11, 5}, new int[] {5, 5, 11, 11, 11, 16}));
    }

    /** A model of boxes ({@code from x, y, z, to x, y, z}) all in one texture. */
    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder conduitModel(String name, net.minecraft.resources.ResourceLocation texture, int[]... boxes) {
        var model = models().getBuilder(name).parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", texture).texture("all", texture);
        for (int[] box : boxes) {
            model.element().from(box[0], box[1], box[2]).to(box[3], box[4], box[5]).allFaces((direction, face) -> face.texture("#all")).end();
        }
        return model;
    }

    /** The portal pane: a thin translucent plate, one model per width axis. */
    private void portal() {
        var acrossX = pane("atmospheric_portal_x", 6, 10, true);
        var acrossZ = pane("atmospheric_portal_z", 6, 10, false);
        getVariantBuilder(ModBlocks.ATMOSPHERIC_PORTAL.get())
                .partialState().with(com.voidreclaimer.earth.AtmosphericPortalBlock.AXIS, net.minecraft.core.Direction.Axis.X)
                .modelForState().modelFile(acrossX).addModel()
                .partialState().with(com.voidreclaimer.earth.AtmosphericPortalBlock.AXIS, net.minecraft.core.Direction.Axis.Z)
                .modelForState().modelFile(acrossZ).addModel();
    }

    private net.neoforged.neoforge.client.model.generators.BlockModelBuilder pane(String name, int from, int to, boolean faceNorthSouth) {
        var texture = modLoc("block/atmospheric_portal");
        var model = models().getBuilder(name).texture("portal", texture).texture("particle", texture).renderType("translucent");
        var element = model.element();
        if (faceNorthSouth) {
            element.from(0, 0, from).to(16, 16, to)
                    .face(net.minecraft.core.Direction.NORTH).texture("#portal").end()
                    .face(net.minecraft.core.Direction.SOUTH).texture("#portal").end();
        } else {
            element.from(from, 0, 0).to(to, 16, 16)
                    .face(net.minecraft.core.Direction.EAST).texture("#portal").end()
                    .face(net.minecraft.core.Direction.WEST).texture("#portal").end();
        }
        element.end();
        return model;
    }

    /** A kinetic machine: a column model turned to its shaft axis. */
    private void machine(net.minecraft.world.level.block.Block block, String name) {
        var model = models().cubeColumn(name, modLoc("block/" + name + "_side"), modLoc("block/" + name + "_end"));
        getVariantBuilder(block)
                .partialState().with(com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock.AXIS, net.minecraft.core.Direction.Axis.Y)
                .modelForState().modelFile(model).addModel()
                .partialState().with(com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock.AXIS, net.minecraft.core.Direction.Axis.X)
                .modelForState().modelFile(model).rotationX(90).rotationY(90).addModel()
                .partialState().with(com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock.AXIS, net.minecraft.core.Direction.Axis.Z)
                .modelForState().modelFile(model).rotationX(90).addModel();
        simpleBlockItem(block, model);
    }

    /**
     * A block of the model kit that comes as several files: its body and the parts a renderer may turn one day ({@code ID_part.json}), baked as one
     * model, {@code ID_whole}. Nothing turns them yet. The body's picture in a slot and its break dust are the whole's too.
     */
    private net.neoforged.neoforge.client.model.generators.ModelFile kitWhole(String name, String... parts) {
        var body = models().getExistingFile(modLoc("block/" + name));
        if (parts.length == 0) {
            return body;
        }
        var whole = models().getBuilder(name + "_whole").parent(body)
                .customLoader(net.neoforged.neoforge.client.model.generators.loaders.CompositeModelBuilder::begin)
                .child("body", models().nested().parent(body));
        for (String part : parts) {
            whole.child(part, models().nested().parent(models().getExistingFile(modLoc("block/" + name + "_" + part))));
        }
        return whole.end();
    }

    /**
     * A kinetic machine of the model kit. {@code lying} is drawn with its shaft north to south and its top up; {@code upright} is its twin for a
     * shaft that stands, or null for a machine that has none and is tipped over instead. The item is the lying one.
     */
    private void kineticModel(net.minecraft.world.level.block.Block block, net.neoforged.neoforge.client.model.generators.ModelFile lying,
            @org.jetbrains.annotations.Nullable net.neoforged.neoforge.client.model.generators.ModelFile upright) {
        getVariantBuilder(block).forAllStates(state -> switch (state.getValue(com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock.AXIS)) {
            case X -> ConfiguredModel.builder().modelFile(lying).rotationY(90).build();
            case Y -> upright == null ? ConfiguredModel.builder().modelFile(lying).rotationX(90).build() : ConfiguredModel.builder().modelFile(upright).build();
            case Z -> ConfiguredModel.builder().modelFile(lying).build();
        });
        simpleBlockItem(block, lying);
    }

    /** A trim's six strips, each a model of its own lying on a floor, turned with the face it is on; their ends share the texture's own places. */
    private void trim(com.voidreclaimer.hull.TrimBlock block, String name) {
        var texture = modLoc("block/" + name);
        var parts = getMultipartBuilder(block);
        for (com.voidreclaimer.hull.TrimLine line : com.voidreclaimer.hull.TrimLine.values()) {
            int[] box = line.box();
            var model = models().getBuilder(name + "_" + line.property().getName()).parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", texture).texture("trim", texture)
                    .element().from(box[0], 0, box[1]).to(box[2], 1, box[3])
                    .allFaces((side, face) -> {
                        face.texture("#trim");
                        if (side == net.minecraft.core.Direction.DOWN) {
                            face.cullface(side);
                        }
                    })
                    .end();
            for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
                parts.part().modelFile(model).rotationX(facing == net.minecraft.core.Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0)
                        .rotationY(facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360).addModel()
                        .condition(com.voidreclaimer.hull.TrimBlock.FACING, facing).condition(line.property(), true).end();
            }
        }
        itemModels().basicItem(block.asItem());
    }

    /** The Deck Railing: for each line a brass top rail with the trim's own rivets, a lower rail and two posts, eight texels apart along a run of them. */
    private void railing() {
        var steel = modLoc("block/deck_railing");
        var parts = getMultipartBuilder(ModBlocks.DECK_RAILING.get());
        for (com.voidreclaimer.hull.TrimLine line : com.voidreclaimer.hull.TrimLine.values()) {
            int[] box = line.box();
            boolean east = box[2] - box[0] == 16;
            var model = models().getBuilder("deck_railing_" + line.property().getName()).parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", steel).texture("steel", steel).texture("rail", modLoc("block/brass_trim_strip"));
            model.element().from(box[0], 14, box[1]).to(box[2], 16, box[3]).allFaces((side, face) -> face.texture("#rail")).end();
            model.element().from(east ? 0 : box[0] + 0.5f, 7, east ? box[1] + 0.5f : 0).to(east ? 16 : box[2] - 0.5f, 8, east ? box[3] - 0.5f : 16)
                    .allFaces((side, face) -> face.texture("#steel")).end();
            for (int post : new int[] {3, 11}) {
                model.element().from(east ? post : box[0], 0, east ? box[1] : post).to(east ? post + 2 : box[2], 14, east ? box[3] : post + 2).allFaces((side, face) -> {
                    if (side != net.minecraft.core.Direction.UP) {
                        face.texture("#steel");
                    }
                    if (side == net.minecraft.core.Direction.DOWN) {
                        face.cullface(side);
                    }
                }).end();
            }
            onEveryFace(facing -> parts.part().modelFile(model).rotationX(tippedX(facing)).rotationY(tippedY(facing)).addModel()
                    .condition(com.voidreclaimer.hull.TrimBlock.FACING, facing).condition(line.property(), true).end());
        }
        itemModels().withExistingParent("deck_railing", modLoc("block/deck_railing_across"));
    }

    private static void onEveryFace(java.util.function.Consumer<net.minecraft.core.Direction> each) {
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
            each.accept(facing);
        }
    }

    /** How a model lying on a floor is turned to lie on the face that looks {@code facing} (hull/OnFace has the same turns for shapes and clicks). */
    private static int tippedX(net.minecraft.core.Direction facing) {
        return facing == net.minecraft.core.Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0;
    }

    private static int tippedY(net.minecraft.core.Direction facing) {
        return facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360;
    }

    /**
     * A piece for any face with an up and a down: {@code upright} lies on a floor with its lines from north to south, {@code across} is the same
     * from east to west (a block state can't turn a model on the face of a wall).
     */
    private void facePiece(com.voidreclaimer.hull.FacePieceBlock block, net.neoforged.neoforge.client.model.generators.ModelFile upright,
            net.neoforged.neoforge.client.model.generators.ModelFile across) {
        getVariantBuilder(block).forAllStates(state -> {
            var facing = state.getValue(com.voidreclaimer.hull.FacePieceBlock.FACING);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                    .modelFile(state.getValue(com.voidreclaimer.hull.FacePieceBlock.ACROSS) ? across : upright).rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
        });
    }

    /** Hull Rungs: four bars to a block on two feet each, evenly up a run of them. */
    private void rungs() {
        var steel = modLoc("block/hull_rungs");
        var models = new net.neoforged.neoforge.client.model.generators.ModelFile[2];
        for (boolean across : new boolean[] {false, true}) {
            var model = models().getBuilder(across ? "hull_rungs_across" : "hull_rungs").parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", steel).texture("steel", steel);
            for (int rung = 0; rung < 4; rung++) {
                int at = 1 + 4 * rung;
                box(model, across, 3, 2, at, 13, 3, at + 1);
                box(model, across, 3, 0, at, 4, 2, at + 1);
                box(model, across, 12, 0, at, 13, 2, at + 1);
            }
            models[across ? 1 : 0] = model;
        }
        facePiece(ModBlocks.HULL_RUNGS.get(), models[0], models[1]);
        itemModels().withExistingParent("hull_rungs", modLoc("block/hull_rungs"));
    }

    /** The outside pieces, drawn by the model kit: the mast, the leg and the strut with an end of their own, the radiator both ways, the porthole along its axis; and the rooms' pieces, that look one way. */
    private void outside() {
        for (var piece : java.util.List.of(ModBlocks.ANTENNA_MAST, ModBlocks.LANDING_LEG, ModBlocks.DOCK_STRUT)) {
            String name = piece.getId().getPath();
            var length = models().getExistingFile(modLoc("block/" + name));
            var end = models().getExistingFile(modLoc("block/" + name + "_end"));
            getVariantBuilder(piece.get()).forAllStates(state -> {
                var facing = state.getValue(com.voidreclaimer.hull.ColumnPieceBlock.FACING);
                return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(state.getValue(com.voidreclaimer.hull.ColumnPieceBlock.END) ? end : length)
                        .rotationX(tippedX(facing)).rotationY(tippedY(facing)).build();
            });
            simpleBlockItem(piece.get(), end);
        }
        var radiator = models().getExistingFile(modLoc("block/radiator_panel"));
        facePiece(ModBlocks.RADIATOR_PANEL.get(), radiator, models().getExistingFile(modLoc("block/radiator_panel_across")));
        simpleBlockItem(ModBlocks.RADIATOR_PANEL.get(), radiator);
        for (var piece : java.util.List.of(ModBlocks.GRAB_RAIL, ModBlocks.CABLE_TRAY, ModBlocks.ANTENNA_DISH, ModBlocks.CONTAINER_LATCH, ModBlocks.CARGO_NET, ModBlocks.TOOL_RACK, ModBlocks.PARTS_SHELF, ModBlocks.CABLE_REEL, ModBlocks.MEDICINE_CABINET)) {
            var upright = models().getExistingFile(modLoc("block/" + piece.getId().getPath()));
            facePiece(piece.get(), upright, models().getExistingFile(modLoc("block/" + piece.getId().getPath() + "_across")));
            simpleBlockItem(piece.get(), upright);
        }
        var porthole = models().getExistingFile(modLoc("block/porthole"));
        getVariantBuilder(ModBlocks.PORTHOLE.get()).forAllStates(state -> {
            var axis = state.getValue(com.voidreclaimer.hull.PortholeBlock.AXIS);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(porthole).rotationX(axis == net.minecraft.core.Direction.Axis.Y ? 90 : 0)
                    .rotationY(axis == net.minecraft.core.Direction.Axis.X ? 90 : 0).build();
        });
        simpleBlockItem(ModBlocks.PORTHOLE.get(), porthole);
        var console = models().getExistingFile(modLoc("block/bridge_console"));
        horizontalBlock(ModBlocks.BRIDGE_CONSOLE.get(), console);
        simpleBlockItem(ModBlocks.BRIDGE_CONSOLE.get(), console);
        for (var piece : java.util.List.of(ModBlocks.CREW_LOCKER, ModBlocks.GALLEY_COUNTER, ModBlocks.WALL_SHELF, ModBlocks.TOOL_HOOKS)) {
            var model = models().getExistingFile(modLoc("block/" + piece.getId().getPath()));
            horizontalBlock(piece.get(), model);
            simpleBlockItem(piece.get(), model);
        }
        var head = models().getExistingFile(modLoc("block/bunk_head"));
        var foot = models().getExistingFile(modLoc("block/bunk"));
        horizontalBlock(ModBlocks.BUNK.get(), state -> state.getValue(com.voidreclaimer.hull.BunkBlock.HEAD) ? head : foot);
        simpleBlockItem(ModBlocks.BUNK.get(), head);
        simpleBlockWithItem(ModBlocks.STOOL.get(), models().getExistingFile(modLoc("block/stool")));
        table();
        simpleBlockWithItem(ModBlocks.CARGO_CRATE.get(), models().getExistingFile(modLoc("block/cargo_crate")));
    }

    /** A thing with a picture on its north face as modelled, hung on a wall, a floor or a ceiling as {@code shipcam/VideoScreenBlock} is. */
    private void hung(net.minecraft.world.level.block.Block block, java.util.function.Function<net.minecraft.world.level.block.state.BlockState, net.neoforged.neoforge.client.model.generators.ModelFile> model) {
        getVariantBuilder(block).forAllStates(state -> {
            int yaw = (int) state.getValue(com.voidreclaimer.shipcam.VideoScreenBlock.FACING).toYRot();
            var hung = ConfiguredModel.builder().modelFile(model.apply(state));
            return switch (state.getValue(com.voidreclaimer.shipcam.VideoScreenBlock.FACE)) {
                case WALL -> hung.rotationY((yaw + 180) % 360).build();
                case FLOOR -> hung.rotationX(270).rotationY(yaw).build();
                case CEILING -> hung.rotationX(90).rotationY((yaw + 180) % 360).build();
            };
        });
    }

    /** The Table: its top, a rail on each side where no table joins it, and a leg at each corner with neither neighbour. */
    private void table() {
        var parts = getMultipartBuilder(ModBlocks.TABLE.get());
        parts.part().modelFile(models().getExistingFile(modLoc("block/table_top"))).addModel().end();
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            // As modelled, the long rail is to the north, the short one to the west and the leg between them.
            boolean along = side.getAxis() == net.minecraft.core.Direction.Axis.Z;
            var join = com.voidreclaimer.hull.TableBlock.JOINS;
            parts.part().modelFile(models().getExistingFile(modLoc(along ? "block/table_edge" : "block/table_side")))
                    .rotationY(side == net.minecraft.core.Direction.SOUTH || side == net.minecraft.core.Direction.EAST ? 180 : 0).addModel().condition(join.get(side), false).end();
            parts.part().modelFile(models().getExistingFile(modLoc("block/table_leg"))).rotationY(((int) side.toYRot() + 180) % 360).addModel()
                    .condition(join.get(side), false).condition(join.get(side.getCounterClockWise()), false).end();
        }
        simpleBlockItem(ModBlocks.TABLE.get(), models().getExistingFile(modLoc("block/table")));
    }

    /** A box of {@code #steel}, its x and z changed over for a piece that lies across. */
    private static void box(net.neoforged.neoforge.client.model.generators.BlockModelBuilder model, boolean across, float x, float y, float z, float toX, float toY, float toZ) {
        model.element().from(across ? z : x, y, across ? x : z).to(across ? toZ : toX, toY, across ? toX : toZ).allFaces((side, face) -> face.texture("#steel")).end();
    }

    /** The Registry Plate: a sunk dark field, and a brass rim on each side where no plate joins it. As modelled it faces south. */
    private void registryPlate() {
        var brass = modLoc("block/registry_plate_rim");
        var dark = modLoc("block/registry_plate_field");
        String[] names = {"up", "down", "left", "right"};
        float[][] rims = {{0, 15, 16, 16}, {0, 0, 16, 1}, {0, 0, 1, 16}, {15, 0, 16, 16}};
        var joints = java.util.List.of(com.voidreclaimer.ship.identity.RegistryPlateBlock.UP, com.voidreclaimer.ship.identity.RegistryPlateBlock.DOWN,
                com.voidreclaimer.ship.identity.RegistryPlateBlock.LEFT, com.voidreclaimer.ship.identity.RegistryPlateBlock.RIGHT);
        var field = models().getBuilder("registry_plate_field").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", dark).texture("field", dark)
                .element().from(0, 0, 0).to(16, 16, 1).allFaces((side, face) -> face.texture("#field")).end();
        var whole = itemModels().getBuilder("registry_plate").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", dark).texture("field", dark)
                .texture("rim", brass).element().from(0, 0, 7).to(16, 16, 8).allFaces((side, face) -> face.texture("#field")).end();
        var parts = getMultipartBuilder(ModBlocks.REGISTRY_PLATE.get());
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            parts.part().modelFile(field).rotationY((int) facing.toYRot()).addModel().condition(com.voidreclaimer.ship.identity.RegistryPlateBlock.FACING, facing).end();
        }
        for (int i = 0; i < names.length; i++) {
            float[] at = rims[i];
            var rim = models().getBuilder("registry_plate_rim_" + names[i]).parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", brass)
                    .texture("rim", brass).element().from(at[0], at[1], 0).to(at[2], at[3], 2).allFaces((side, face) -> face.texture("#rim")).end();
            whole.element().from(at[0], at[1], 7).to(at[2], at[3], 9).allFaces((side, face) -> face.texture("#rim")).end();
            for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                parts.part().modelFile(rim).rotationY((int) facing.toYRot()).addModel().condition(com.voidreclaimer.ship.identity.RegistryPlateBlock.FACING, facing)
                        .condition(joints.get(i), false).end();
            }
        }
    }

    /**
     * The Hangar Cradle, its top up: a deck with two rails a ship lies on, a lamp between them by what the pad does, and a curb on each side
     * where the pad ends. Turned as {@code HangarCradleBlock.side} says.
     */
    private void hangarCradle() {
        var up = net.minecraft.core.Direction.UP;
        var down = net.minecraft.core.Direction.DOWN;
        var plate = modLoc("block/hull_plating");
        var deck = models().getBuilder("hangar_cradle_deck");
        var whole = itemModels().getBuilder("hangar_cradle");
        for (var model : java.util.List.of(deck, whole)) {
            model.parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", modLoc("block/hangar_cradle_side")).texture("deck", modLoc("block/hangar_cradle_deck"))
                    .texture("side", modLoc("block/hangar_cradle_side")).texture("rail", modLoc("block/hangar_cradle_rail")).texture("plate", plate);
            model.element().from(0, 0, 0).to(16, 12, 16).allFaces((side, face) -> {
                face.texture(side == up ? "#deck" : side == down ? "#plate" : "#side");
                if (side != up) {
                    face.cullface(side);
                }
            }).end();
            for (int x : new int[] {3, 11}) {
                model.element().from(x, 12, 0).to(x + 2, 16, 16).allFaces((side, face) -> {
                    face.texture("#rail");
                    if (side == up) {
                        face.uvs(0, 0, 2, 16);
                    } else if (side.getAxis() == net.minecraft.core.Direction.Axis.X) {
                        // Its height across the texture, its length down it.
                        face.uvs(2, 0, 6, 16).rotation(net.neoforged.neoforge.client.model.generators.ModelBuilder.FaceRotation.CLOCKWISE_90);
                    } else {
                        face.uvs(6, 0, 8, 4);
                        if (side != down) {
                            face.cullface(side);
                        }
                    }
                }).end();
            }
        }
        var parts = getMultipartBuilder(ModBlocks.HANGAR_CRADLE.get());
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
            parts.part().modelFile(deck).rotationX(cradleX(facing)).rotationY(cradleY(facing)).addModel()
                    .condition(com.voidreclaimer.station.HangarCradleBlock.FACING, facing).end();
        }
        for (var light : com.voidreclaimer.station.HangarCradleBlock.Light.values()) {
            var lamp = models().getBuilder("hangar_cradle_lamp_" + light.getSerializedName()).parent(models().getExistingFile(mcLoc("block/block")));
            boolean lit = light != com.voidreclaimer.station.HangarCradleBlock.Light.OFF;
            cradleLamp(lamp, light.ordinal() * 4, lit);
            for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
                parts.part().modelFile(lamp).rotationX(cradleX(facing)).rotationY(cradleY(facing)).addModel()
                        .condition(com.voidreclaimer.station.HangarCradleBlock.FACING, facing).condition(com.voidreclaimer.station.HangarCradleBlock.LIGHT, light).end();
            }
        }
        cradleLamp(whole, 4, true);
        // The curbs at the ends stand a hair lower than those at the sides, whose tops they meet in the corners.
        float[][] curbs = {{0, 0, 16, 2, 14}, {14, 0, 16, 16, 13.95f}, {0, 14, 16, 16, 14}, {0, 0, 2, 16, 13.95f}};
        whole.texture("rim", modLoc("block/hangar_cradle_rim"));
        for (int i = 0; i < 4; i++) {
            var model = new net.minecraft.core.Direction[] {net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH,
                    net.minecraft.core.Direction.WEST}[i];
            var rim = models().getBuilder("hangar_cradle_rim_" + model.getSerializedName()).parent(models().getExistingFile(mcLoc("block/block")))
                    .texture("particle", modLoc("block/hangar_cradle_rim")).texture("rim", modLoc("block/hangar_cradle_rim"));
            for (var into : java.util.List.of(rim, whole)) {
                into.element().from(curbs[i][0], 12, curbs[i][1]).to(curbs[i][2], curbs[i][4], curbs[i][3]).allFaces((side, face) -> face.texture("#rim")).end();
            }
            for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
                parts.part().modelFile(rim).rotationX(cradleX(facing)).rotationY(cradleY(facing)).addModel()
                        .condition(com.voidreclaimer.station.HangarCradleBlock.FACING, facing).condition(com.voidreclaimer.station.HangarCradleBlock.joint(model), false).end();
            }
        }
    }

    /** The lamp between a cradle's rails, from the texture's column {@code u}; a lit one shines by itself. */
    private void cradleLamp(net.neoforged.neoforge.client.model.generators.ModelBuilder<?> model, int u, boolean lit) {
        model.texture("particle", modLoc("block/hangar_cradle_side")).texture("lamp", modLoc("block/hangar_cradle_lamp"));
        for (int z : new int[] {2, 10}) {
            var bar = model.element().from(7, 12, z).to(9, 12.5f, z + 4).allFaces((side, face) -> {
                if (side != net.minecraft.core.Direction.DOWN) {
                    face.texture("#lamp").uvs(u, 0, u + 4, 4);
                    if (lit) {
                        face.emissivity(15, 15);
                    }
                }
            });
            if (lit) {
                bar.shade(false);
            }
            // An element's unused face has no texture, which a model may not have.
            bar.face(net.minecraft.core.Direction.DOWN).texture("#lamp").uvs(u, 0, u + 4, 4).end();
            bar.end();
        }
    }

    private static int cradleX(net.minecraft.core.Direction facing) {
        return facing == net.minecraft.core.Direction.UP ? 0 : facing == net.minecraft.core.Direction.DOWN ? 180 : 90;
    }

    private static int cradleY(net.minecraft.core.Direction facing) {
        return facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360;
    }

    /** The Hull Vent (its louvres up, turned as they face), the Hull Grille (a panel on a floor, turned as the Light Strip is) and the Hull Pipe (its arms). */
    private void vents() {
        var plate = modLoc("block/hull_plating");
        var vent = models().getBuilder("hull_vent").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", plate).texture("plate", plate).texture("well", modLoc("block/hull_vent_well")).texture("slat", modLoc("block/hull_vent_slat"));
        vent.element().from(0, 0, 0).to(16, 13, 16).allFaces((side, face) -> {
            face.texture(side == net.minecraft.core.Direction.UP ? "#well" : "#plate");
            if (side != net.minecraft.core.Direction.UP) {
                face.cullface(side);
            }
        }).end();
        // The rim round the louvres.
        for (int[] rim : new int[][] {{0, 0, 16, 2}, {0, 14, 16, 16}, {0, 2, 2, 14}, {14, 2, 16, 14}}) {
            vent.element().from(rim[0], 13, rim[1]).to(rim[2], 16, rim[3]).allFaces((side, face) -> {
                if (side != net.minecraft.core.Direction.DOWN) {
                    face.texture("#plate");
                    if (side == net.minecraft.core.Direction.UP) {
                        face.cullface(side);
                    }
                }
            }).end();
        }
        for (int slat = 0; slat < 4; slat++) {
            vent.element().from(2, 13.5f, 2.5f + 3 * slat).to(14, 14.5f, 5.5f + 3 * slat).allFaces((side, face) -> face.texture("#slat"))
                    .rotation().origin(8, 14, 4 + 3 * slat).axis(net.minecraft.core.Direction.Axis.X).angle(-22.5f).end().end();
        }
        directionalBlock(ModBlocks.HULL_VENT.get(), vent);
        simpleBlockItem(ModBlocks.HULL_VENT.get(), vent);
        var bars = modLoc("block/hull_grille");
        var grille = models().getBuilder("hull_grille").parent(models().getExistingFile(mcLoc("block/block"))).renderType("cutout")
                .texture("particle", bars).texture("bars", bars)
                .element().from(0, 0, 0).to(16, 2, 16).allFaces((side, face) -> {
                    face.texture("#bars");
                    if (side != net.minecraft.core.Direction.UP) {
                        face.cullface(side);
                    }
                }).end();
        directionalBlock(ModBlocks.HULL_GRILLE.get(), grille);
        simpleBlockItem(ModBlocks.HULL_GRILLE.get(), grille);
        registryPlate();
        hangarCradle();
        var copper = modLoc("block/hull_pipe");
        var arm = models().getBuilder("hull_pipe_arm").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", copper).texture("pipe", copper)
                // Down, as the model lies: the pipe, and the collar at its end, which with the next piece's makes one.
                .element().from(6, 1, 6).to(10, 10, 10).face(net.minecraft.core.Direction.NORTH).uvs(0, 0, 4, 9).texture("#pipe").end()
                .face(net.minecraft.core.Direction.EAST).uvs(0, 0, 4, 9).texture("#pipe").end().face(net.minecraft.core.Direction.SOUTH).uvs(0, 0, 4, 9).texture("#pipe").end()
                .face(net.minecraft.core.Direction.WEST).uvs(0, 0, 4, 9).texture("#pipe").end().face(net.minecraft.core.Direction.UP).uvs(5, 10, 9, 14).texture("#pipe").end().end()
                .element().from(5, 0, 5).to(11, 1, 11).allFaces((side, face) -> {
                    face.texture("#pipe");
                    if (side.getAxis() == net.minecraft.core.Direction.Axis.Y) {
                        face.uvs(4, 9, 10, 15);
                    } else {
                        face.uvs(5, 0, 11, 1);
                    }
                    if (side == net.minecraft.core.Direction.DOWN) {
                        face.cullface(side);
                    }
                }).end();
        var joint = models().getBuilder("hull_pipe_joint").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", copper).texture("pipe", copper)
                .element().from(5, 5, 5).to(11, 11, 11).allFaces((side, face) -> face.uvs(5, 2, 11, 8).texture("#pipe")).end();
        var parts = getMultipartBuilder(ModBlocks.HULL_PIPE.get());
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            parts.part().modelFile(arm).rotationX(side == net.minecraft.core.Direction.DOWN ? 0 : side == net.minecraft.core.Direction.UP ? 180 : 90)
                    .rotationY(side.getAxis().isVertical() ? 0 : (int) side.toYRot()).addModel().condition(com.voidreclaimer.hull.HullPipeBlock.arm(side), true).end();
        }
        // A joint where the pipe bends or branches, and on a piece with no arm at all.
        var bend = parts.part().modelFile(joint).addModel().useOr();
        for (net.minecraft.core.Direction one : net.minecraft.core.Direction.values()) {
            for (net.minecraft.core.Direction other : net.minecraft.core.Direction.values()) {
                if (one.getAxis().ordinal() < other.getAxis().ordinal()) {
                    bend = bend.nestedGroup().condition(com.voidreclaimer.hull.HullPipeBlock.arm(one), true).condition(com.voidreclaimer.hull.HullPipeBlock.arm(other), true).end();
                }
            }
        }
        var none = bend.nestedGroup();
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
            none = none.condition(com.voidreclaimer.hull.HullPipeBlock.arm(side), false);
        }
        none.end().end();
        itemModels().getBuilder("hull_pipe").parent(models().getExistingFile(mcLoc("block/block"))).texture("particle", copper).texture("pipe", copper)
                .element().from(6, 1, 6).to(10, 15, 10).allFaces((side, face) -> {
                    face.texture("#pipe");
                    if (side.getAxis() != net.minecraft.core.Direction.Axis.Y) {
                        face.uvs(0, 0, 4, 14);
                    } else {
                        face.uvs(5, 10, 9, 14);
                    }
                }).end()
                .element().from(5, 0, 5).to(11, 1, 11).allFaces((side, face) -> {
                    face.texture("#pipe");
                    if (side.getAxis() == net.minecraft.core.Direction.Axis.Y) {
                        face.uvs(4, 9, 10, 15);
                    } else {
                        face.uvs(5, 0, 11, 1);
                    }
                }).end()
                .element().from(5, 15, 5).to(11, 16, 11).allFaces((side, face) -> {
                    face.texture("#pipe");
                    if (side.getAxis() == net.minecraft.core.Direction.Axis.Y) {
                        face.uvs(4, 9, 10, 15);
                    } else {
                        face.uvs(5, 0, 11, 1);
                    }
                }).end();
    }

    /**
     * The Hangar Door: a leaf one texel thick across the middle of its block, whichever way it folds. Its paint and its place on the door's sheet come from
     * {@code HangarDoorModel}. Shaded by the way each side faces, as its renderer does, with no ambient occlusion, so the two look the same. In
     * the hand it is a few leaves of a zigzag.
     */
    private void hangarDoor() {
        var leaf = models().getBuilder("hangar_door").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/hull_plating")).texture("leaf", modLoc("block/hull_plating_door")).ao(false).renderType("cutout")
                .element().from(0, 0, 7.5f).to(16, 16, 8.5f).allFaces((direction, face) -> {
                    face.texture("#leaf");
                    if (direction.getAxis() != net.minecraft.core.Direction.Axis.Z) {
                        face.cullface(direction);
                    }
                }).end();
        getVariantBuilder(ModBlocks.HANGAR_DOOR.get()).forAllStatesExcept(state -> {
            var axis = state.getValue(com.voidreclaimer.hull.SlidingHatchBlock.AXIS);
            return net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder().modelFile(leaf)
                    .rotationX(axis == net.minecraft.core.Direction.Axis.Y ? 90 : 0).rotationY(axis == net.minecraft.core.Direction.Axis.X ? 90 : 0).build();
        }, com.voidreclaimer.hull.SlidingHatchBlock.SLIDE, com.voidreclaimer.hull.SlidingHatchBlock.OPEN, com.voidreclaimer.hull.SlidingHatchBlock.POWERED,
                com.voidreclaimer.hull.HangarDoorBlock.FOLD);
        var item = models().getBuilder("hangar_door_item").parent(models().getExistingFile(mcLoc("block/block")))
                .texture("particle", modLoc("block/hull_plating")).texture("leaf", modLoc("block/hull_plating_door"));
        for (int i = 0; i < 4; i++) {
            float middle = 2 + 4 * i;
            item.element().from(0, middle - 3, 7.5f).to(16, middle + 3, 8.5f)
                    .rotation().origin(8, middle, 8).axis(net.minecraft.core.Direction.Axis.X).angle(i % 2 == 0 ? 45 : -45).end()
                    .allFaces((direction, face) -> face.texture("#leaf")).end();
        }
        simpleBlockItem(ModBlocks.HANGAR_DOOR.get(), item);
    }
}
