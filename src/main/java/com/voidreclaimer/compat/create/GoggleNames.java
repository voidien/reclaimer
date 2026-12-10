package com.voidreclaimer.compat.create;

import com.voidreclaimer.machine.MachineGoggles;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * A block's own name in Create's goggle tooltip (names-goggles, the Control Panel plan's PR 25): the first line of every goggle block of
 * ours, "Name: ..." when the block has a name of its own, nothing when it has none. The name lives on the server ({@code control/BlockNames});
 * the client asks for it and remembers it ({@code client/ClientBlockNames}), which {@code VoidReclaimerClient} installs as {@link #names}.
 * Create has no shared hook for every goggle tooltip, so each of our {@code IHaveGoggleInformation} block entities calls {@link #add} first.
 */
public final class GoggleNames {
    /** The lang key of the line, its one argument the name. */
    public static final String KEY = "goggles.void_reclaimer.name";

    /** The name known for a place in the client's level; set by the client, empty on a dedicated or GameTest server. */
    public static volatile Function<BlockPos, Optional<String>> names = pos -> Optional.empty();

    private GoggleNames() {}

    /** Adds the name line for {@code blockEntity} to {@code tooltip} when it has a name; only ever on the client's level. */
    public static void add(List<Component> tooltip, BlockEntity blockEntity) {
        Level level = blockEntity.getLevel();
        if (level == null || !level.isClientSide()) {
            return;
        }
        line(names.apply(blockEntity.getBlockPos())).ifPresent(tooltip::add);
    }

    /** The line for a name: set in under the goggle icon, the name white after a gray label; none for no name or a blank one. */
    static Optional<Component> line(Optional<String> name) {
        return name.filter(n -> !n.isBlank())
                .map(n -> MachineGoggles.indent(Component.translatable(KEY, Component.literal(n).withStyle(ChatFormatting.WHITE))
                        .withStyle(ChatFormatting.GRAY)));
    }
}
