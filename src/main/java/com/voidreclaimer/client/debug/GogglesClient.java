package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.debug.GogglesReadout;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code /vrclient goggles nearest <block> [radius]} and {@code /vrclient goggles at <pos>} (block-says-command): prints what the goggles
 * overlay says about a block, from the client's own block entity, with no goggles worn and no aim, also aboard a vessel under way
 * ({@link GogglesReadout}). Reads only.
 */
public final class GogglesClient {
    private static final int RADIUS = 64;

    private GogglesClient() {}

    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("goggles")
                .then(Commands.literal("nearest").then(Commands.argument("block", ResourceLocationArgument.id())
                        .suggests((c, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder))
                        .executes(c -> nearest(c, RADIUS))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1, 256))
                                .executes(c -> nearest(c, IntegerArgumentType.getInteger(c, "radius"))))))
                .then(Commands.literal("at").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> {
                    ClientLevel level = Minecraft.getInstance().level;
                    return level == null ? 0 : print(c, GogglesReadout.at(level, BlockPosArgument.getBlockPos(c, "pos")));
                })));
    }

    private static int nearest(CommandContext<CommandSourceStack> c, int radius) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return 0;
        }
        ResourceLocation id = ResourceLocationArgument.getId(c, "block");
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            c.getSource().sendFailure(Component.literal("No block is called " + id));
            return 0;
        }
        List<String> lines = GogglesReadout.nearest(player.level(), player.getEyePosition(), BuiltInRegistries.BLOCK.get(id), radius);
        if (lines.isEmpty()) {
            c.getSource().sendFailure(Component.literal("No " + id + " with a block entity is loaded within " + radius + " blocks"));
        }
        return print(c, lines);
    }

    /** Each line in chat, which the log keeps too. */
    private static int print(CommandContext<CommandSourceStack> c, List<String> lines) {
        lines.forEach(line -> c.getSource().sendSuccess(() -> Component.literal(line), false));
        return lines.size();
    }
}
