package com.voidreclaimer.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.voidreclaimer.compat.cc.SkyReadings;
import com.voidreclaimer.dyson.DysonSphereData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A Create Display Link source for the Sky Sensor: the dust cloud around it, the weather of its dimension (calm, or its name and the
 * seconds until it starts or ends), the Dyson Sphere's tier and how much of its shell is built, one line each ({@link SkyReadings#lines}),
 * the same facts its computer peripheral tells. No power and no computer needed.
 */
public final class SkyDisplaySource extends DisplaySource {
    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        BlockPos pos = context.getSourcePos();
        List<String> lines = SkyReadings.lines(SkyReadings.sampleAt(context.level(), pos), SkyReadings.weatherOf(context.level()),
                DysonSphereData.of(context.level()));
        List<MutableComponent> text = new ArrayList<>(lines.size());
        for (String line : lines) {
            text.add(Component.literal(line));
        }
        return text;
    }

    /** Once a second: a weather warning counts down in seconds. */
    @Override
    public int getPassiveRefreshTicks() {
        return 20;
    }
}
