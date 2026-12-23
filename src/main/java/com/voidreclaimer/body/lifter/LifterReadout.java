package com.voidreclaimer.body.lifter;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.registry.ModDataComponents;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug lifter [player]} (n1222z-idea-debug-lifter, the owner's answer of 2026-12-22): what every Lifter a player wears
 * or holds carries and, while a move is in doubt, the place its block may stand in as well and what stands there now. Read only: it settles
 * nothing and loads no chunk.
 */
public final class LifterReadout {
    private LifterReadout() {}

    public static List<String> lines(ServerPlayer player) {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, ItemStack> section : Bodies.data(player).sections().entrySet()) {
            add(lines, player.server, "On the body, socket " + section.getKey(), section.getValue());
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            add(lines, player.server, "In inventory slot " + slot, player.getInventory().getItem(slot));
        }
        if (lines.isEmpty()) {
            lines.add("No Lifter on the body or in the inventory");
        }
        GlobalPos owed = Lifters.owed(player);
        if (owed != null) {
            lines.add("Set down at " + place(owed) + " and not yet on the disk: the player's file still says it is carried");
        }
        lines.addFirst("Lifters of " + player.getGameProfile().getName());
        return lines;
    }

    private static void add(List<String> lines, MinecraftServer server, String where, ItemStack pack) {
        LifterLoad load = Lifters.load(pack);
        if (load == null) {
            if (pack.has(ModDataComponents.LIFTER.get())) {
                lines.add(where + ": carries nothing");
            }
            return;
        }
        BlockState state = load.state();
        lines.add(where + ": carries " + load.name().getString() + ", " + (state != null ? state : "a block this world can't read"));
        lines.add("  " + load.block().map(block -> "stacks of items or fluids in it: " + LifterLoad.stacks(block)).orElse("its data is missing, so it can't be set down")
                + ", id " + load.id().map(Object::toString).orElse("missing"));
        if (load.at().isEmpty()) {
            lines.add("  no move is in doubt: the pack alone has it");
            return;
        }
        GlobalPos at = load.at().get();
        lines.add("  a move was cut off: it may stand at " + place(at) + " as well");
        lines.add("  there now: " + there(server.getLevel(at.dimension()), at.pos(), load));
    }

    /** What stands at {@code pos}, and what {@link Lifters} makes of it when it next settles the move. */
    private static String there(ServerLevel level, BlockPos pos, LifterLoad load) {
        if (level == null) {
            return "nothing, its dimension is gone; the pack keeps the block";
        }
        if (Ships.removedPlot(level, pos)) {
            return "nothing, its vessel is gone; the pack keeps the block";
        }
        if (Ships.inPlots(level, pos) && Ships.shipAt(level, pos) == null) {
            return "not known, its vessel is not loaded; the move stays in doubt until it is";
        }
        if (!level.isLoaded(pos)) {
            return "not known, its chunk is not loaded";
        }
        String name = level.getBlockState(pos).getBlock().getName().getString();
        return Lifters.stands(level, pos, load) ? name + ", the very block; the pack drops its copy" : name + ", not this block; the pack keeps it";
    }

    private static String place(GlobalPos at) {
        return at.pos().toShortString() + " in " + at.dimension().location();
    }
}
