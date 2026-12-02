package com.voidreclaimer.client.render;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.SingleAxisRotatingVisual;
import dev.engine_room.flywheel.api.visual.SectionTrackedVisual;
import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.instance.FlatLit;
import dev.engine_room.flywheel.lib.model.Models;
import net.minecraft.core.Direction;

/**
 * A machine's turning shaft under Flywheel, which turns it on the graphics card the way it turns Create's own shafts, so a machine in view costs
 * the frame nothing. {@link MachineRotorRenderer} draws it only where Flywheel does not: its backend off, or a level it cannot draw in (a Ponder
 * scene). The model runs north to south, so it is turned from south to the machine's axis. It takes the light outside the machine's brighter end
 * ({@link MachineRotorLight}), as the renderer does, and hears of light changes in the sections of both ends as well as its own.
 */
public class MachineRotorVisual<T extends KineticBlockEntity> extends SingleAxisRotatingVisual<T> {
    public MachineRotorVisual(VisualizationContext context, T machine, float partialTick) {
        super(context, machine, partialTick, Direction.SOUTH, Models.partial(MachineRotorRenderer.ROTOR));
    }

    @Override
    public void setSectionCollector(SectionTrackedVisual.SectionCollector collector) {
        lightSections = collector;
        collector.sections(MachineRotorLight.sections(pos, rotationAxis()));
    }

    @Override
    public void updateLight(float partialTick) {
        FlatLit.relight(MachineRotorLight.of(blockEntity), rotatingModel);
    }
}
