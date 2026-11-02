package com.voidreclaimer.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** How our machines are used, as Ponder scenes. Amounts and speeds are config values, so the words say what happens and not how much. */
final class MachineScenes {
    private MachineScenes() {}

    /** Structure {@code ponder/electrolyzer.nbt}: a motor and shaft from the west, a tank to the south for water, one to the north for gas. */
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
        scene.idle(10);
        scene.overlay().showText(60).text("Pipes fill it with Water").attachKeyFrame().placeNearTarget()
                .pointAt(util.vector().blockSurface(machine, Direction.SOUTH));
        scene.idle(70);

        scene.overlay().showText(70).text("Each cycle splits the Water into Oxygen Gas and twice as much Hydrogen Gas").placeNearTarget()
                .pointAt(util.vector().topOf(machine));
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(2, 1, 0, 2, 1, 1), Direction.SOUTH);
        scene.idle(10);
        scene.overlay().showText(70).text("Pipes draw the gases off. If they aren't drawn off, it stops when it is full").attachKeyFrame()
                .placeNearTarget().pointAt(util.vector().blockSurface(machine, Direction.NORTH));
        scene.idle(80);
        scene.markAsFinished();
    }
}
