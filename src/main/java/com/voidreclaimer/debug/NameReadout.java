package com.voidreclaimer.debug;

import com.voidreclaimer.api.control.NamedBlock;
import com.voidreclaimer.control.BlockNames;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Nameable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug name <pos>} (row n1205d-idea-debug-name-command): every place a block's name can come from, side by side,
 * and the one {@link BlockNames#name} reads. The names-API's top risk is these disagreeing: a {@link NamedBlock}'s own name, a
 * {@link Nameable}'s custom name, the block entity's unconsumed {@code minecraft:custom_name} component, and the name its drop would carry.
 * Reads only: the drop is worked out with {@link Block#getDrops} and nothing is dropped.
 */
public final class NameReadout {
    private NameReadout() {}

    public static List<String> lines(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        String where = BuiltInRegistries.BLOCK.getKey(state.getBlock()) + " at " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity == null) {
            return List.of(where + ": no block entity, so no name of its own");
        }
        List<String> lines = new ArrayList<>();
        String name = BlockNames.name(blockEntity);
        lines.add(where + ": " + (name == null ? "no name of its own (shows the block's)" : "named \"" + name + "\""));
        lines.add("  NamedBlock: " + (blockEntity instanceof NamedBlock named ? quoted(named.name()) : "not one"));
        lines.add("  Nameable custom name: " + (blockEntity instanceof Nameable nameable
                ? quoted(nameable.getCustomName() == null ? null : nameable.getCustomName().getString()) : "not one"));
        Component custom = blockEntity.components().get(DataComponents.CUSTOM_NAME);
        lines.add("  unconsumed minecraft:custom_name: " + quoted(custom == null ? null : custom.getString()));
        List<String> drops = new ArrayList<>();
        for (ItemStack drop : Block.getDrops(state, level, pos, blockEntity)) {
            Component dropName = drop.get(DataComponents.CUSTOM_NAME);
            drops.add(BuiltInRegistries.ITEM.getKey(drop.getItem()) + " " + quoted(dropName == null ? null : dropName.getString()));
        }
        lines.add("  drops as: " + (drops.isEmpty() ? "nothing" : String.join(", ", drops)));
        return lines;
    }

    private static String quoted(@Nullable String name) {
        return name == null ? "none" : "\"" + name + "\"";
    }

    public static int command(CommandSourceStack source, BlockPos pos) {
        lines(source.getLevel(), pos).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }
}
