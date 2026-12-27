package com.voidreclaimer.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import com.voidreclaimer.station.HangarCradleBlock;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.helper.HelperDrone;
import com.voidreclaimer.registry.ModEntities;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** How our machines are used, as Ponder scenes. Amounts and speeds are config values, so the words say what happens and not how much. */
final class MachineScenes {
    private MachineScenes() {}

    private static net.minecraft.client.Minecraft mc() {
        return net.minecraft.client.Minecraft.getInstance();
    }

    /**
     * The keys' names as the player has them bound, for a text's {@code %s}: Ponder fills them with {@code String.format}, so they
     * are plain strings, read when the scene is built (docs/design/ui.md, "Keys in text").
     */
    private static Object[] boundKeys(net.minecraft.client.KeyMapping... keys) {
        Object[] names = new Object[keys.length];
        for (int i = 0; i < keys.length; i++) {
            names[i] = keys[i].getTranslatedKeyMessage().getString();
        }
        return names;
    }

    /**
     * Structure {@code ponder/electrolyzer.nbt}: a motor and shaft from the west, a tank and pump to the south for water, a pump and tank to
     * the north for gas, and over them a cogwheel on each pump, a shaft between and the pumps' own motor.
     */
    static void electrolyzer(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("electrolyzer", "Splitting Water with the Electrolyzer");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos machine = util.grid().at(2, 1, 2);
        Selection drive = util.select().fromTo(0, 1, 2, 2, 1, 2);
        scene.world().showSection(util.select().position(machine), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 1, 2), Direction.EAST);
        scene.idle(10);
        scene.overlay().showText(70).text("The Electrolyzer runs from a shaft through two opposite sides").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.WEST));
        scene.idle(80);

        scene.world().setKineticSpeed(drive, 64f);
        scene.overlay().showText(60).text("The faster the shaft turns, the faster it works").placeNearTarget()
                .pointAt(util.vector().topOf(machine));
        scene.idle(70);

        scene.world().showSection(util.select().fromTo(2, 1, 3, 2, 1, 4), Direction.NORTH);
        scene.world().showSection(util.select().fromTo(2, 2, 1, 2, 2, 4), Direction.DOWN);
        scene.idle(10);
        // One motor turns both pumps, through a cogwheel over each: the gas pump is shown below, already turning.
        turnPumps(scene, util.select().position(2, 1, 3).add(util.select().position(2, 1, 1)), util.select().fromTo(2, 2, 1, 2, 2, 4));
        scene.overlay().showText(70).text("A Mechanical Pump fills it with Water from a tank: a pipe alone moves nothing").attachKeyFrame().placeNearTarget()
                .pointAt(util.vector().blockSurface(machine, Direction.SOUTH));
        scene.idle(80);

        scene.overlay().showText(70).text("Each cycle splits the Water into Oxygen Gas and twice as much Hydrogen Gas").placeNearTarget()
                .pointAt(util.vector().topOf(machine));
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 1, 1), Direction.SOUTH);
        scene.idle(10);
        scene.overlay().showText(70).text("A second pump draws the gases off. If they aren't drawn off, it stops when it is full").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.NORTH));
        scene.idle(80);
        scene.markAsFinished();
    }

    /**
     * Turns Mechanical Pumps and the cogwheels and motor that drive them (i094): a pipe from a tank moves nothing without a pump. A pump
     * meshes as a small cogwheel does, so it turns the other way.
     */
    private static void turnPumps(CreateSceneBuilder scene, Selection pumps, Selection drive) {
        scene.world().setKineticSpeed(drive, 64f);
        scene.world().setKineticSpeed(pumps, -64f);
    }

    /** Structure {@code ponder/spinner.nbt}: a motor and shaft from the west, a chest and hopper above, a hopper and chest below. */
    static void spinner(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("spinner", "Spinning Graphite into Carbon Thread");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos machine = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().position(machine), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 2, 2), Direction.EAST);
        scene.idle(10);
        scene.overlay().showText(70).text("The Spinner runs from a shaft through two opposite sides").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.WEST));
        scene.idle(80);

        scene.world().setKineticSpeed(util.select().fromTo(0, 2, 2, 2, 2, 2), 64f);
        scene.world().showSection(util.select().fromTo(2, 3, 2, 2, 4, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70).text("Hoppers, funnels and belts put High-Purity Graphite in").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(machine));
        scene.idle(80);

        scene.overlay().showText(60).text("It spins the graphite into Carbon Thread").placeNearTarget()
                .pointAt(util.vector().blockSurface(machine, Direction.NORTH));
        scene.idle(70);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 1, 3), Direction.UP);
        scene.idle(10);
        scene.overlay().showText(70).text("They take the thread back out, and graphite can only go in").placeNearTarget()
                .pointAt(util.vector().blockSurface(machine, Direction.DOWN));
        scene.idle(80);
        scene.markAsFinished();
    }

    /** Structure {@code ponder/cloud_siphon.nbt}: a motor and shaft from the west, a hopper and chest below. */
    static void cloudSiphon(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cloud_siphon", "Condensing a Dust Cloud");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos machine = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().position(machine), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70).text("The Cloud Siphon only works inside a dense dust cloud").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(machine));
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 2, 2), Direction.EAST);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(0, 2, 2, 2, 2, 2), 64f);
        scene.overlay().showText(70).text("A shaft runs it, and it condenses the cloud into that cloud's raw material").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.WEST));
        scene.idle(80);

        scene.overlay().showText(70).text("The denser the cloud and the faster the shaft, the more it makes").placeNearTarget()
                .pointAt(util.vector().topOf(machine));
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 1, 3), Direction.UP);
        scene.idle(10);
        scene.overlay().showText(70).text("Hoppers, funnels and belts take what it makes. When it is full it waits, and nothing is lost").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.DOWN));
        scene.idle(80);
        scene.markAsFinished();
    }

    /** Structure {@code ponder/chemical_thruster.nbt}: a nozzle facing east, a motor behind it, a tank and pump from the north, a lever on top. */
    static void chemicalThruster(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("chemical_thruster", "Pushing a Vessel with a Chemical Thruster");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos thruster = util.grid().at(3, 1, 2);
        BlockPos lever = util.grid().at(3, 2, 2);
        scene.world().showSection(util.select().position(thruster), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70).text("A Chemical Thruster pushes the vessel it is built into, away from its nozzle").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(thruster, Direction.EAST));
        scene.idle(80);

        scene.world().showSection(util.select().position(2, 1, 2), Direction.EAST);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(2, 1, 2, 3, 1, 2), 64f);
        scene.overlay().showText(70).text("It needs a shaft turning at its back").placeNearTarget()
                .pointAt(util.vector().blockSurface(thruster, Direction.WEST));
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(3, 1, 0, 3, 1, 1), Direction.SOUTH);
        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 1, 1), Direction.SOUTH);
        scene.idle(10);
        turnPumps(scene, util.select().position(3, 1, 1), util.select().fromTo(2, 1, 0, 2, 1, 1));
        scene.overlay().showText(70).text("A Mechanical Pump fills it with fuel from a tank: a pipe alone moves nothing").attachKeyFrame().placeNearTarget()
                .pointAt(util.vector().blockSurface(thruster, Direction.NORTH));
        scene.idle(80);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.overlay().showText(70).text("Redstone opens the throttle: the stronger the signal, the harder it pushes").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(80);

        scene.overlay().showText(70).text("A pilot at a Helm sets the throttle too, and off-centre it also turns the vessel").placeNearTarget()
                .pointAt(util.vector().topOf(thruster));
        scene.idle(80);
        scene.markAsFinished();
    }

    /** Structure {@code ponder/heater.nbt}: the heated mixer rig with a Heater under its Basin. */
    static void heater(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("heater", "Heating a Basin with the Heater");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos heater = util.grid().at(2, 1, 2);
        BlockPos basin = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().position(heater), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(basin), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70).text("A Heater warms the Basin above it, as a Blaze Burner does, with no Blaze").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(heater, Direction.WEST));
        scene.idle(80);

        scene.world().modifyBlock(heater, state -> state.setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED), false);
        scene.overlay().showText(70).text("Carbon Flakes heat it, by hand, funnel or hopper, one piece at a time").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(heater, Direction.NORTH));
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(1, 4, 2, 2, 5, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(1, 4, 2, 2, 5, 2), 64f);
        scene.overlay().showText(70).text("Heated mixing runs above it, such as melting ice into water").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(basin));
        scene.idle(80);

        scene.world().modifyBlock(heater, state -> state.setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.SEETHING), false);
        scene.overlay().showText(80).text("Forge Energy superheats it, and its fuel waits until the power runs short").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(heater, Direction.WEST));
        scene.idle(90);
    }

    /**
     * Structure {@code ponder/fan_line.nbt}, the rig {@code FanLineGameTests} runs: the line that blasted Metallic Grains in the replay of
     * 2026-11-24 (the owner's answer of 2026-11-25, row {@code n1124f-fan-line-word}). A Solar Tracker with an Encased Fan on its west end, which
     * pulls, a lit Heater two blocks out in the fan's line, and the Depot one block under the air's path between them. What each text says is a
     * test: the working line, the Depot in the path, the Heater next to the fan, and the fan on the tracker's other end.
     */
    static void fanLine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fan_line", "Blasting Metallic Grains with a Fan and a Heater");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos tracker = util.grid().at(4, 2, 2);
        BlockPos fan = util.grid().at(3, 2, 2);
        BlockPos depot = util.grid().at(2, 1, 2);
        BlockPos heater = util.grid().at(1, 2, 2);
        scene.world().showSection(util.select().fromTo(3, 1, 2, 4, 2, 2), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().fromTo(3, 2, 2, 4, 2, 2), 16f);
        scene.overlay().showText(100).text("An Encased Fan set right against a Solar Tracker's end turns at its 16 RPM, no shaft between. On the tracker's west or north end it pulls: the air runs in toward the fan")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(fan));
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 2, 2), Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlock(heater, state -> state.setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED), false);
        scene.overlay().showText(100).text("Two blocks out in the fan's line, a Heater lit on Carbon Flakes. A pulling fan heats the air only between the Heater and itself")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(heater, Direction.UP));
        scene.idle(110);

        scene.world().showSection(util.select().position(depot), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("The Depot goes one block under the air's path, between them. In the path itself, or beyond the Heater, it blasts nothing")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(depot, Direction.EAST));
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(depot), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.METALLIC_GRAINS.get()));
        scene.idle(20);
        scene.world().modifyBlockEntity(depot, com.simibubi.create.content.logistics.depot.DepotBlockEntity.class,
                be -> be.setHeldItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.METALLIC_GRAINS.get())));
        scene.idle(40);
        scene.world().modifyBlockEntity(depot, com.simibubi.create.content.logistics.depot.DepotBlockEntity.class,
                be -> be.setHeldItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.REFINED_METAL_NODULE.get())));
        scene.overlay().showText(90).text("Metallic Grains used on the Depot are blasted into Refined Metal Nodules in under ten seconds, ready for the press")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(depot));
        scene.idle(100);

        scene.overlay().showText(100).text("On the tracker's east end the same fan pushes instead. Then the Heater goes next to the fan and the Depot beyond it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(tracker, Direction.EAST));
        scene.idle(110);
    }

    /**
     * Structure {@code ponder/crusher_line.nbt}, the rig {@code CrusherLineGameTests} runs (the owner's answer of 2026-11-25, row
     * {@code n1125b-tracker-one-way}: "Build it", the crusher scene with the reverse). Two Crushing Wheels on one Solar Tracker, which turns one
     * way: the west wheel on the tracker's line, a chain of two small Cogwheels and a Large one round to the east wheel, three meshes, so it turns
     * the other way at half the speed. What each text says is the test: the wheels turn opposite ways and a Raw Ice Shard comes out crushed.
     */
    static void crusherLine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("crusher_line", "Crushing Wheels on One Solar Tracker");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos tracker = util.grid().at(3, 2, 4);
        BlockPos depot = util.grid().at(2, 1, 2);
        BlockPos bigCog = util.grid().at(1, 2, 3);
        scene.world().showSection(util.select().fromTo(3, 1, 4, 3, 2, 4), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().position(tracker), 16f);
        scene.overlay().showText(100).text("A Solar Tracker turns one way, at 16 RPM. Two Crushing Wheels must turn opposite ways, one each side of a gap a block wide, so one of them needs a reverse")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(tracker));
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(3, 2, 2, 3, 2, 3), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().fromTo(3, 2, 2, 3, 2, 3), 16f);
        scene.overlay().showText(100).text("The east wheel goes on the tracker's own line: a Cogwheel against its back, and the tracker against that. It turns as the tracker does")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(3, 2, 2)));
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(2, 3, 3, 3, 3, 3), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().position(3, 3, 3), -16f);
        scene.world().setKineticSpeed(util.select().position(2, 3, 3), 16f);
        scene.overlay().showText(110).text("From that Cogwheel the turn goes up and across through two more small Cogwheels. Each one meshes with the last and turns the other way, so the end of the row at the middle turns as the tracker does again")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 3, 3)));
        scene.idle(120);

        scene.world().showSection(util.select().fromTo(1, 2, 2, 1, 2, 3), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().fromTo(1, 2, 2, 1, 2, 3), -8f);
        scene.overlay().showText(110).text("A Large Cogwheel meshed diagonally with the last small one is the third mesh, the one that reverses. It carries the turn to the west wheel, the other way and at half the speed")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(bigCog, Direction.WEST));
        scene.idle(120);

        scene.world().showSection(util.select().position(depot), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(2, 2, 2)), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.RAW_ICE_SHARDS.get()));
        scene.idle(30);
        scene.world().modifyBlockEntity(depot, com.simibubi.create.content.logistics.depot.DepotBlockEntity.class,
                be -> be.setHeldItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.CRUSHED_CRYO_ICE.get())));
        scene.overlay().showText(110).text("Raw Ice Shards fed into the gap between the wheels come out as Crushed Cryo-Ice on the Depot under it. A row of small Cogwheels alone would leave the wheels turning the same way, and they would crush nothing")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(depot));
        scene.idle(120);
    }

    /**
     * Structure {@code ponder/wafer_cast.nbt}: a Depot with a Spout two blocks over it (the owner's answer of 2026-11-26, row
     * t1126b-cast-scene). A Spout casts a Quartz Wafer only into a Wafer Mould lying on the Depot; an empty Depot casts nothing. The mould stays,
     * the wafer comes out of the Depot, the next cast waits. What it says is the rig test {@code WaferCastGameTests}.
     */
    static void waferCast(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("wafer_cast", "Casting a Quartz Wafer");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos depot = util.grid().at(2, 1, 2);
        BlockPos spout = util.grid().at(2, 3, 2);
        scene.world().showSection(util.select().position(depot), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(spout), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("A Spout holding Liquid Silicon stands two blocks over a Depot. With nothing on the Depot it casts nothing: the silicon waits in the Spout")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(depot));
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(depot), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.WAFER_MOULD.get()));
        scene.idle(30);
        scene.world().modifyBlockEntity(depot, com.simibubi.create.content.logistics.depot.DepotBlockEntity.class,
                be -> be.setHeldItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.WAFER_MOULD.get())));
        scene.overlay().showText(100).text("A Wafer Mould laid on the Depot is what the Spout casts into. The Replicator makes the mould from dust, and it is never used up")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(depot));
        scene.idle(110);

        scene.world().createItemEntity(util.vector().centerOf(depot).add(0.0, 0.9, 0.55), net.minecraft.world.phys.Vec3.ZERO,
                new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.QUARTZ_WAFER.get()));
        scene.idle(10);
        scene.overlay().showText(110).text("It casts 250 mB of Liquid Silicon into one Quartz Wafer. The mould stays on the Depot, and the wafer comes out of the Depot: take it by hand, funnel or arm")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(depot));
        scene.idle(120);

        scene.overlay().showText(100).text("The next cast waits until the wafer is taken, and take the mould off the Depot and the Spout keeps its silicon")
                .placeNearTarget().pointAt(util.vector().topOf(spout));
        scene.idle(110);
    }

    /** Structure {@code ponder/quantum_receiver.nbt}: a Receiver turning an Encased Fan down a shaft, the fan facing the camera. */
    static void quantumReceiver(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("quantum_receiver", "Drawing Power from the Dyson Sphere");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos receiver = util.grid().at(3, 1, 2);
        scene.world().showSection(util.select().position(receiver), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Quantum Receiver turns the Dyson Sphere's power into rotation, in any dimension").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(receiver));
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 2, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70).text("With no Shell Truss Module in orbit it gives nothing").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(receiver));
        scene.idle(80);

        scene.world().setKineticSpeed(util.select().fromTo(1, 1, 2, 3, 1, 2), 128f);
        scene.overlay().showText(80).text("Each truss a Launch Controller launches into the shell adds to its stress capacity, up to the full amount once the shell is whole")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(receiver));
        scene.idle(90);

        scene.overlay().showText(70).text("Engineer's Goggles show how much of the shell is up").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(receiver));
        scene.idle(80);

        scene.overlay().showText(80).text("It is the only source that charges a Shield Pylon: another one turns a pylon and charges nothing").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(receiver));
        scene.idle(90);
    }

    /** Structure {@code ponder/probe_launcher.nbt}: a launcher facing east, turned by a motor down a shaft from the west. */
    static void probeLauncher(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("probe_launcher", "Firing a Probe Launcher");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos launcher = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(launcher), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Probe Launcher fires a Remote Shell or a Relay to a far place").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(launcher));
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 1, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(0, 1, 2, 2, 1, 2), 64f);
        scene.overlay().showText(80).text("It fires only on a shaft turning fast enough, and each shot costs Forge Energy").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(launcher, Direction.WEST));
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(launcher), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(80).text("Right-click to load it: one payload, and a Probe Casing for each shot. Funnels can bring both").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(launcher, Direction.NORTH));
        scene.idle(90);

        scene.overlay().showText(80).text("Type where to aim on its screen, and it fires there if that is in range").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(launcher));
        scene.idle(90);

        scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.GREEN, util.vector().centerOf(launcher), util.vector().centerOf(launcher).add(4.5, 0, 0), 80);
        scene.overlay().showText(80).text("Or fire blind: it shoots as far as it can the way it faces").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(launcher, Direction.EAST));
        scene.idle(90);

        scene.overlay().showText(80).text("As built it is short and slow: Launcher Coils in its screen add range and speed").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(launcher));
        scene.idle(90);
    }

    /** Structure {@code ponder/relay.nbt}: an Uplink Seat in one corner, a dark Relay in the other. */
    static void relay(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("relay", "Carrying a Signal with Relays");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos seat = util.grid().at(0, 1, 4);
        BlockPos relay = util.grid().at(3, 1, 1);
        scene.world().showSection(util.select().position(seat), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70).text("An Uplink Seat links you to a Remote Shell, as far as its signal reaches").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(seat));
        scene.idle(80);

        scene.world().showSection(util.select().position(relay), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("A Relay carries the signal on, from relay to relay, but only while it runs on Forge Energy").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(relay));
        scene.idle(90);

        scene.world().modifyBlock(relay, state -> state.setValue(com.voidreclaimer.link.RelayBlock.LIT, true), false);
        scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.BLUE, util.vector().topOf(seat), util.vector().topOf(relay), 80);
        scene.overlay().showText(80).text("Lit, it reaches further the more of the Dyson Sphere is built. Without power it goes dark and carries nothing").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(relay, Direction.WEST));
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(relay), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(70).text("Right-click it, or wear Engineer's Goggles, to read its power and reach").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(relay, Direction.NORTH));
        scene.idle(80);
    }

    /**
     * A Helper Drone hovering at {@code at}: the one shared way for a scene to show a drone (i077). A drone's own tick does nothing off the server,
     * so all a scene shows of it is where it is and its idle animation. It is put there with its old position too, so it doesn't fly in from the origin.
     */
    static ElementLink<EntityElement> drone(CreateSceneBuilder scene, Vec3 at) {
        return scene.world().createEntity(level -> {
            HelperDrone drone = new HelperDrone(ModEntities.HELPER_DRONE.get(), level);
            drone.moveTo(at.x, at.y, at.z, 135.0F, 0.0F);
            return drone;
        });
    }

    /**
     * Structure {@code ponder/solar_panel.nbt}: three Solar Panels in a row and a Charging Pad touching the last. Its lines are what
     * {@code SolarPanelGameTests}, {@code StationGameTests.aShipOverheadShadesPanelsAndTrackers} and
     * {@code StationGameTests.sunlightReachesPanelsAndTrackersAboardAStation} show, and the config's numbers.
     */
    static void solarPanel(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("solar_panel", "Making Forge Energy with Solar Panels");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos panel = util.grid().at(3, 1, 2);
        BlockPos pad = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().position(panel), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("The Solar Panel makes Forge Energy from sunlight: 10 FE a tick in deep space's sun, less in dimmer light").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(panel));
        scene.idle(100);

        scene.world().showSection(util.select().position(pad), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("Each tick it pushes into every touching block that takes Forge Energy, such as a Charging Pad or a Heater, and cables can pull from it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(pad));
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 2, 1, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("Touching panels share what they hold, so a row or a layer of them is one source").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 1, 2)));
        scene.idle(100);

        scene.overlay().showText(90).text("A solid block above it, or a vessel's hull straight overhead, puts it in the dark").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 1, 2)));
        scene.idle(100);
        scene.overlay().showText(90).text("Aboard a vessel it makes the most lying level, half tilted 60 degrees, and nothing on its side").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(panel));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/swarm_dish.nbt}: a Swarm Dish with a Charging Pad touching it to the east, and a block two above the dish
     * that the scene shows and takes away to put the dish in the dark (swarm-dish-ponder).
     */
    static void swarmDish(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("swarm_dish", "Taking Power from the Dyson Swarm");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos dish = util.grid().at(2, 1, 2);
        BlockPos pad = util.grid().at(3, 1, 2);
        BlockPos roof = util.grid().at(2, 3, 2);
        scene.world().showSection(util.select().position(dish), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("The Swarm Dish takes Forge Energy from the Dyson swarm's light satellites while it sees the sun, in any dimension").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(dish));
        scene.idle(100);

        scene.world().showSection(util.select().position(pad), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("Each tick it pushes into every touching block that takes Forge Energy, such as a Charging Pad, and cables can pull from it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(pad));
        scene.idle(100);

        scene.world().showSection(util.select().position(roof), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("A solid block above it, or a vessel's hull straight overhead, puts it in the dark, and it takes nothing").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(roof));
        scene.idle(100);
        scene.world().hideSection(util.select().position(roof), Direction.UP);
        scene.idle(15);

        scene.overlay().showText(100).text("Every loaded dish that sees the sun takes an even share of the swarm's power: more light satellites and a higher tier give more")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(dish));
        scene.idle(110);
        scene.overlay().showText(100).text("A computer at any dish sets the share of the swarm that maps signals instead of beaming light: one split for the whole swarm")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(dish));
        scene.idle(110);
        scene.overlay().showText(80).text("Right-click a dish to read what it takes and how many dishes share it").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(dish));
        scene.idle(90);
    }

    /** Structure {@code ponder/charging_pad.nbt}: one Charging Pad. */
    static void chargingPad(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("charging_pad", "Charging Helper Drones");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos pad = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(pad), Direction.DOWN);
        scene.idle(15);
        Vec3 hover = util.vector().topOf(pad).add(-0.3, 0.75, 0.3);
        drone(scene, hover);
        scene.idle(10);
        scene.overlay().showText(80).text("A Charging Pad charges Helper Drones within its reach, for a base the sun can't reach").attachKeyFrame()
                .placeNearTarget().pointAt(hover);
        scene.idle(90);

        scene.overlay().showText(80).text("It runs on Forge Energy, and costs far less than a Station Core, with a much shorter reach").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(pad, Direction.WEST));
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(pad), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(70).text("Right-click it, or wear Engineer's Goggles, to read its power and the drones it charges").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(pad, Direction.NORTH));
        scene.idle(80);

        scene.overlay().showText(80).text("It also charges a body: stand on it, or leave a parked body there").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(pad));
        scene.idle(90);
    }

    /**
     * The drone at {@code link} flying in a straight line from {@code from} to {@code to} over {@code ticks} ticks, turned the way it goes. The
     * level keeps where it was a tick ago, so it glides between the steps; a real drone steers round what is in the way.
     */
    private static void fly(CreateSceneBuilder scene, ElementLink<EntityElement> link, Vec3 from, Vec3 to, int ticks) {
        float yaw = com.voidreclaimer.helper.HelperSteering.yaw(from, to, 0f);
        for (int i = 1; i <= ticks; i++) {
            Vec3 at = from.lerp(to, (double) i / ticks);
            scene.world().modifyEntity(link, entity -> {
                entity.setPos(at.x, at.y, at.z);
                entity.setYRot(yaw);
                entity.yRotO = yaw;
            });
            scene.idle(1);
        }
    }

    /** Structure {@code ponder/helper_drone.nbt}: two chests, and a Charging Pad between them. */
    static void helperDrone(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("helper_drone", "Ferrying Items with a Helper Drone");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos source = util.grid().at(1, 1, 1);
        BlockPos destination = util.grid().at(3, 1, 3);
        BlockPos pad = util.grid().at(3, 1, 1);
        scene.world().showSection(util.select().position(source), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(destination), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70).text("A Helper Drone carries items from one inventory to another on its own").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(source));
        scene.idle(80);

        net.minecraft.world.item.ItemStack item = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get());
        scene.overlay().showControls(util.vector().topOf(source), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().whileSneaking().withItem(item);
        scene.overlay().showText(60).text("Sneak-use the drone on the inventory to take from").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(source, Direction.WEST));
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(destination), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().whileSneaking().withItem(item);
        scene.overlay().showText(60).text("Then on the inventory to bring to")
                .placeNearTarget().pointAt(util.vector().blockSurface(destination, Direction.WEST));
        scene.idle(70);

        Vec3 overSource = util.vector().topOf(source).add(0, 0.6, 0);
        Vec3 overDestination = util.vector().topOf(destination).add(0, 0.6, 0);
        scene.overlay().showControls(util.vector().topOf(source), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick().withItem(item);
        scene.idle(10);
        ElementLink<EntityElement> drone = drone(scene, overSource);
        scene.overlay().showText(60).text("Use it to let it go").attachKeyFrame().placeNearTarget().pointAt(overSource);
        scene.idle(70);

        net.minecraft.world.item.ItemStack load = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 16);
        scene.overlay().showControls(overSource.add(0, 0.4, 0), net.createmod.catnip.math.Pointing.DOWN, 20).withItem(load);
        scene.overlay().showText(80).text("It takes a load of one kind, flies it over and comes back for more, and waits a while when there is nothing to take or no room")
                .attachKeyFrame().placeNearTarget().pointAt(overDestination);
        scene.idle(25);
        fly(scene, drone, overSource, overDestination, 30);
        scene.overlay().showControls(overDestination.add(0, 0.4, 0), net.createmod.catnip.math.Pointing.DOWN, 20).withItem(load);
        scene.idle(25);
        fly(scene, drone, overDestination, overSource, 30);
        scene.idle(15);

        scene.world().showSection(util.select().position(pad), Direction.DOWN);
        scene.idle(15);
        Vec3 overPad = util.vector().topOf(pad).add(-0.3, 0.75, 0.3);
        scene.overlay().showText(90).text("It charges in sunlight; low on charge, it flies to the nearest Charging Pad or Station Core in reach, and goes back to work once charged")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(pad));
        fly(scene, drone, overSource, overPad, 30);
        scene.idle(70);

        scene.overlay().showText(80).text("Sneak-use the drone on asteroid rock instead to mine near it, or in the open to gather a dust cloud's dust for you")
                .attachKeyFrame().placeNearTarget().pointAt(overPad);
        scene.idle(90);

        scene.overlay().showControls(overPad, net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(70).text("Right-click a drone to read what it is doing; sneak-use it with an empty hand to take it back")
                .attachKeyFrame().placeNearTarget().pointAt(overPad);
        scene.idle(80);
    }

    /**
     * Structure {@code ponder/steam_turbine.nbt}: a Steam Turbine with a shaft out of each end and a hopper on top. Its lines are what
     * {@code SteamTurbineGameTests} shows, the {@code steam_water} data map and the config's numbers.
     */
    static void steamTurbine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("steam_turbine", "Turning Shafts with a Steam Turbine");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos turbine = util.grid().at(2, 1, 2);
        BlockPos hopper = util.grid().at(2, 2, 2);
        Selection turning = util.select().fromTo(1, 1, 2, 3, 1, 2);
        scene.world().showSection(turning, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("The Steam Turbine boils melted ice with Carbon Flakes, and turns at 64 RPM with 4,096 stress units while it burns")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(turbine));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(turbine), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ICE));
        scene.overlay().showText(90).text("Put ice in by hand, hopper or funnel: Ice, Packed Ice, snow or Raw Ice Shards melt into its 16,000 mB tank")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(turbine, Direction.WEST));
        scene.idle(100);

        scene.world().showSection(util.select().position(hopper), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(hopper), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.CARBON_FLAKES.get()));
        scene.world().setKineticSpeed(turning, 64f);
        scene.overlay().showText(90).text("Carbon Flakes are its fuel. It lights a piece only when it has water, and each burns for 20 seconds")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(hopper));
        scene.idle(100);

        scene.world().setKineticSpeed(turning, 0f);
        scene.overlay().showText(90).text("With no water or no fuel it stands still, and a dry tank keeps its fuel; Engineer's Goggles say why it stopped")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(turbine, Direction.WEST));
        scene.idle(100);
    }

    /** Structure {@code ponder/backup_core.nbt}: one Backup Core. */
    static void backupCore(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("backup_core", "Coming Back with a Backup Core");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos core = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(core), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("A Backup Core is a respawn point in deep space. You can own up to three").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(core));
        scene.idle(90);

        scene.overlay().showText(90).text("After a death, pick it on the death screen: you come back here, and it spends one of its charges").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(core, Direction.WEST));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(core), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(90).text("Right-click it to name it, and to charge it with dust. Sunlight charges it too, slowly").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(core, Direction.NORTH));
        scene.idle(100);

        scene.overlay().showText(70).text("Engineer's Goggles show its charges and the sunlight towards the next").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(core));
        scene.idle(80);
    }

    /** Structure {@code ponder/uplink_seat.nbt}: an Uplink Seat, and a lit Relay in the far corner. */
    static void uplinkSeat(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("uplink_seat", "Running a Remote Shell from an Uplink Seat");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos seat = util.grid().at(1, 1, 3);
        BlockPos relay = util.grid().at(4, 1, 0);
        scene.world().showSection(util.select().position(seat), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("An Uplink Seat lets you leave your body here and run a Remote Shell from afar").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(seat));
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(seat), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(80).text("Right-click it to pick a shell: each shows how far off it is and its signal").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(seat, Direction.WEST));
        scene.idle(90);

        scene.overlay().showText(70).text("Your body stays on the seat while you are away, and slowly charges").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(seat));
        scene.idle(80);

        scene.world().showSection(util.select().position(relay), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.BLUE, util.vector().topOf(seat), util.vector().topOf(relay), 80);
        scene.overlay().showText(80).text("A shell out of range can't be linked. Relays carry the signal further").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(relay));
        scene.idle(90);
    }

    /** Structure {@code ponder/cargo_railgun.nbt}: a Cargo Railgun with a lever beside it, and its Catcher across the plate. */
    static void cargoRailgun(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("cargo_railgun", "Sending Cargo by Railgun");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos railgun = util.grid().at(0, 1, 2);
        BlockPos lever = util.grid().at(0, 1, 1);
        BlockPos catcher = util.grid().at(4, 1, 2);
        scene.world().showSection(util.select().position(railgun), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(catcher), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("A Cargo Railgun fires its whole crate to a Railgun Catcher, however far, within its range").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(railgun));
        scene.idle(90);

        net.minecraft.world.item.ItemStack card = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.SENSOR_CARD.get());
        scene.overlay().showControls(util.vector().topOf(catcher), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().withItem(card);
        scene.overlay().showText(60).text("Use a Sensor Card on the Catcher to read it").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(catcher));
        scene.idle(70);
        scene.overlay().showControls(util.vector().topOf(railgun), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().withItem(card);
        scene.overlay().showText(60).text("Then on the railgun, to link the two").placeNearTarget().pointAt(util.vector().topOf(railgun));
        scene.idle(70);

        scene.overlay().showText(80).text("Fill its crate by hand or with funnels. Each shot needs Forge Energy, and it reloads between shots").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(railgun, Direction.WEST));
        scene.idle(90);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.OUTPUT, util.vector().topOf(railgun), util.vector().topOf(catcher), 60);
        scene.overlay().showText(70).text("A redstone signal fires it").attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(80);

        scene.overlay().showText(90).text("The Catcher needs power to catch. Without it, or without room, the crate lands beside it to be fetched").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(catcher));
        scene.idle(100);

        scene.overlay().showText(70).text("Funnels and pipes take what it caught out of the Catcher").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(catcher, Direction.WEST));
        scene.idle(80);
    }

    /** Structure {@code ponder/ship_parts.nbt}: an Ion Thruster, an RCS Thruster and a Gyroscope, side by side. */
    static void shipParts(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("ship_parts", "Flying a Vessel on Forge Energy");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos ion = util.grid().at(3, 1, 2);
        BlockPos rcs = util.grid().at(2, 1, 1);
        BlockPos gyro = util.grid().at(1, 1, 3);
        scene.world().showSection(util.select().position(ion), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(rcs), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(gyro), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("These run on Forge Energy, and only push or turn a vessel they are built into").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(rcs));
        scene.idle(90);

        scene.overlay().showText(90).text("An Ion Thruster pushes the vessel away from its nozzle. Weaker than a Chemical Thruster, it needs no fuel and no shaft").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(ion, Direction.WEST));
        scene.idle(100);

        scene.overlay().showText(80).text("An RCS Thruster is a small jet: away from the vessel's centre of mass, it turns the vessel").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(rcs, Direction.WEST));
        scene.idle(90);

        scene.overlay().showText(80).text("A Reaction Wheel Gyroscope turns the vessel with no thrust at all, wherever it sits").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(gyro));
        scene.idle(90);

        scene.overlay().showText(80).text("A redstone signal opens a thruster's throttle. A Helm flies them all, and asks the Gyroscope to turn").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(ion));
        scene.idle(90);

        scene.overlay().showText(70).text("Engineer's Goggles show whether each one fires, and its power").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(rcs));
        scene.idle(80);
    }

    /** Structure {@code ponder/bio_engine.nbt}: the Chemical Thruster's layout with a Bio Engine. */
    static void bioEngine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("bio_engine", "Flying on Earth with a Bio Engine");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos engine = util.grid().at(3, 1, 2);
        BlockPos lever = util.grid().at(3, 2, 2);
        scene.world().showSection(util.select().position(engine), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Bio Engine is the late engine for Earth's skies, with twice a Chemical Thruster's push").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(engine, Direction.EAST));
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(3, 1, 0, 3, 1, 1), Direction.SOUTH);
        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 1, 1), Direction.SOUTH);
        scene.idle(10);
        turnPumps(scene, util.select().position(3, 1, 1), util.select().fromTo(2, 1, 0, 2, 1, 1));
        scene.overlay().showText(80).text("It burns Purified Water or, better, Bio-Nutrient Slurry, pumped in from a tank").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(engine, Direction.NORTH));
        scene.idle(90);

        scene.world().showSection(util.select().position(2, 1, 2), Direction.EAST);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(2, 1, 2, 3, 1, 2), 64f);
        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.overlay().showText(80).text("As a thruster does, it needs a turning shaft, and redstone or a Helm opens its throttle").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(90);

        scene.overlay().showText(80).text("It only fires on ruined Earth, where there is air to burn its fuel with").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(engine));
        scene.idle(90);
    }

    /**
     * Structure {@code ponder/airship_propeller.nbt}: an Airship Propeller on a small gondola, its motor driving it through a Clutch with a
     * lever on top. Every line is what a test has shown: {@code RuinedEarthShipGameTests} (it pushes through Earth's air, away from its
     * blades, about as hard as it turns, harder in a healed planet's air) and {@code AeronauticsGameTests} (nothing in vacuum).
     */
    static void airshipPropeller(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("airship_propeller", "Pushing an Airship with a Propeller");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos propeller = util.grid().at(1, 2, 2);
        BlockPos clutch = util.grid().at(2, 2, 2);
        BlockPos lever = util.grid().at(2, 3, 2);
        scene.world().showSection(util.select().fromTo(2, 1, 1, 3, 1, 3), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(propeller), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Airship Propeller pushes a vessel through the air, half again as hard as an Andesite Propeller").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(propeller, Direction.WEST));
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(2, 2, 2, 3, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(1, 2, 2, 3, 2, 2), 64f);
        scene.overlay().showText(90).text("A turning shaft drives it: the faster it turns, the harder it pushes, away from the side its blades face").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(propeller, Direction.UP));
        scene.idle(100);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().fromTo(clutch, lever));
        scene.effects().indicateRedstone(lever);
        scene.world().setKineticSpeed(util.select().position(propeller), 0f);
        scene.overlay().showText(90).text("No Helm flies it: a Clutch on redstone, or which propellers turn, is how an airship is steered").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(100);
        scene.world().toggleRedstonePower(util.select().fromTo(clutch, lever));
        scene.effects().indicateRedstone(lever);
        scene.world().setKineticSpeed(util.select().position(propeller), 64f);
        scene.idle(20);

        scene.overlay().showText(80).text("It needs air: in space it gives no push at all").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(propeller, Direction.WEST));
        scene.idle(90);
        scene.overlay().showText(90).text("Ruined Earth's air starts thin and thickens with every sector a Terraforming Spire heals, so it pushes harder there in time")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(propeller, Direction.WEST));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/solar_tracker.nbt}: a Solar Tracker on a stand turning a Mechanical Press, then a stone block over it. Its lines
     * are what {@code SolarTrackerGameTests} and {@code StationGameTests.aShipOverheadShadesPanelsAndTrackers} show, and the config's numbers.
     */
    static void solarTracker(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("solar_tracker", "Turning Shafts by Sunlight");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos tracker = util.grid().at(1, 2, 2);
        BlockPos roof = util.grid().at(1, 3, 2);
        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().position(tracker), 16f);
        scene.overlay().showText(80).text("The Solar Tracker is the first rotation in space: with sunlight above it, it turns at 16 RPM").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(tracker));
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 3, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(1, 2, 2, 3, 2, 2), 16f);
        scene.overlay().showText(90).text("Deep space's sun gives its full 256 stress units, enough for two Mechanical Presses; weaker light gives a share")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(3, 2, 2), Direction.WEST));
        scene.idle(100);

        scene.world().showSection(util.select().position(roof), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().fromTo(1, 2, 2, 3, 2, 2), 0f);
        scene.overlay().showText(90).text("A solid block above it, or a vessel's hull straight overhead, puts it in the dark, and it stops").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(roof));
        scene.idle(100);
        scene.world().hideSection(util.select().position(roof), Direction.UP);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().fromTo(1, 2, 2, 3, 2, 2), 16f);
        scene.idle(10);

        scene.overlay().showText(90).text("Four of them, or one Solar Tracker Mk II at 32 RPM, run an Alternator for the first Forge Energy").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(tracker));
        scene.idle(100);

        // The belt-line playtest of 2026-11-23: a Mixer on a tracker alone stood still and only goggles said why (n1123d-mixer-speed-hint).
        scene.overlay().showText(100).text("A Mechanical Mixer wants 30 RPM: a Large Cogwheel on the shaft driving a small Cogwheel doubles the tracker's 16 to 32")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(3, 2, 2), Direction.WEST));
        scene.idle(110);
    }

    /**
     * Structure {@code ponder/solar_tracker_mk2.nbt}: a Solar Tracker Mk II on a stand turning an Alternator. Its lines are what
     * {@code SolarTrackerGameTests.aMk2TrackerTurnsFasterWithMoreStress} shows, its Fabricator recipe and the config's numbers.
     */
    static void solarTrackerMk2(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("solar_tracker_mk2", "Making Forge Energy with a Solar Tracker Mk II");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos tracker = util.grid().at(1, 2, 2);
        BlockPos alternator = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().position(tracker), 32f);
        scene.overlay().showText(90).text("The Solar Tracker Mk II is made in the Fabricator from a Solar Tracker and a High-Output Solar Sail").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(tracker));
        scene.idle(100);
        scene.overlay().showText(90).text("It follows the same sunlight, at 32 RPM with up to 2,048 stress units in deep space's sun").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(tracker, Direction.WEST));
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 2, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(1, 2, 2, 2, 2, 2), 32f);
        scene.overlay().showText(90).text("That is enough to run one Alternator, which turns its rotation into Forge Energy").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(alternator));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/fabricator.nbt}: a Fabricator, a chest touching it on the east, a Solar Panel touching it on the west and, below it, a
     * hopper into a chest. Its lines are what {@code docs/design/replicator-and-tools.md} ("Fabricator") and the Fabricator's GameTests show: a job
     * takes its items when queued ({@code aFabricatorMakesSticksFromPlanks}), from a chest touching it before the body, and not from one two blocks
     * away ({@code aFabricatorPaysFromAChestTouchingIt}); what it makes goes into output slots that pipes, funnels and hoppers only take from; Forge
     * Energy makes it faster and idle it spends none ({@code forgeEnergyMakesItFaster}); its own recipes also take dust and body energy, each
     * once its milestone is reached ({@code ourOwnRecipeTakesItemsDustAndEnergy}).
     */
    static void fabricator(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fabricator", "Crafting in Space with the Fabricator");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos machine = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().position(machine), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("The Fabricator crafts with no table. Right-click it, pick a recipe and queue it: the items come out of your body when it is queued").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(machine));
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(3, 1, 2, 3, 2, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("A chest touching it pays a job before your body does, and a cancel gives each item back to where it came from. A chest two blocks away is not reached").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(3, 2, 2), Direction.UP));
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(2, 1, 2, 2, 1, 3), Direction.UP);
        scene.idle(15);
        scene.overlay().showText(100).text("It makes one job at a time into its output slots, and hoppers, funnels and pipes only take from them: nothing goes in").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.DOWN));
        scene.idle(110);

        scene.world().showSection(util.select().fromTo(1, 1, 2, 1, 2, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("Forge Energy from any side, such as a Solar Panel, makes it work faster, and an idle Fabricator spends none").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 2, 2)));
        scene.idle(110);

        scene.overlay().showText(100).text("Its own recipes for parts and machines take dust and a little body energy as well, and open as you reach their milestones").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.NORTH));
        scene.idle(110);
        scene.markAsFinished();
    }

    /** Structure {@code ponder/holo_projector.nbt}: a Holo Projector, and an Electrolyzer beside it. */
    static void holoProjector(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("holo_projector", "Showing Words with a Holo Projector");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos projector = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(projector), Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlockEntityNBT(util.select().position(projector), com.voidreclaimer.display.HoloProjectorBlockEntity.class,
                tag -> display(tag, java.util.List.of("Hello from the void")));
        scene.overlay().showText(80).text("A Holo Projector shows up to eight lines of text in the air above it").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(projector));
        scene.idle(90);

        scene.world().showSection(util.select().position(3, 1, 2), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(projector), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick().whileSneaking();
        scene.world().modifyBlockEntityNBT(util.select().position(projector), com.voidreclaimer.display.HoloProjectorBlockEntity.class,
                tag -> display(tag, java.util.List.of("Electrolyzer", "Progress: 40%")));
        scene.overlay().showText(90).text("Sneak-use it with an empty hand to pick a built-in readout, such as the device beside it or the Dyson Sphere").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(projector, Direction.WEST));
        scene.idle(100);

        scene.overlay().showText(80).text("A computer or a Create Display Link can write its lines instead").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(projector));
        scene.idle(90);
    }

    /**
     * Structure {@code ponder/camera_feed.nbt}: a Hull Camera on a casing block, and four Video Screens on a wall facing Ponder's camera, joined here into one 2 by
     * 2 picture (cam-help). Ponder's own level loads no camera feed ({@code CameraFeeds} draws only the player's world), so the screens show
     * their "CAMERA n" text: the scene says what links what, not what a live picture looks like.
     */
    static void cameraFeed(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("camera_feed", "Watching a Hull Camera on a Video Screen");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos camera = util.grid().at(0, 1, 3);
        scene.world().showSection(util.select().position(1, 1, 3), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(camera), Direction.EAST);
        scene.world().modifyBlockEntityNBT(util.select().position(camera), com.voidreclaimer.shipcam.HullCameraBlockEntity.class,
                tag -> tag.putInt("camera_id", 1));
        scene.idle(15);
        scene.overlay().showText(80).text("A Hull Camera looks out from the face it is placed on. Each one has a number of its own").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(camera, Direction.WEST));
        scene.idle(90);

        net.minecraft.world.item.ItemStack card = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.FEED_CARD.get());
        scene.overlay().showControls(util.vector().topOf(camera), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().withItem(card);
        scene.overlay().showText(70).text("Use a Feed Card on the camera to link the card to it").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(camera));
        scene.idle(80);

        BlockPos bottomLeft = util.grid().at(3, 1, 1);
        scene.world().showSection(util.select().position(bottomLeft), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(2, 1, 1, 3, 2, 1).substract(util.select().position(bottomLeft)), Direction.DOWN);
        // Their join, as ScreenJoin leaves it: each screen keeps the joined screen's size and its own column and row, counted from the
        // bottom-left as a viewer sees it (the wall faces north, toward Ponder's camera, so the viewer's right is west).
        for (int x = 2; x <= 3; x++) {
            for (int y = 1; y <= 2; y++) {
                int column = 3 - x, row = y - 1;
                scene.world().modifyBlockEntityNBT(util.select().position(x, y, 1), com.voidreclaimer.shipcam.VideoScreenBlockEntity.class, tag -> {
                    tag.putInt("screen_wide", 2);
                    tag.putInt("screen_high", 2);
                    tag.putInt("screen_column", column);
                    tag.putInt("screen_row", row);
                });
            }
        }
        scene.idle(15);
        scene.overlay().showText(80).text("Video Screens side by side join into one picture, up to 8 wide and 6 high").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 2, 1), Direction.NORTH));
        scene.idle(90);

        scene.overlay().showControls(util.vector().blockSurface(bottomLeft, Direction.NORTH), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().withItem(card);
        scene.world().modifyBlockEntityNBT(util.select().fromTo(2, 1, 1, 3, 2, 1), com.voidreclaimer.shipcam.VideoScreenBlockEntity.class,
                tag -> tag.putInt("screen_feed", 1));
        scene.overlay().showText(100).text("Use the linked card on a screen to show its camera there. The card keeps its camera, so one card sets up many screens")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(bottomLeft, Direction.NORTH));
        scene.idle(110);

        scene.overlay().showText(90).text("With a HUD Link Mk II, the card used on a wall pins a panel of the feed there that only you see").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 1, 3)));
        scene.idle(100);
        scene.markAsFinished();
    }

    /** Structure {@code ponder/terraforming_spire.nbt}: a Spire and its tower's frame, as {@code SpireTower} lays it out. */
    static void terraformingSpire(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("terraforming_spire", "Healing Earth with a Terraforming Spire");
        scene.configureBasePlate(0, 0, 5);
        // Nine high on a 5-wide base: smaller, and a little lower, so the pillars' tops are in view.
        scene.scaleSceneView(0.45f);
        scene.setSceneOffsetY(-1f);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos spire = util.grid().at(2, 1, 0);
        scene.world().showSection(util.select().position(spire), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Terraforming Spire heals ruined Earth, one sector at a time").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(spire));
        scene.idle(90);

        scene.world().showSection(util.select().fromTo(0, 1, 0, 4, 1, 4).substract(util.select().position(spire)), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 2, 0, 4, 9, 4), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("Its tower: a 5 by 5 ring of frame blocks in front of it, with a pillar on each corner, nine high. Sneak-use it to assemble")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(4, 1, 2)));
        scene.idle(100);

        scene.overlay().showText(90).text("A pulse costs an Atmospheric Catalyst Core, Purified Water and Bio-Nutrient Slurry, by hand, funnel or pipe")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(spire, Direction.WEST));
        scene.idle(100);

        scene.overlay().showText(90).text("Right-click it or give it a redstone pulse: a turning shaft at its back charges it, and the cost is paid when it fires")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(spire));
        scene.idle(100);

        scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.GREEN, util.vector().centerOf(2, 1, 2), util.vector().centerOf(2, 1, 2).add(0, 0, 3.5), 60);
        scene.overlay().showText(90).text("A Genesis Pulse then sweeps out over its whole sector, rewriting the ground and the biome as it goes").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 1, 4)));
        scene.idle(100);

        scene.overlay().showText(70).text("Engineer's Goggles show what it holds, and what it is waiting for").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(spire));
        scene.idle(80);
    }

    /** Structure {@code ponder/launch_controller.nbt}: a 15 x 15 ring of Scaffold, its controller in the near side facing in, a motor behind it. */
    static void launchController(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("launch_controller", "Launching to the Dyson Sphere");
        // 15 across and 16 deep with the motor's row: the plate is square, so 16.
        scene.configureBasePlate(0, 0, 16);
        scene.scaleSceneView(0.45f);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos controller = util.grid().at(7, 1, 1);
        scene.world().showSection(util.select().position(controller), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(80).text("The Launch Controller is the heart of the Launch Complex, which fires payloads to the Dyson Sphere").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(controller));
        scene.idle(90);

        // The ring goes up a side at a time.
        scene.world().showSection(util.select().fromTo(0, 1, 1, 14, 1, 1).substract(util.select().position(controller)), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().fromTo(0, 1, 2, 0, 1, 15).add(util.select().fromTo(14, 1, 2, 14, 1, 15)), Direction.DOWN);
        scene.idle(8);
        scene.world().showSection(util.select().fromTo(1, 1, 15, 13, 1, 15), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(90).text("Build a 15 by 15 ring of Scaffold or Portal Frame around an empty pad, the controller in the middle of one side, facing in")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(7, 1, 15)));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(controller), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick().whileSneaking();
        scene.overlay().showText(70).text("Sneak-use the controller to assemble the complex").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(controller));
        scene.idle(80);

        scene.world().showSection(util.select().position(7, 1, 0), Direction.SOUTH);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(7, 1, 0, 7, 1, 1), 64f);
        scene.overlay().showText(90).text("Dyson payloads go in its slots, by hand or funnel, and a turning shaft on its back winds it up to fire them")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(controller, Direction.NORTH));
        scene.idle(100);

        scene.overlay().showBigLine(net.createmod.ponder.api.PonderPalette.OUTPUT, util.vector().centerOf(7, 1, 8), util.vector().centerOf(7, 12, 8), 50);
        scene.overlay().showText(80).text("Each payload it fires goes into the Dyson Sphere overhead").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().centerOf(7, 6, 8));
        scene.idle(90);
    }

    /**
     * Structure {@code ponder/launch_power.nbt}, the rig {@code LaunchPowerGameTests} runs (the owner's row t1126d-launch-power-scene, "Build it"):
     * what turns a Launch Controller. One Solar Tracker Mk II gives 32 RPM and 2,048 SU; the controller wants 64 RPM or more at 32 SU per RPM
     * (2,048 SU at 64), so a Large Cogwheel on the tracker's shaft and a small one meshed diagonally with it turn it twice as fast, the other way,
     * on the controller's back. Straight on the shaft it turns at 32 and winds up nothing. What each text says is the test.
     */
    static void launchPower(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("launch_power", "Powering a Launch Controller with One Solar Tracker Mk II");
        scene.configureBasePlate(0, 0, 5);
        // The controller stands three high at the back and would come up under the title bar: draw the view smaller and lower.
        scene.scaleSceneView(0.8f);
        scene.setSceneOffsetY(-1f);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos tracker = util.grid().at(3, 2, 0);
        BlockPos controller = util.grid().at(4, 3, 2);
        BlockPos large = util.grid().at(3, 2, 1);
        BlockPos small = util.grid().at(4, 3, 1);
        scene.world().showSection(util.select().fromTo(3, 1, 0, 3, 2, 0), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().position(tracker), 32f);
        scene.overlay().showText(100).text("One Solar Tracker Mk II turns at 32 RPM and gives 2,048 SU in deep space's sun")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(tracker));
        scene.idle(110);

        scene.world().showSection(util.select().position(controller), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(120).text("A Launch Controller winds up only from 64 RPM, and asks 32 SU for each RPM: 2,048 SU at 64 RPM, all of one Mk II. Straight on the Mk II's shaft it would turn at 32 and wind up nothing")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(controller));
        scene.idle(130);

        scene.world().showSection(util.select().position(large), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().position(large), 32f);
        scene.overlay().showText(100).text("So the turn is geared up. A Large Cogwheel goes on the tracker's shaft, and turns with it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(large, Direction.WEST));
        scene.idle(110);

        scene.world().showSection(util.select().position(small), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().position(small), -64f);
        scene.world().setKineticSpeed(util.select().position(controller), -64f);
        scene.overlay().showText(120).text("A small Cogwheel meshed with it diagonally, one up and one across, turns twice as fast the other way, on the controller's back: 64 RPM, and the controller winds up")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(small));
        scene.idle(130);
    }

    /** Structure {@code ponder/data_monolith.nbt}: the Monolith's block and its tower of Monolith Stone, the built-in shape, as built. */
    static void dataMonolith(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("data_monolith", "Raising a Data Monolith");
        scene.configureBasePlate(0, 0, 5);
        // 24 blocks tall on a 5-wide base: small, and lowered, so the whole tower is in view.
        scene.scaleSceneView(0.18f);
        scene.setSceneOffsetY(-2f);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos monolith = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(monolith), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("A Data Monolith stands on healed ground, one to a sector, and calls the survivors back").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(monolith));
        scene.idle(90);

        scene.overlay().showText(90).text("Set down, it shows a ghost of its tower. Fill the ghost with Monolith Stone: near one, the Nanite Swarm prints it by itself")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(monolith));
        // The tower goes up as print mode builds it, from the bottom.
        for (int y = 1; y <= 24; y += 3) {
            scene.world().showSection(util.select().fromTo(0, y, 0, 4, Math.min(24, y + 2), 4).substract(util.select().position(monolith)), Direction.DOWN);
            scene.idle(12);
        }
        scene.idle(10);

        scene.world().modifyBlock(monolith, state -> state.setValue(com.voidreclaimer.monolith.MonolithBlock.LIT, true), false);
        scene.overlay().showText(80).text("Once full, it rises and runs on Forge Energy, which any stone of the tower takes").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 4, 0), Direction.NORTH));
        scene.idle(90);

        scene.overlay().showText(90).text("Lit, it builds a village a house at a time, and a villager comes to each finished house").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 24, 2)));
        scene.idle(100);

        scene.overlay().showControls(util.vector().blockSurface(util.grid().at(2, 3, 0), Direction.NORTH), net.createmod.catnip.math.Pointing.RIGHT, 60).rightClick();
        scene.overlay().showText(90).text("Right-click it for its screen: power, trust, houses, and the tributes the village leaves, which funnels can take")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 3, 0), Direction.NORTH));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/gravity_generator.nbt}: a lit Gravity Generator standing on the floor, a Solar Panel west of it and a lever east.
     * Its lines are what {@code GravityGameTests} shows and the config's limit.
     */
    static void gravityGenerator(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("gravity_generator", "Bringing Gravity Back with a Gravity Generator");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos generator = util.grid().at(2, 1, 2);
        BlockPos panel = util.grid().at(1, 1, 2);
        BlockPos lever = util.grid().at(3, 1, 2);
        scene.world().showSection(util.select().position(generator), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("The Gravity Generator brings gravity back in a sphere around it, on any face it is built on")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(generator));
        scene.idle(100);

        scene.world().showSection(util.select().position(panel), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("It runs on Forge Energy, here from a Solar Panel: more for a bigger field and a stronger pull")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(panel));
        scene.idle(100);

        // Items come down onto the floor, as in GravityGameTests.aFloorFieldBringsThingsDownAndLetsGoWhenOff.
        scene.world().createItemEntity(util.vector().centerOf(1, 4, 3), Vec3.ZERO,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT));
        scene.world().createItemEntity(util.vector().centerOf(3, 4, 1), Vec3.ZERO,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE));
        scene.idle(10);
        scene.overlay().showText(100).text("On a floor it pulls flat onto that face: items, XP, mobs and players come down, and a body stands and walks there")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 0, 3)));
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(generator), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(110).text("Right-click it for its screen: pull toward itself or onto its face, a sphere or a box, its size up to 64 blocks by default, and a strength from -100 to 100 percent")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(generator));
        scene.idle(120);
        scene.overlay().showText(90).text("Pulling toward itself it draws things in from every side, and a negative strength pushes them away instead")
                .placeNearTarget().pointAt(util.vector().centerOf(generator));
        scene.idle(100);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(generator, state -> state.setValue(com.voidreclaimer.station.GravityGeneratorBlock.LIT, false)
                .setValue(com.voidreclaimer.station.GravityGeneratorBlock.POWERED, true), false);
        scene.overlay().showText(80).text("A redstone signal switches it off, and it lets go of what it held")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(90);
        scene.overlay().showText(80).text("Built into a vessel, its field moves and turns with it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(generator));
        scene.idle(90);
    }

    /** Structure {@code ponder/station.nbt}: a Station Core in a ring of casing, a Docking Clamp facing east with a lever, and a small ship off east. */
    static void station(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("station", "Building a Station and Docking at It");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos core = util.grid().at(1, 1, 2);
        BlockPos clamp = util.grid().at(2, 1, 2);
        BlockPos lever = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().fromTo(0, 1, 1, 2, 1, 3).substract(util.select().position(clamp)), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(core), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick().whileSneaking();
        scene.overlay().showText(90).text("A Station Core is the heart of a station. Build it into a hull and sneak-use it: everything connected becomes one floating station")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(core));
        scene.idle(100);

        scene.overlay().showText(80).text("Right-click it to open the station's chest. The Replicator works faster near it").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(core, Direction.WEST));
        scene.idle(90);

        scene.overlay().showText(80).text("A Backup Core aboard brings you back wherever the station has gone").placeNearTarget()
                .pointAt(util.vector().topOf(core));
        scene.idle(90);

        // The drones' home: plans.md, helper drones' "battery" and "going home" (helper.coreRange, helper.homeBelow).
        scene.overlay().showText(80).text("Helper Drones near it charge, and a drone running low flies home to it, as to a Charging Pad")
                .placeNearTarget().pointAt(util.vector().topOf(core));
        scene.idle(90);

        scene.world().showSection(util.select().position(clamp), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(70).text("Build a Docking Clamp into it, its face outward").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(clamp, Direction.EAST));
        scene.idle(80);

        var ship = scene.world().showIndependentSection(util.select().fromTo(4, 1, 2, 4, 1, 3), Direction.WEST);
        scene.idle(15);
        scene.world().moveSection(ship, new net.minecraft.world.phys.Vec3(-1, 0, 0), 20);
        scene.idle(25);
        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.overlay().showText(90).text("A vessel touching its face, level and square, docks while the clamp is powered, or after a sneak-use. It joins the station and moves with it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(100);

        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(10);
        scene.world().moveSection(ship, new net.minecraft.world.phys.Vec3(1, 0, 0), 20);
        scene.overlay().showText(70).text("Power off, or sneak-use again, and it goes free as its own vessel").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(clamp, Direction.EAST));
        scene.idle(80);
    }

    /**
     * Structure {@code ponder/dock_fill.nbt}: a Docking Clamp with a tank and a pump behind it and a battery beside it, and a small vessel at its
     * face with a tank and a battery of its own. Its lines are what {@code DockFillGameTests}, {@code DockChargeGameTests} and
     * {@code DockUnloadGameTests} show. Ponder pumps nothing, so the scene moves the fluid from tank to tank itself.
     */
    static void dockFill(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("dock_fill", "Filling and Emptying a Docked Vessel");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos clamp = util.grid().at(2, 1, 2);
        BlockPos pump = util.grid().at(1, 1, 2);
        BlockPos stationTank = util.grid().at(0, 1, 2);
        BlockPos stationBattery = util.grid().at(2, 1, 0);
        BlockPos vesselTank = util.grid().at(3, 2, 2);
        Selection drive = util.select().fromTo(0, 2, 2, 1, 2, 2);
        pour(scene, null, stationTank, 8000);
        scene.world().showSection(util.select().position(clamp), Direction.DOWN);
        scene.idle(5);
        ElementLink<WorldSectionElement> vessel = scene.world().showIndependentSection(util.select().fromTo(3, 1, 2, 4, 2, 3), Direction.DOWN);
        scene.world().moveSection(vessel, new Vec3(1.5, 0, 0), 0);
        scene.idle(20);
        scene.world().moveSection(vessel, new Vec3(-1.5, 0, 0), 30);
        scene.idle(35);
        scene.overlay().showText(90).text("A Docking Clamp, a Docking Collar and a Hangar Cradle each fill and charge the vessel they hold")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(clamp));
        scene.idle(100);

        scene.world().showSection(util.select().position(stationTank).add(util.select().position(pump)), Direction.EAST);
        scene.idle(5);
        scene.world().showSection(drive, Direction.DOWN);
        scene.idle(10);
        turnPumps(scene, util.select().position(pump), drive);
        scene.overlay().showText(100).text("What a pump pushes into the clamp goes into the vessel's own tanks, wherever they stand aboard")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(vesselTank, Direction.WEST));
        for (int i = 0; i < 8; i++) {
            pour(scene, stationTank, vesselTank, 1000);
            scene.idle(10);
        }
        scene.idle(30);

        scene.world().showSection(util.select().fromTo(stationBattery, util.grid().at(2, 1, 1)), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(90).text("Power from a cable goes in the same way, into the vessel's batteries first")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 1, 1)));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(clamp), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.simibubi.create.AllItems.WRENCH.get()));
        scene.idle(10);
        scene.overlay().showText(90).text("Use a wrench on it to turn it round: now it gives out what the vessel's tanks and batteries hold")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(clamp));
        scene.idle(100);

        scene.world().modifyBlock(pump, state -> state.setValue(com.simibubi.create.content.fluids.pump.PumpBlock.FACING, Direction.WEST), false);
        scene.overlay().showText(100).text("Turn the pump round too, and it draws the vessel's tanks empty. The wrench again turns the clamp back")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(pump));
        for (int i = 0; i < 8; i++) {
            pour(scene, vesselTank, stationTank, 1000);
            scene.idle(10);
        }
        scene.idle(30);

        scene.overlay().showControls(util.vector().topOf(clamp), net.createmod.catnip.math.Pointing.DOWN, 60)
                .withItem(new net.minecraft.world.item.ItemStack(com.simibubi.create.AllItems.GOGGLES.get()));
        scene.idle(10);
        scene.overlay().showText(90).text("Engineer's Goggles show what crosses and how fast, and how much of it the vessel has")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(clamp));
        scene.idle(100);
        scene.markAsFinished();
    }

    /** Moves {@code amount} mB of propellant from one Fluid Tank to another, or into {@code to} from nowhere. */
    private static void pour(CreateSceneBuilder scene, @org.jetbrains.annotations.Nullable BlockPos from, BlockPos to, int amount) {
        var tank = com.simibubi.create.content.fluids.tank.FluidTankBlockEntity.class;
        var execute = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        if (from != null) {
            scene.world().modifyBlockEntity(from, tank, entity -> entity.getTankInventory().drain(amount, execute));
        }
        scene.world().modifyBlockEntity(to, tank, entity -> entity.getTankInventory().fill(
                new net.neoforged.neoforge.fluids.FluidStack(com.voidreclaimer.registry.ModFluids.NEBULITE_PROPELLANT.source().get(), amount), execute));
    }

    /**
     * Structure {@code ponder/hangar_cradle.nbt}: a pad of nine Hangar Cradles, a comparator west of it pointing away to a Hull Lamp, a lever
     * north of it and a small ship over it. Its lines are "Hangar bays" in {@code docs/design/ships-and-stations.md}.
     */
    static void hangarCradle(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("hangar_cradle", "Parking a Vessel on Hangar Cradles");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        Selection pad = util.select().fromTo(2, 1, 1, 4, 1, 3);
        BlockPos front = util.grid().at(2, 1, 1);
        BlockPos comparator = util.grid().at(1, 1, 2);
        BlockPos lamp = util.grid().at(0, 1, 2);
        BlockPos lever = util.grid().at(3, 1, 0);
        for (int x = 2; x <= 4; x++) {
            scene.world().showSection(util.select().fromTo(x, 1, 1, x, 1, 3), Direction.DOWN);
            scene.idle(5);
        }
        scene.idle(5);
        scene.overlay().showText(90).text("Lay Hangar Cradles in a full rectangle, inside a big vessel or a station, and they are one pad")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(front));
        scene.idle(100);

        ElementLink<WorldSectionElement> ship = scene.world().showIndependentSection(util.select().fromTo(2, 5, 1, 4, 6, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80).text("A smaller vessel that stops over it, level and square, is drawn down onto it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().of(2, 4, 2.5));
        padLight(scene, pad, HangarCradleBlock.Light.MOVING);
        scene.world().moveSection(ship, new Vec3(0, -3, 0), 50);
        scene.idle(50);
        padLight(scene, pad, HangarCradleBlock.Light.PARKED);
        scene.idle(40);
        scene.overlay().showText(90).text("Parked, it is held there and moves with whatever the pad is built into")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().of(2, 2.5, 2.5));
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(lamp, comparator), Direction.EAST);
        scene.idle(10);
        lampAt(scene, util, comparator, lamp, true);
        scene.overlay().showText(110).text("A comparator reads about half while a vessel comes or goes, and full while one is parked: use it for a lamp, or for the hangar's doors")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(comparator));
        scene.idle(120);

        scene.overlay().showControls(util.vector().topOf(front), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick();
        scene.idle(10);
        padLight(scene, pad, HangarCradleBlock.Light.MOVING);
        scene.world().moveSection(ship, new Vec3(0, 3, 0), 50);
        scene.overlay().showText(90).text("Use the pad with empty hands, or hold a flight key at the parked vessel's Helm, and it is let go")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(front));
        scene.idle(50);
        scene.world().hideIndependentSection(ship, Direction.UP);
        scene.idle(10);
        padLight(scene, pad, HangarCradleBlock.Light.EMPTY);
        lampAt(scene, util, comparator, lamp, false);
        scene.idle(40);

        scene.world().showSection(util.select().position(lever), Direction.SOUTH);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        padLight(scene, pad, HangarCradleBlock.Light.OFF);
        scene.overlay().showText(110).text("A redstone signal at any cradle switches the whole pad off, so point the comparator away from it. A parked vessel stays parked")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(120);
    }

    private static void padLight(CreateSceneBuilder scene, Selection pad, HangarCradleBlock.Light light) {
        scene.world().modifyBlocks(pad, state -> state.setValue(HangarCradleBlock.LIGHT, light), false);
    }

    private static void lampAt(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos comparator, BlockPos lamp, boolean lit) {
        scene.world().modifyBlock(comparator, state -> state.setValue(net.minecraft.world.level.block.ComparatorBlock.POWERED, lit), false);
        scene.world().modifyBlock(lamp, state -> state.setValue(com.voidreclaimer.hull.ShipLightBlock.LIT, lit), false);
    }

    /**
     * Structure {@code ponder/jump_drive.nbt}: a small vessel with a Helm at its bow, a Jump Drive amidships and two Ion Thrusters astern, facing
     * west on a base plate of 7 by 7. The jump is the vessel gone from one end of the plate and there at the other.
     */
    static void jumpDrive(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("jump_drive", "Jumping a Vessel with a Jump Drive");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos drive = util.grid().at(5, 3, 3);
        BlockPos helm = util.grid().at(4, 3, 3);
        Selection hull = util.select().fromTo(4, 2, 2, 6, 3, 4);
        ElementLink<WorldSectionElement> ship = scene.world().showIndependentSection(hull, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("A Jump Drive moves its vessel, and everything aboard, to a place far off in deep space")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(drive));
        scene.idle(100);

        scene.overlay().showText(110).text("It charges on Forge Energy. A heavier vessel and a longer way take more, and the drives aboard one vessel add their charge together")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(drive));
        scene.idle(120);

        scene.overlay().showControls(util.vector().topOf(drive), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(120).text("Right-click it for the places it can reach: stations and Relays you have been near, your own Backup Cores, and spots you marked from the list")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(drive, Direction.NORTH));
        scene.idle(130);

        scene.overlay().showText(90).text("Sit at the Helm to jump: press %1$s there for the same list, and click a place to start the drive",
                        boundKeys(ModKeyMappings.JUMP_LIST)).attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(helm));
        scene.idle(100);

        scene.effects().indicateSuccess(drive);
        scene.idle(30);
        scene.effects().indicateSuccess(drive);
        scene.idle(30);
        scene.world().moveSection(ship, new Vec3(-4, 0, 0), 0);
        scene.effects().indicateSuccess(drive.west(4));
        scene.overlay().showText(100).text("A few seconds later the vessel is there, in a clear spot, turned and moving as it was")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(drive.west(4)));
        scene.idle(110);

        scene.overlay().showText(100).text("No jump starts or ends in a black hole's pull, and none starts while a clamp or a tug holds something")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(drive.west(4)));
        scene.idle(110);
    }

    /**
     * Structure {@code ponder/matter_extractor.nbt}: the 3 by 3 by 3 casing of Scaffold with Portal Frame at its corners, the Matter Extractor in the
     * middle of its north face, and a Hull Battery with a Wired Conduit up to it.
     */
    static void matterExtractor(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("matter_extractor", "Drawing Matter from a Black Hole");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos extractor = util.grid().at(2, 2, 1);
        Vec3 face = util.vector().blockSurface(extractor, Direction.NORTH);
        for (int z = 3; z >= 1; z--) {
            scene.world().showSection(util.select().fromTo(1, 1, z, 3, 3, z), Direction.DOWN);
            scene.idle(8);
        }
        scene.idle(10);
        scene.overlay().showText(120).text("Build a cube of Scaffold or Portal Frame, 3 blocks a side and filled in the middle, with the Matter Extractor in the centre of one face")
                .attachKeyFrame().placeNearTarget().pointAt(face);
        scene.idle(130);

        scene.overlay().showControls(face, net.createmod.catnip.math.Pointing.RIGHT, 50).rightClick().whileSneaking();
        scene.idle(10);
        scene.effects().indicateSuccess(extractor);
        scene.overlay().showText(90).text("Sneak and right-click the extractor with an empty hand to form it, or to be told which block is missing")
                .attachKeyFrame().placeNearTarget().pointAt(face);
        scene.idle(100);

        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 2, 0), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(80).text("It runs on Forge Energy, and works slower on less than it needs")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 1, 0), Direction.NORTH));
        scene.idle(90);

        scene.overlay().showText(120).text("It must be aboard a vessel in orbit round a black hole, or a station its Station Anchor holds near one. In orbit it draws more")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 3, 2)));
        scene.idle(130);
        scene.overlay().showText(110).text("The nearer the black hole, the more it draws, right up to where the pull breaks hull blocks")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 3, 2)));
        scene.idle(120);

        scene.overlay().showControls(util.vector().topOf(util.grid().at(2, 3, 2)), net.createmod.catnip.math.Pointing.DOWN, 90)
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.EXOTIC_MATTER.get()));
        scene.overlay().showText(110).text("Right-click it for what it drew: materials, and dust a Fabricator can use. When it is full it waits until you empty it")
                .attachKeyFrame().placeNearTarget().pointAt(face);
        scene.idle(120);
    }

    /**
     * Structure {@code ponder/mag_clamp.nbt}: a small vessel with a Mag Clamp facing east and a lever that switches it, and a wreck's hull two
     * blocks before its face. Its lines are "The Mag Clamp and the Helm's holds" in {@code docs/design/ships-and-stations.md}.
     */
    static void magClamp(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("mag_clamp", "Pulling a Vessel in with a Mag Clamp");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos clamp = util.grid().at(1, 2, 2);
        Selection lever = util.select().position(0, 3, 2);
        ElementLink<WorldSectionElement> ship = scene.world().showIndependentSection(util.select().fromTo(0, 2, 1, 1, 3, 3), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("Build a Mag Clamp into a vessel or a station, its face outward")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(clamp));
        scene.idle(90);

        ElementLink<WorldSectionElement> wreck = scene.world().showIndependentSection(util.select().fromTo(4, 2, 1, 4, 3, 3), Direction.WEST);
        scene.idle(20);
        scene.world().toggleRedstonePower(lever);
        scene.effects().indicateRedstone(util.grid().at(0, 3, 2));
        scene.overlay().showText(100).text("Switch it on with redstone, a computer or %1$s at the Helm. It pulls in a vessel up to four blocks before its face, on Forge Energy",
                        boundKeys(ModKeyMappings.TOGGLE_MAG_CLAMPS)).attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(clamp, Direction.EAST));
        scene.idle(30);
        scene.world().moveSection(wreck, new Vec3(-2, 0, 0), 50);
        scene.idle(80);

        scene.effects().indicateSuccess(clamp);
        scene.overlay().showText(90).text("Once they touch it locks. The two move as one, and holding takes no energy")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(clamp));
        scene.idle(20);
        Vec3 along = new Vec3(0, 0.75, 0);
        scene.world().moveSection(ship, along, 30);
        scene.world().moveSection(wreck, along, 30);
        scene.idle(40);
        scene.world().moveSection(ship, along.scale(-1), 30);
        scene.world().moveSection(wreck, along.scale(-1), 30);
        scene.idle(40);

        scene.world().toggleRedstonePower(lever);
        scene.effects().indicateRedstone(util.grid().at(0, 3, 2));
        scene.world().moveSection(wreck, new Vec3(1.5, 0, 0), 80);
        scene.overlay().showText(80).text("Switched off, it lets go, and the other drifts on as it was")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(clamp, Direction.EAST));
        scene.idle(90);
    }

    /**
     * Structure {@code ponder/repair_bay.nbt}: a Repair Bay's frame of five a side with its block on the front edge, a chest on that and a Dust
     * Tank behind it, and a small ship with a hull plate that is taken away until the bay puts it back. Its lines are "The Repair Bay" in
     * {@code docs/design/ships-and-stations.md}.
     */
    static void repairBay(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("repair_bay", "Mending a Vessel in a Repair Bay");
        scene.configureBasePlate(0, 0, 5);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos bay = util.grid().at(2, 1, 0);
        BlockPos chest = util.grid().at(2, 2, 0);
        BlockPos tank = util.grid().at(2, 1, 1);
        BlockPos cracked = util.grid().at(2, 3, 1);
        BlockPos lost = util.grid().at(1, 3, 2);
        Selection vessel = util.select().fromTo(1, 3, 1, 3, 4, 3);
        scene.world().setBlock(lost, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
        Selection stores = util.select().position(chest).add(util.select().position(tank));
        for (int y = 1; y <= 5; y++) {
            scene.world().showSection(util.select().fromTo(0, y, 0, 4, y, 4).substract(vessel).substract(stores), Direction.DOWN);
            scene.idle(4);
        }
        scene.idle(10);
        scene.overlay().showText(110).text("Put a Repair Bay on one edge of a box and build Repair Bay Frame along all 12 edges, from 3 to 256 blocks a side")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(bay, Direction.NORTH));
        scene.idle(120);

        scene.overlay().showControls(util.vector().blockSurface(bay, Direction.NORTH), net.createmod.catnip.math.Pointing.RIGHT, 50).rightClick();
        scene.effects().indicateSuccess(bay);
        scene.overlay().showText(90).text("The bay forms when the edges close. Use it with empty hands to see whether it has, and why not")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(bay, Direction.NORTH));
        scene.idle(100);

        scene.world().showSection(stores, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("It pays from the storage and Dust Tanks beside it, and runs on Forge Energy")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(chest, Direction.NORTH));
        scene.idle(100);

        ElementLink<WorldSectionElement> ship = scene.world().showIndependentSection(vessel, Direction.DOWN);
        scene.world().moveSection(ship, new Vec3(0, 4, 0), 0);
        for (int i = 0; i < 6; i++) {
            scene.world().incrementBlockBreakingProgress(cracked);
        }
        scene.idle(15);
        scene.world().moveSection(ship, new Vec3(0, -4, 0), 50);
        scene.overlay().showText(90).text("Fly a damaged vessel slowly in, until all of it is inside, and the bay holds it still")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().centerOf(1, 5, 0));
        scene.idle(100);

        scene.overlay().showText(110).text("It mends cracked blocks with dust, and puts back lost ones from the storage")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(lost, Direction.WEST));
        scene.idle(30);
        for (int i = 0; i < 4; i++) {
            scene.world().incrementBlockBreakingProgress(cracked);
        }
        scene.world().restoreBlocks(util.select().position(cracked));
        scene.effects().indicateSuccess(cracked);
        scene.idle(25);
        scene.world().restoreBlocks(util.select().position(lost));
        scene.effects().indicateSuccess(lost);
        scene.idle(65);

        scene.world().moveSection(ship, new Vec3(0, 4, 0), 60);
        scene.overlay().showText(110).text("When the work is done it lets the vessel go. A flight key held at the Helm, or Let go on the bay's screen, frees it sooner")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(bay, Direction.NORTH));
        scene.idle(120);
    }

    /**
     * Structure {@code ponder/artificial_mass.nbt}: a lit Gravity Generator on the floor, and above it a small vessel, a deck of casing with
     * two lit Artificial Mass blocks and a lever between them. Its lines are what {@code MassPullGameTests} shows and "Artificial Mass" in
     * {@code docs/design/world-and-dust.md}.
     */
    static void artificialMass(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("artificial_mass", "Pulling a Vessel by Gravity with Artificial Mass");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos generator = util.grid().at(2, 1, 2);
        BlockPos lever = util.grid().at(2, 5, 2);
        scene.world().showSection(util.select().position(generator), Direction.DOWN);
        var vessel = scene.world().showIndependentSection(util.select().fromTo(1, 4, 1, 3, 5, 3).substract(util.select().position(lever)),
                Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("An Artificial Mass block gives the vessel it is built into something for gravity fields to pull on: a vessel without one is never pulled")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 5, 2)));
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(util.grid().at(3, 5, 2)), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick();
        scene.overlay().showText(100).text("Right-click it to set its mass from 0 to 1. It runs on Forge Energy, more for more mass, and has mass only while it runs")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(3, 5, 2)));
        scene.idle(110);

        scene.world().moveSection(vessel, new Vec3(0, -1, 0), 40);
        scene.overlay().showText(110).text("Every field that reaches a running block pulls its vessel by it: a Gravity Generator's, a big asteroid's or a Dense Core's. A pull off the centre of mass turns the vessel")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(generator));
        scene.idle(120);

        scene.world().showSectionAndMerge(util.select().position(lever), Direction.DOWN, vessel);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        for (BlockPos mass : new BlockPos[] {util.grid().at(1, 5, 2), util.grid().at(3, 5, 2)}) {
            scene.world().modifyBlock(mass, state -> state.setValue(com.voidreclaimer.station.ArtificialMassBlock.LIT, false)
                    .setValue(com.voidreclaimer.station.ArtificialMassBlock.POWERED, true), false);
        }
        scene.world().moveSection(vessel, new Vec3(0, -0.5, 0), 20);
        scene.overlay().showText(90).text("A redstone signal switches it off: the pull stops, and the vessel drifts on at the speed it had")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 5, 2)).add(0, -1.5, 0));
        scene.idle(100);
        scene.overlay().showText(90).text("A vessel's own Gravity Generator pulling its own mass blocks is a gravity drive: nothing pushes back")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(generator));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/asteroid_tug.nbt}: a small vessel with an Asteroid Tug at its bow facing a rock of six asteroid blocks. Its
     * lines are what {@code AsteroidTugGameTests} shows (the grab, the carry, no mining while held, letting go, a clamp anchoring it, too big
     * a rock left as it is) and the config's limit.
     */
    static void asteroidTug(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("asteroid_tug", "Towing a Rock with an Asteroid Tug");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos tug = util.grid().at(2, 1, 2);
        var vessel = scene.world().showIndependentSection(util.select().fromTo(2, 1, 1, 4, 2, 3), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Asteroid Tug is built into a vessel, its face toward the rock it will tow").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(tug, Direction.UP));
        scene.idle(90);

        var rock = scene.world().showIndependentSection(util.select().fromTo(0, 1, 1, 1, 1, 3), Direction.EAST);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(tug), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick().whileSneaking();
        scene.overlay().showText(100).text("Redstone, a sneak-use or a computer makes it grab the rock its face touches: all of it joined face to face becomes a vessel it holds")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(tug, Direction.WEST));
        scene.idle(110);

        net.minecraft.world.phys.Vec3 up = new net.minecraft.world.phys.Vec3(0, 1, 0);
        scene.world().moveSection(vessel, up, 30);
        scene.world().moveSection(rock, up, 30);
        scene.idle(35);
        scene.overlay().showText(90).text("The vessel carries it and feels its mass, and no drill can mine it while it is held").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 2, 2)));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(util.grid().at(2, 2, 2)), net.createmod.catnip.math.Pointing.DOWN, 50).rightClick().whileSneaking();
        scene.idle(10);
        scene.world().moveSection(vessel, up.scale(-1), 30);
        scene.idle(35);
        scene.overlay().showText(100).text("Let go, the rock stays a vessel of its own and drifts as it was. A Docking Clamp can anchor it to a station as blocks")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 2, 2)));
        scene.idle(110);

        scene.overlay().showText(80).text("A rock bigger than its limit, 500 blocks by default, stays as it is").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(tug, Direction.UP));
        scene.idle(90);
    }

    /**
     * Structure {@code ponder/station_anchor.nbt}: a Station Anchor in a ring of casing with a Solar Panel on it, and a two-block vessel off
     * to the east that the scene bumps into the platform. Its lines are what {@code StationAnchorGameTests}, {@code AnchorChestGameTests},
     * {@code AnchorHoldGameTests} and {@code AnchorScreenGameTests} show.
     */
    static void stationAnchor(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("station_anchor", "Holding a First Station Still with a Station Anchor");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos anchor = util.grid().at(1, 1, 2);
        BlockPos panel = util.grid().at(1, 2, 2);
        var station = scene.world().showIndependentSection(util.select().fromTo(0, 1, 1, 2, 1, 3), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showControls(util.vector().topOf(anchor), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick().whileSneaking();
        scene.overlay().showText(100).text("The Station Anchor is a small station heart. Build it into a platform and sneak-use it: the blocks connected to it become one floating station")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(anchor));
        scene.idle(110);

        scene.overlay().showText(90).text("Right-click it for its chest and its screen. The chest gains slots as the station grows, and the Replicator works faster near it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(anchor, Direction.WEST));
        scene.idle(100);

        var power = scene.world().showIndependentSection(util.select().position(panel), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("It runs on Forge Energy, taken in on any face, here from a Solar Panel. Charged, with its hold switched on, it holds its station still")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(panel));
        scene.idle(110);

        var vessel = scene.world().showIndependentSection(util.select().fromTo(4, 1, 2, 4, 1, 3), Direction.DOWN);
        scene.idle(15);
        scene.world().moveSection(vessel, new Vec3(-1, 0, 0), 10);
        scene.idle(15);
        scene.overlay().showText(100).text("Every hit is paid for from its reserve, four times as much for one twice as fast, and a steady push bit by bit")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.EAST));
        scene.idle(110);
        scene.world().moveSection(vessel, new Vec3(1, 0, 0), 20);
        scene.idle(20);
        scene.world().hideIndependentSection(vessel, Direction.UP);
        scene.world().hideIndependentSection(power, Direction.UP);
        scene.idle(15);

        Vec3 drift = new Vec3(0, 0.5, 0);
        scene.world().moveSection(station, drift, 60);
        scene.overlay().showText(100).text("Empty, it lets go and the station drifts. Charged again, it takes hold on its own where it is, and its owner is warned when it runs low and when it runs out")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(anchor).add(drift));
        scene.idle(110);
    }

    /** Structure {@code ponder/helm.nbt}: a small ship, a Helm facing north on its deck, Ion Thrusters at the stern and a Gyroscope under it. */
    static void helm(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("helm", "Flying a Vessel from the Helm");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos helm = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().fromTo(1, 1, 1, 3, 1, 4), Direction.DOWN);
        scene.idle(15);
        scene.world().showSection(util.select().position(helm), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Helm is a vessel's pilot's chair. Build it in facing the way the vessel's nose should point").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(helm));
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(helm), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(90).text("Right-click to sit. The mouse turns the vessel, %1$s%2$s%3$s%4$s and %5$s/%6$s move it, and %7$s/%8$s roll",
                        boundKeys(mc().options.keyUp, mc().options.keyLeft, mc().options.keyDown, mc().options.keyRight,
                                mc().options.keyJump, mc().options.keyShift, ModKeyMappings.ROLL_LEFT, ModKeyMappings.ROLL_RIGHT)).attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(helm, Direction.WEST));
        scene.idle(100);

        scene.overlay().showText(90).text("It flies through the vessel's thrusters, and turns with its Gyroscopes and its jets off the centre of mass").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(3, 1, 4), Direction.SOUTH));
        scene.idle(100);

        scene.overlay().showText(90).text("Hold %1$s to look around without turning the vessel, and press %2$s to get up",
                        boundKeys(ModKeyMappings.FREE_LOOK, ModKeyMappings.LEAVE_SEAT)).attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(helm));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/blueprint_printer.nbt}: a Blueprint Printer with a chest beside it and a lever on it, and the helm's small ship
     * as the schematic deployed beside it, which the scene shows a block at a time, the deck first.
     */
    static void blueprintPrinter(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("blueprint_printer", "Printing a Blueprint");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos printer = util.grid().at(0, 1, 2);
        BlockPos chest = util.grid().at(0, 1, 3);
        BlockPos lever = util.grid().at(0, 2, 2);
        BlockPos helm = util.grid().at(3, 2, 2);
        scene.world().showSection(util.select().position(printer), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Blueprint Printer prints a deployed schematic by itself: a blueprint saved from a vessel, or any Create schematic")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(printer));
        scene.idle(90);

        // The deployed schematic's box: the ship's deck, its Helm and the thrusters behind it.
        var deployed = new net.minecraft.world.phys.AABB(2, 1, 1, 5, 3, 5);
        scene.overlay().chaseBoundingBoxOutline(net.createmod.ponder.api.PonderPalette.BLUE, deployed, deployed, 290);
        scene.overlay().showControls(util.vector().topOf(printer), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(com.simibubi.create.AllItems.SCHEMATIC.asStack());
        scene.overlay().showText(90).text("Right-click it with the deployed schematic to load it. Sneak-use it with an empty hand to take it back").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(printer, Direction.WEST));
        scene.idle(100);

        scene.world().showSection(util.select().position(chest), Direction.DOWN);
        scene.idle(10);
        scene.overlay().showText(90).text("It pays for each block as Create's Schematicannon does, from the storage touching it, and spends Forge Energy on each")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(chest));
        scene.idle(100);

        scene.overlay().showText(100).text("It prints one block at a time, the lowest first, within its reach").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(4, 1, 1)));
        for (int z = 1; z <= 3; z++) {
            for (int x = 2; x <= 4; x++) {
                scene.world().showSection(util.select().position(x, 1, z), Direction.DOWN);
                scene.idle(5);
            }
        }
        scene.world().showSection(util.select().position(2, 1, 4), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(4, 1, 4), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(helm), Direction.DOWN);
        scene.idle(45);

        scene.world().showSection(util.select().position(lever), Direction.DOWN);
        scene.idle(10);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.overlay().showText(90).text("A redstone signal or a computer pauses it. Goggles, or a right-click with an empty hand, say what it waits for").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(lever));
        scene.idle(100);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(10);

        scene.overlay().showText(90).text("It prints in open space only, not aboard a vessel and not onto one. Once it is printed, assemble the vessel as any other")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(helm));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/shield_pylon.nbt}: a pylon's base, 8 of its 60 layers, with a Receiver's shaft and a slurry pipe in the near tunnels; the
     * pipe's pump stands outside the stone under its tank, turned by a cogwheel beside it.
     */
    static void shieldPylon(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("shield_pylon", "Charging a Shield Pylon");
        scene.configureBasePlate(0, 0, 10);
        scene.scaleSceneView(0.55f);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos pylon = util.grid().at(5, 1, 5);
        Selection shaft = util.select().fromTo(0, 1, 5, 4, 1, 5);
        Selection pipe = util.select().fromTo(5, 1, 0, 5, 1, 4).add(util.select().fromTo(5, 2, 0, 6, 3, 0));
        scene.world().showSection(util.select().position(pylon), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("A Shield Pylon stands in one of the planet's corner sectors, once every sector is healed and a Data Monolith stands")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(pylon));
        scene.idle(100);

        for (int y = 1; y <= 8; y += 2) {
            scene.world().showSection(util.select().fromTo(1, y, 1, 9, y + 1, 9).substract(util.select().position(pylon)).substract(shaft).substract(pipe), Direction.DOWN);
            scene.idle(12);
        }
        scene.overlay().showText(100).text("Set down, it shows a ghost to fill with Pylon Stone. It narrows as it rises, 60 blocks in all: only its base is shown here")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 8, 1)));
        scene.idle(110);

        scene.world().showSection(shaft, Direction.EAST);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(0, 1, 5, 5, 1, 5), 128f);
        scene.overlay().showText(100).text("A tunnel runs in from each side at the bottom. A shaft down the two along the way it faces charges it, and only a Quantum Receiver's does")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(0, 1, 5)));
        scene.idle(110);

        scene.world().showSection(pipe, Direction.SOUTH);
        scene.idle(10);
        turnPumps(scene, util.select().position(5, 2, 0), util.select().fromTo(6, 2, 0, 6, 3, 0));
        scene.overlay().showText(100).text("Pipe Bio-Nutrient Slurry down one of the other two, and give it Shield Cells by hand or a funnel on any of its stones")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(5, 2, 0), Direction.NORTH));
        scene.idle(110);

        scene.overlay().showText(90).text("With all four pylons charged, a right-click on one, or the Monolith's screen, raises the Climate Shield")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 8, 1)));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/hull_battery.nbt}: a run of five Wired Hull Plates, a Solar Panel on its far end, a Hull Battery on its middle and two
     * Hull Lamps on its near end, dark, for the scene to light; a stone over the panel for the scene to show.
     */
    static void hullBattery(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("hull_battery", "Storing a Vessel's Power in a Hull Battery");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos panel = util.grid().at(4, 2, 2);
        BlockPos battery = util.grid().at(2, 2, 2);
        BlockPos roof = util.grid().at(4, 3, 2);
        Selection lamps = util.select().fromTo(0, 2, 2, 1, 2, 2);
        scene.world().showSection(util.select().fromTo(0, 1, 2, 4, 1, 2), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("Wired Hull Plates carry Forge Energy through a hull: each evens out with the plates it touches and hands power to what is beside it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(2, 1, 2)));
        scene.idle(100);

        scene.world().showSection(util.select().position(panel), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(lamps, Direction.DOWN);
        scene.idle(15);
        for (int x = 0; x <= 1; x++) {
            scene.world().modifyBlock(util.grid().at(x, 2, 2), state -> state.setValue(com.voidreclaimer.hull.ShipLightBlock.LIT, true), false);
        }
        scene.overlay().showText(90).text("A Solar Panel on one end fills the run, and the Hull Lamps on it light").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(0, 2, 2)));
        scene.idle(100);

        scene.world().showSection(util.select().position(battery), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("A Hull Battery stores 100,000 FE. On a run it evens out by how full each is, so it charges while the run is fuller")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(battery));
        scene.idle(100);
        scene.overlay().showText(90).text("Each plate serves the next plates and the lamps first and its batteries last, so an empty battery takes only what they leave")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(battery, Direction.WEST));
        scene.idle(100);

        scene.world().showSection(util.select().position(roof), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(90).text("With the panel in the dark, the run empties and the battery feeds it, so the lamps stay lit while it holds a charge")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(roof));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(battery), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick();
        scene.overlay().showText(70).text("Right-click it, or wear Engineer's Goggles, to read its charge").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(battery, Direction.NORTH));
        scene.idle(80);
    }

    /**
     * Structure {@code ponder/iris_hatch.nbt}: a wall of casing across x 2 framing a three-by-three Iris Hatch, and a lever on the wall. Its
     * lines are what {@code HullGameTests.aSixteenBySixteenIrisClearsForAShuttle} shows and "Done, PR 8 (Iris Hatch)" in
     * {@code docs/design/ships-and-stations.md}. Ponder runs no door logic, so the scene writes each segment's place in the iris and its
     * saved openness into its block entity, a step a tick, eased as {@code DoorGroups.between} eases it.
     */
    static void irisHatch(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("iris_hatch", "Building an Iris from Iris Hatch Segments");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        Selection iris = util.select().fromTo(2, 1, 1, 2, 3, 3);
        BlockPos lever = util.grid().at(1, 2, 0);
        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 4, 4).substract(iris), Direction.DOWN);
        scene.idle(10);
        for (int up = 0; up < 3; up++) {
            for (int across = 0; across < 3; across++) {
                scene.world().showSection(util.select().position(2, 1 + up, 1 + across), Direction.WEST);
                scene.idle(4);
            }
        }
        // Each segment learns its place in the three-by-three; the lowest, leftmost one draws the whole iris.
        for (int up = 0; up < 3; up++) {
            for (int across = 0; across < 3; across++) {
                int a = across;
                int u = up;
                scene.world().modifyBlockEntityNBT(util.select().position(2, 1 + up, 1 + across), com.voidreclaimer.hull.IrisHatchBlockEntity.class,
                        tag -> {
                            tag.putInt("width", 3);
                            tag.putInt("height", 3);
                            tag.putInt("across", a);
                            tag.putInt("up", u);
                            tag.putBoolean("drawer", a == 0 && u == 0);
                        });
            }
        }
        scene.idle(10);
        BlockPos middle = util.grid().at(2, 2, 2);
        scene.overlay().showText(100).text("Iris Hatch segments lying across the same way are one iris, a square or a rectangle of up to 16 by 16")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(middle, Direction.WEST));
        scene.idle(110);

        scene.overlay().showControls(util.vector().blockSurface(util.grid().at(2, 1, 1), Direction.WEST), net.createmod.catnip.math.Pointing.RIGHT, 40)
                .rightClick();
        scene.idle(10);
        turnIris(scene, iris, 0f, 1f, 20);
        scene.overlay().showText(100).text("Opening, a round hole grows from its middle as eight blades turn and draw back")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(middle, Direction.WEST));
        scene.idle(110);
        scene.overlay().showText(90).text("Fully open, the circle reaches the corners and the whole square is clear for a shuttle")
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 3, 3), Direction.WEST));
        scene.idle(100);
        turnIris(scene, iris, 1f, 0f, 20);
        scene.idle(20);

        scene.world().showSection(util.select().position(lever), Direction.EAST);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(5);
        turnIris(scene, iris, 0f, 1f, 20);
        scene.overlay().showText(100).text("A hand or redstone works it as it does a Sliding Hatch: a signal at any segment holds the whole iris open")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(lever, Direction.WEST));
        scene.idle(110);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(5);
        turnIris(scene, iris, 1f, 0f, 20);
        scene.idle(20);

        turnIris(scene, iris, 0f, 0.5f, 12);
        scene.overlay().showText(110).text("A computer can open it partway and set its speed. Half open, the middle lets things through and the corners stay shut")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(middle, Direction.WEST));
        scene.idle(120);
    }

    /** Turns an iris's segments from {@code from} to {@code to} open over {@code steps} ticks, eased at both ends. */
    private static void turnIris(CreateSceneBuilder scene, Selection iris, float from, float to, int steps) {
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            float openness = from + (to - from) * t * t * (3 - 2 * t);
            scene.world().modifyBlockEntityNBT(iris, com.voidreclaimer.hull.IrisHatchBlockEntity.class, tag -> {
                tag.putFloat("from", openness);
                tag.putFloat("target", openness);
            });
            scene.idle(1);
        }
    }

    /**
     * Structure {@code ponder/sliding_hatch.nbt}: a wall of casing across x 2 with a door of four Sliding Hatches, two wide and two high,
     * sliding south into the casing beside them, and a lever on the wall. Its lines are what {@code HullGameTests.slidingHatchesJoinIntoOneDoor}
     * shows and "Done, PR 7 (Sliding Hatch)" and "Door groups" in {@code docs/design/ships-and-stations.md}. Ponder runs no door logic, so the
     * scene moves the panels by their block entities' saved openness, a step a tick, eased as {@code DoorGroups.between} eases them.
     */
    static void slidingHatch(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("sliding_hatch", "Building a Door from Sliding Hatches");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        Selection door = util.select().fromTo(2, 1, 1, 2, 2, 2);
        BlockPos lever = util.grid().at(1, 2, 0);
        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 3, 4).substract(door), Direction.DOWN);
        scene.idle(10);
        for (BlockPos hatch : new BlockPos[] {util.grid().at(2, 1, 1), util.grid().at(2, 1, 2), util.grid().at(2, 2, 1), util.grid().at(2, 2, 2)}) {
            scene.world().showSection(util.select().position(hatch), Direction.WEST);
            scene.idle(5);
        }
        scene.idle(5);
        scene.overlay().showText(100).text("Touching Sliding Hatches that lie the same way and slide the same way are one door, up to 16 by 16, that opens and shuts as one")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 2, 2), Direction.WEST));
        scene.idle(110);
        scene.overlay().showText(80).text("A hatch placed beside a door takes that door's slide, so a door grows a block at a time")
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 1, 1), Direction.WEST));
        scene.idle(90);

        scene.overlay().showControls(util.vector().blockSurface(util.grid().at(2, 1, 1), Direction.WEST), net.createmod.catnip.math.Pointing.RIGHT, 40)
                .rightClick();
        scene.idle(10);
        slideDoor(scene, door, 0f, 1f);
        scene.overlay().showText(100).text("A hand opens or shuts the whole door: every panel slides the door's whole width, into the wall beside it")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 2, 3), Direction.WEST));
        scene.idle(110);
        scene.overlay().showText(90).text("Open, its blocks are empty and a vessel flies through. A wider door takes longer to open")
                .placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 1, 2), Direction.WEST));
        scene.idle(100);
        scene.overlay().showControls(util.vector().blockSurface(util.grid().at(2, 1, 1), Direction.WEST), net.createmod.catnip.math.Pointing.RIGHT, 30)
                .rightClick();
        scene.idle(10);
        slideDoor(scene, door, 1f, 0f);
        scene.idle(20);

        scene.world().showSection(util.select().position(lever), Direction.EAST);
        scene.idle(15);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(5);
        slideDoor(scene, door, 0f, 1f);
        scene.overlay().showText(100).text("A redstone signal at any of its blocks holds the whole door open, even against a computer, and it shuts when the last signal goes")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(lever, Direction.WEST));
        scene.idle(110);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.idle(5);
        slideDoor(scene, door, 1f, 0f);
        scene.idle(20);

        slideDoor(scene, door, 0f, 0.5f);
        scene.overlay().showText(100).text("A computer can send a door partway and set its speed, from a quarter to four times the usual")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 2, 2), Direction.WEST));
        scene.idle(110);
    }

    /** Slides a two-wide door's panels from {@code from} to {@code to} open over 14 ticks, eased at both ends. */
    private static void slideDoor(CreateSceneBuilder scene, Selection door, float from, float to) {
        int steps = 14;
        for (int i = 1; i <= steps; i++) {
            float t = (float) i / steps;
            float openness = from + (to - from) * t * t * (3 - 2 * t);
            scene.world().modifyBlockEntityNBT(door, com.voidreclaimer.hull.SlidingHatchBlockEntity.class, tag -> {
                tag.putInt("travel", 2);
                tag.putFloat("from", openness);
                tag.putFloat("target", openness);
            });
            scene.idle(1);
        }
    }

    /** Structure {@code ponder/heater.nbt}, the heated mixer rig with our Heater: what our mixed parts are made on. */
    static void mixing(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("mixing", "Mixing Parts in a Basin");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        BlockPos heater = util.grid().at(2, 1, 2);
        BlockPos basin = util.grid().at(2, 2, 2);
        scene.world().showSection(util.select().position(basin), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(1, 4, 2, 2, 5, 2), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().fromTo(1, 4, 2, 2, 5, 2), 64f);
        scene.overlay().showText(80).text("Carbon Paste, Silicon-Carbide Slurry and Doped Silicon Ingots are mixed in a Basin under a Mechanical Mixer").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(basin));
        scene.idle(90);

        scene.world().showSection(util.select().position(heater), Direction.UP);
        scene.idle(10);
        scene.world().modifyBlock(heater, state -> state.setValue(com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HEAT_LEVEL,
                com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel.KINDLED), false);
        scene.overlay().showText(90).text("Some need heat, and a few need it superheated: a Heater under the Basin gives both, with no Blaze").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(heater, Direction.WEST));
        scene.idle(100);

        scene.overlay().showText(80).text("Our fluids, such as Purified Water and Nebulite Propellant, are mixed the same way. JEI shows each recipe and its heat")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(basin));
        scene.idle(90);
    }

    /** Structure {@code ponder/assembly.nbt}, the assembly rig: a belt under a Deployer, a Press and a Spout. */
    static void assembly(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("assembly", "Making Parts by Sequenced Assembly");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        Selection belt = util.select().fromTo(0, 1, 2, 4, 1, 3);
        Selection machines = util.select().fromTo(0, 3, 2, 3, 3, 2);
        scene.world().showSection(belt, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(machines, Direction.DOWN);
        scene.idle(10);
        // The speeds the blocks turn at in the world: a motor facing north scrolled up turns at a negative speed, and so does the belt
        // it runs east, under the machines (a belt along x with a positive speed runs west).
        scene.world().setKineticSpeed(belt, -32f);
        scene.world().setKineticSpeed(machines, 64f);
        scene.overlay().showText(80).text("Some of our parts, such as the Zero-G Precision Frame, are made by Create's Sequenced Assembly").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 1, 2)));
        scene.idle(90);

        scene.overlay().showText(90).text("The part rides the belt under a Deployer, a Mechanical Press and a Spout, which each do their step in the order its recipe says")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(2, 3, 2), Direction.WEST));
        scene.idle(100);

        scene.overlay().showText(90).text("Send it round again as many times as the recipe asks. JEI shows each part's steps and loops").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().topOf(util.grid().at(3, 1, 2)));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/assembly_line.nbt}: the one-pass line the showcase's assembly exhibit builds from the Zero-G Precision Frame's recipe, a
     * machine for each step of both its loops, which the {@code factory_run_assembly} GameTest runs.
     */
    static void assemblyLine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("assembly_line", "Making a Part in One Pass");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(5);

        Selection belt = util.select().fromTo(0, 1, 2, 8, 1, 3);
        Selection machines = util.select().fromTo(0, 3, 2, 6, 3, 2);
        scene.world().showSection(belt, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(machines, Direction.DOWN);
        scene.idle(10);
        // As in the world: the belt's motor faces north, so scrolled up it turns at a negative speed, which runs a belt along x east.
        scene.world().setKineticSpeed(belt, -32f);
        scene.world().setKineticSpeed(machines, 64f);
        scene.overlay().showText(90).text("A line with a machine for each step, in the recipe's order, makes a part in one pass, with no belt back to the start")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(3, 3, 2)));
        scene.idle(100);

        scene.overlay().showText(90).text("The Zero-G Precision Frame's recipe loops twice: a Deployer adds Graphite, another a Micro-Alloy Sheet, then a Press, and again")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(1, 3, 2), Direction.NORTH));
        scene.idle(100);

        scene.overlay().showControls(util.vector().topOf(util.grid().at(1, 3, 2)), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.HIGH_PURITY_GRAPHITE.get()));
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(2, 3, 2)), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.MICRO_ALLOY_SHEET.get()));
        scene.overlay().showText(90).text("Give each Deployer its part, put a Micro-Alloy Sheet on the start of the belt, and the frame comes off on the Depot")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(8, 1, 2)));
        scene.idle(100);
    }

    /**
     * Structure {@code ponder/payload_line.nbt}: the belt line of the 2026-11-23 playtest, which turned a Micro-Alloy Sheet into a launched
     * satellite with no hand on it (the owner's answer of that day, row n1123d-payload-line-blueprint). Fourteen stations over one belt, in
     * the order of the frame's recipe and then the payload's, three Solar Trackers in the row at its head (the first eight machines ask 640 SU
     * at 16 RPM and one tracker gives 256; replay finding 70, row n1126d-head-tracker-short) and one after each Spout, the belt's own tracker
     * in front of its start with a pair of Cogwheels turning it round (a tracker turns one way, and on the belt's shaft it would run the belt back;
     * replay finding 71, row n1126d-belt-runs-one-way), and a funnel at the belt's end against a block of the launch ring.
     * {@code PayloadLineGameTests} runs the structure, so the scene says what the game does.
     */
    static void payloadLine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("payload_line", "Making Swarm Satellite Payloads on One Belt");
        // The line is 21 long and 5 deep: the plate's square is set back so its middle is the line's, and the view is drawn small.
        scene.configureBasePlate(0, -8, 21);
        scene.scaleSceneView(0.38f);
        scene.showBasePlate();
        scene.idle(5);

        Selection belt = util.select().fromTo(0, 1, 2, 19, 1, 2);
        Selection tracker = util.select().position(1, 1, 0);
        Selection cogs = util.select().fromTo(0, 1, 1, 1, 1, 1);
        Selection machines = util.select().fromTo(0, 3, 2, 18, 3, 2);
        Selection end = util.select().fromTo(19, 2, 2, 20, 2, 2);
        scene.world().showSection(belt, Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(cogs.copy().add(tracker), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(machines, Direction.DOWN);
        scene.idle(10);
        // As in the world: the belt's tracker turns one way (+16 about z), its cogwheel on the same shaft with it, and the second cogwheel the
        // other way, which is the belt's shaft: a negative speed runs a belt along x east.
        scene.world().setKineticSpeed(tracker, 16f);
        scene.world().setKineticSpeed(util.select().position(1, 1, 1), 16f);
        scene.world().setKineticSpeed(util.select().position(0, 1, 1), -16f);
        scene.world().setKineticSpeed(belt, -16f);
        scene.world().setKineticSpeed(machines, 16f);
        scene.overlay().showText(100).text("One belt makes a Swarm Satellite Payload from a Micro-Alloy Sheet with no hand on it: a machine for each step of both recipes, in order")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(10, 3, 2)));
        scene.idle(110);

        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.GREEN, "frame", util.select().fromTo(3, 3, 2, 8, 3, 2), 100);
        scene.overlay().showText(100).text("First the Zero-G Precision Frame: a Deployer with Graphite, a Deployer with a Micro-Alloy Sheet and a Press, twice over")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(5, 3, 2), Direction.NORTH));
        scene.idle(110);

        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.BLUE, "payload", util.select().fromTo(9, 3, 2, 18, 3, 2), 110);
        scene.overlay().showText(110)
                .text("Then the payload: a Deployer with a Carbon Composite Plate, a Deployer with a High-Efficiency Solar Cell, a Spout of Liquid Silicon and a Press, twice over")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(13, 3, 2), Direction.NORTH));
        scene.idle(120);

        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.OUTPUT, "head", util.select().fromTo(0, 3, 2, 2, 3, 2), 110);
        scene.overlay().showText(110).text("At the head stand three Solar Trackers, not one: the first eight machines, six Deployers and two Presses, ask 640 SU at 16 RPM, and a tracker gives 256")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 3, 2)));
        scene.idle(120);

        scene.overlay().showText(100).text("A Spout turns no shaft, so the machines after each Spout want a Solar Tracker of their own, and a long row wants more than one")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(12, 3, 2)));
        scene.idle(110);

        scene.overlay().showControls(util.vector().topOf(util.grid().at(9, 3, 2)), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.CARBON_COMPOSITE_PLATE.get()));
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(11, 3, 2)), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModFluids.LIQUID_SILICON.bucket().get()));
        scene.idle(10);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(0, 1, 2)), net.createmod.catnip.math.Pointing.DOWN, 40).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.MICRO_ALLOY_SHEET.get()));
        scene.overlay().showText(100).text("Hand each Deployer a stack of its part and each Spout a bucket of Liquid Silicon, then click Micro-Alloy Sheets onto the start of the belt")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(0, 1, 2)));
        scene.idle(110);

        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.OUTPUT, "drive", util.select().fromTo(0, 1, 0, 1, 1, 1), 110);
        scene.overlay().showText(110).text("The belt has a Solar Tracker of its own, and a tracker turns one way only: straight on the belt's shaft it would run the belt back, so a pair of Cogwheels turns it round")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(1, 1, 0)));
        scene.idle(120);

        scene.world().showSection(end, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(110).text("A funnel over the belt's end, against a block of the launch ring, sends each payload on to the Launch Controller: run the belt one block below the pad. The belt runs up to the ring, with the funnel over its last block and its mouth back along the belt: a belt laid along the ring, with funnels on the ring, loads nothing")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(19, 2, 2), Direction.WEST));
        scene.idle(120);
    }

    /**
     * Structure {@code ponder/belt_end.nbt}: what catches the items at a belt's end (the replay of 2026-11-27, findings 78 and 81; the owner's
     * answer of that day, row {@code n1127a-belt-end-catch}: "Build it", a Ponder scene). A first belt line in deep space loses all it makes:
     * off the end the items hang loose. The scene shows the two shapes that fail, a chest past the end and a funnel in the cell past the end,
     * then the one that works, a funnel over the belt's last block on a chest one block up. What each text says is a test of
     * {@code BeltEndCatchGameTests}. The scene moves its items itself ({@link #ride}): a belt loaded from a structure with no saved data
     * carries nothing in Ponder's level.
     */
    static void beltEnd(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("belt_end", "Catching What a Belt Carries");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(5);

        Selection belt = util.select().fromTo(0, 1, 2, 2, 1, 2);
        Selection motor = util.select().position(0, 1, 3);
        BlockPos past = util.grid().at(3, 1, 2);
        BlockPos behind = util.grid().at(4, 1, 2);
        BlockPos funnel = util.grid().at(2, 2, 2);
        BlockPos chest = util.grid().at(3, 2, 2);
        net.minecraft.world.item.ItemStack graphite = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.HIGH_PURITY_GRAPHITE.get());
        // On the belt's top, over the middle of its first block and of its last. A belt along x with a negative speed runs east, as its
        // motor behind the start turns it in the world, two blocks in 30 ticks at this speed.
        Vec3 start = new Vec3(0.5, 1.0 + 13.0 / 16.0, 2.5);
        Vec3 end = new Vec3(2.5, 1.0 + 13.0 / 16.0, 2.5);
        scene.world().showSection(belt.copy().add(motor), Direction.DOWN);
        scene.idle(10);
        scene.world().setKineticSpeed(belt.copy().add(motor), -32f);
        scene.world().showSection(util.select().position(past), Direction.DOWN);
        scene.idle(15);

        ElementLink<EntityElement> loose = onBelt(scene, start, graphite);
        ride(scene, loose, start, end, 30);
        // Off the end it goes on, up over the chest, and hangs.
        ride(scene, loose, end, new Vec3(3.4, 2.5, 2.5), 25);
        scene.overlay().showText(100).text("Nothing falls in zero-G, so a chest past a belt's end catches nothing: what the belt carries leaves its end and hangs loose")
                .attachKeyFrame().pointAt(util.vector().topOf(past));
        ride(scene, loose, new Vec3(3.4, 2.5, 2.5), new Vec3(3.7, 2.9, 2.5), 110);

        scene.world().modifyEntity(loose, net.minecraft.world.entity.Entity::discard);
        scene.world().setBlock(past, com.simibubi.create.AllBlocks.ANDESITE_FUNNEL.getDefaultState()
                .setValue(com.simibubi.create.content.logistics.funnel.FunnelBlock.FACING, Direction.WEST)
                .setValue(com.simibubi.create.content.logistics.funnel.FunnelBlock.EXTRACTING, false), true);
        scene.world().showSection(util.select().position(behind), Direction.WEST);
        scene.idle(15);
        ElementLink<EntityElement> waiting = onBelt(scene, start, graphite);
        ride(scene, waiting, start, end, 30);
        scene.overlay().showText(100).text("A funnel in the cell past the end, its mouth to the belt, takes nothing either: the item waits on the belt's end and holds back all that comes after it")
                .attachKeyFrame().pointAt(util.vector().blockSurface(past, Direction.WEST));
        scene.idle(110);

        scene.world().modifyEntity(waiting, net.minecraft.world.entity.Entity::discard);
        scene.world().hideSection(util.select().fromTo(3, 1, 2, 4, 1, 2), Direction.UP);
        scene.idle(20);
        // The block the chest is set on: a rock in play, since a chest needs a face to be set against.
        scene.world().setBlock(past, net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState(), false);
        scene.world().setBlock(behind, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), false);
        scene.world().showSection(util.select().position(past), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(chest), Direction.DOWN);
        scene.idle(5);
        scene.world().showSection(util.select().position(funnel), Direction.DOWN);
        scene.idle(15);
        Vec3 mouth = new Vec3(2.2, end.y, 2.5);
        ElementLink<EntityElement> caught = onBelt(scene, start, graphite);
        ride(scene, caught, start, mouth, 26);
        scene.world().modifyEntity(caught, net.minecraft.world.entity.Entity::discard);
        scene.world().flapFunnel(funnel, false);
        scene.overlay().showText(110).text("What works is a funnel over the belt's last block, its mouth back along the belt, on a chest one block up past the end. All the belt carries goes into the chest")
                .attachKeyFrame().pointAt(util.vector().blockSurface(funnel, Direction.WEST));
        scene.idle(20);
        for (int more = 0; more < 2; more++) {
            ElementLink<EntityElement> next = onBelt(scene, start, graphite);
            ride(scene, next, start, mouth, 26);
            scene.world().modifyEntity(next, net.minecraft.world.entity.Entity::discard);
            scene.world().flapFunnel(funnel, false);
            scene.idle(20);
        }

        scene.overlay().showText(110).text("A click on a chest opens it, so sneak-use the funnel on the chest's face over the belt. In flight the sneak key is also thrust down, and it sets the block all the same")
                .attachKeyFrame().pointAt(util.vector().blockSurface(chest, Direction.WEST));
        scene.idle(120);
    }

    /** An item lying at {@code at}, which stays where the scene puts it: Ponder's level has gravity, and deep space has none. */
    private static ElementLink<EntityElement> onBelt(CreateSceneBuilder scene, Vec3 at, net.minecraft.world.item.ItemStack stack) {
        ElementLink<EntityElement> link = scene.world().createItemEntity(at, Vec3.ZERO, stack.copy());
        scene.world().modifyEntity(link, entity -> entity.setNoGravity(true));
        return link;
    }

    /** The item at {@code link} carried in a straight line from {@code from} to {@code to} over {@code ticks} ticks, a step a tick, as {@link #fly} moves a drone. */
    private static void ride(CreateSceneBuilder scene, ElementLink<EntityElement> link, Vec3 from, Vec3 to, int ticks) {
        for (int i = 1; i <= ticks; i++) {
            Vec3 at = from.lerp(to, (double) i / ticks);
            scene.world().modifyEntity(link, entity -> {
                entity.setPos(at.x, at.y, at.z);
                entity.setDeltaMovement(Vec3.ZERO);
            });
            scene.idle(1);
        }
    }

    /**
     * Structure {@code ponder/truss_line.nbt}: the truss line of the 2026-11-23 playtest's fifth and sixth legs (the owner's answer of that
     * day, row n1123j-truss-scene). The truss's recipe three times over on a belt of its own, a Solar Tracker in the row at its head and
     * after each Spout; the Frames' one-pass line on a second belt in front, five blocks clear; and behind, one block up, a Fluid Tank, a Mechanical Pump and
     * a pipe run with a branch down into each Spout, clear of the trackers. Nothing in it runs, as in the payload line's scene.
     */
    static void trussLine(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("truss_line", "Making Dyson Shell Truss Modules on Two Belts");
        // 18 long and 7 deep: the plate's square is set back so its middle is the lines', and the view is drawn small.
        scene.configureBasePlate(0, -6, 18);
        scene.scaleSceneView(0.42f);
        scene.showBasePlate();
        scene.idle(5);

        Selection belt = util.select().fromTo(0, 1, 5, 16, 1, 6);
        Selection machines = util.select().fromTo(0, 3, 5, 15, 3, 5);
        Selection end = util.select().fromTo(16, 2, 5, 17, 2, 5);
        Selection frameBelt = util.select().fromTo(0, 1, 0, 8, 1, 1);
        Selection frameMachines = util.select().fromTo(0, 3, 0, 6, 3, 0);
        Selection feed = util.select().fromTo(0, 4, 6, 13, 5, 6).add(util.select().position(3, 4, 5)).add(util.select().position(8, 4, 5))
                .add(util.select().position(13, 4, 5));
        scene.world().showSection(belt, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(machines, Direction.DOWN);
        scene.idle(10);
        // As in the payload line: the belt's motor faces north, so a negative speed runs the belt east, under the machines.
        scene.world().setKineticSpeed(belt, -32f);
        scene.world().setKineticSpeed(machines, 16f);
        scene.overlay().showText(110).text("A Dyson Shell Truss Module takes three rounds of four steps. With a Solar Tracker after each Spout that is fifteen stations, so it wants a belt of its own")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(8, 3, 5)));
        scene.idle(120);

        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.GREEN, "round1", util.select().fromTo(1, 3, 5, 5, 3, 5), 110);
        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.BLUE, "round2", util.select().fromTo(6, 3, 5, 10, 3, 5), 110);
        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.GREEN, "round3", util.select().fromTo(11, 3, 5, 15, 3, 5), 110);
        scene.overlay().showText(110).text("Each round: a Deployer with a Thermal Shielding Tile, a Deployer with a Micro-Alloy Sheet, a Spout of Coolant Fluid and a Press")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(3, 3, 5), Direction.NORTH));
        scene.idle(120);

        scene.world().showSection(frameBelt, Direction.DOWN);
        scene.world().showSection(frameMachines, Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(frameBelt, -32f);
        scene.world().setKineticSpeed(frameMachines, 16f);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(0, 1, 5)), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModMaterials.ZERO_G_PRECISION_FRAME.get()));
        scene.overlay().showText(110).text("The Zero-G Precision Frames are made on a second belt. Take each off its Depot and click it onto the start of the truss belt")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(8, 1, 0)));
        scene.idle(120);

        scene.overlay().showText(110).text("An empty Deployer or Spout holds whatever comes under it, so the whole line stands still when one runs out, and a Spout holds only one bucket")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(8, 3, 5)));
        scene.idle(120);

        scene.world().showSection(feed, Direction.DOWN);
        scene.idle(15);
        // A pump meshes with the cogwheel over it as a small cogwheel does, so it turns the other way.
        scene.world().setKineticSpeed(util.select().fromTo(1, 5, 6, 2, 5, 6), 16f);
        scene.world().setKineticSpeed(util.select().position(1, 4, 6), -16f);
        scene.overlay().showControls(util.vector().topOf(util.grid().at(0, 4, 6)), net.createmod.catnip.math.Pointing.DOWN, 60).rightClick()
                .withItem(new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModFluids.COOLANT_FLUID.bucket().get()));
        scene.overlay().showText(120).text("For a long run, pipe Coolant Fluid to all three Spouts: one Mechanical Pump on a Solar Tracker of its own feeds them from a Fluid Tank, filled by bucket")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(1, 4, 6), Direction.NORTH));
        scene.idle(130);

        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.RED, "tracker1", util.select().position(4, 3, 5), 110);
        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.RED, "tracker2", util.select().position(9, 3, 5), 110);
        scene.overlay().showOutline(net.createmod.ponder.api.PonderPalette.RED, "tracker3", util.select().position(14, 3, 5), 110);
        scene.overlay().showText(110).text("Lay the pipe beside the Solar Trackers and never over one: a block above a tracker costs it light, and the machines it turns stop")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().topOf(util.grid().at(9, 3, 5)));
        scene.idle(120);

        scene.world().showSection(end, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(100).text("A funnel over the belt's end, against a block of the launch ring, sends each truss on to the Launch Controller")
                .attachKeyFrame().placeNearTarget().pointAt(util.vector().blockSurface(util.grid().at(16, 2, 5), Direction.WEST));
        scene.idle(110);
    }

    /**
     * A projector's saved display, showing {@code lines}, facing the way the projector does: a display that turns to the camera turns to the
     * player's, which in a scene is not the one looking.
     */
    private static void display(net.minecraft.nbt.CompoundTag tag, java.util.List<String> lines) {
        var shown = com.voidreclaimer.display.HoloDisplay.EMPTY.withTexts(lines);
        var fixed = new com.voidreclaimer.display.HoloDisplay(shown.lines(), shown.color(), shown.mode(), shown.source(), 2.5f, 1f, false,
                shown.subject(), shown.progress());
        com.voidreclaimer.display.HoloDisplay.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, fixed).result().ifPresent(saved -> tag.put("display", saved));
    }
}
