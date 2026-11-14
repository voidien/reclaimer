package com.voidreclaimer.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.voidreclaimer.display.ReadoutKinds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A Create Display Link source for a block with a Forge Energy buffer or a tank: its name, then {@code Energy x / y FE} and the tank's
 * fluid and amount, the same lines a Holo Projector pinned to the block shows ({@link ReadoutKinds#DEVICE}). Which blocks offer it is
 * the block tag {@code void_reclaimer:display_readable}. A block that stores neither gives one line saying so.
 */
public final class DeviceDisplaySource extends DisplaySource {
    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        BlockPos pos = context.getSourcePos();
        List<String> lines = ReadoutKinds.lines(ReadoutKinds.DEVICE.get(), context.level(), pos, pos);
        if (lines.isEmpty()) {
            return List.of(Component.translatable("void_reclaimer.display_source.device.none"));
        }
        List<MutableComponent> text = new ArrayList<>(lines.size());
        for (String line : lines) {
            text.add(Component.literal(line));
        }
        return text;
    }

    /** Once a second: the numbers move while a machine works. */
    @Override
    public int getPassiveRefreshTicks() {
        return 20;
    }
}
