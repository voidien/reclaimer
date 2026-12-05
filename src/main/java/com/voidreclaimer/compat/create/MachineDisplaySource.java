package com.voidreclaimer.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import com.voidreclaimer.api.holo.HoloReadout;
import com.voidreclaimer.control.BlockReadouts;
import com.voidreclaimer.display.ReadoutKinds;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;

/**
 * A Create Display Link source for one of our machines: the lines the Holo Projector's own readout for it shows, so a board says what a
 * machine is doing (the owner approved Display Link sources with the CC list, "a machine's progress, the Helm's state" the next steps).
 * The Helm gives its speed, heading, thrusters, fuel and energy; a Chemical or Ion Thruster its throttle, force and supply; a Cloud Siphon
 * its density and power; an Electrolyzer, a Spinner and a Launch Controller their cycle or wind-up; a Terraforming Spire its pulses; a
 * Backup Core its charges. Which blocks offer it is the block tag {@code void_reclaimer:display_machines}. No power and no computer needed.
 *
 * <p>The kind that reads a block is its entry in the block data map {@code void_reclaimer:readout} ({@link BlockReadouts}), the same
 * the Control Panel's rows read: ours map each machine of the tag to the kind of its own block entity. A block with no entry (a pack's,
 * or one whose entry names no kind) reads as before the map: the eight machine kinds are tried in turn with the block pinned
 * ({@link ReadoutKinds#lines}), so a kind reads only its own block entity there and the one that fits gives the lines. A block that
 * reads nothing says so in one line.
 */
public final class MachineDisplaySource extends DisplaySource {
    /** The built-in readout kinds that read one machine, tried in this order for a block with no entry. Clock, cloud and Dyson stay out. */
    private static final List<Supplier<? extends HoloReadout<?>>> MACHINE_KINDS = List.of(ReadoutKinds.HELM, ReadoutKinds.THRUSTER,
            ReadoutKinds.SIPHON, ReadoutKinds.ELECTROLYZER, ReadoutKinds.SPINNER, ReadoutKinds.LAUNCH, ReadoutKinds.SPIRE, ReadoutKinds.BACKUP_CORE);

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        List<String> lines = lines(context.level(), context.getSourcePos());
        if (lines.isEmpty()) {
            return List.of(Component.translatable("void_reclaimer.display_source.machine.none"));
        }
        List<MutableComponent> text = new ArrayList<>(lines.size());
        for (String line : lines) {
            text.add(Component.literal(line));
        }
        return text;
    }

    private static List<String> lines(Level level, BlockPos pos) {
        if (BlockReadouts.kind(level, pos) != null) {
            return BlockReadouts.lines(level, pos);
        }
        for (Supplier<? extends HoloReadout<?>> kind : MACHINE_KINDS) {
            List<String> lines = ReadoutKinds.lines(kind.get(), level, pos, pos);
            if (!lines.isEmpty()) {
                return lines;
            }
        }
        return List.of();
    }

    /** Once a second: a cycle's percentage and a thruster's throttle move while a machine works. */
    @Override
    public int getPassiveRefreshTicks() {
        return 20;
    }
}
