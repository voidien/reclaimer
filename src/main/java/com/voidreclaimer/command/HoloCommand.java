package com.voidreclaimer.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.voidreclaimer.display.HoloDisplay;
import com.voidreclaimer.display.HoloGlobes;
import com.voidreclaimer.display.HoloProjectorBlockEntity;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModRegistries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /void_reclaimer holo <pos> line|scale|source|billboard|model|mode|body|globe|ship|map|network|contacts|pin|unpin|clear}: writes to a
 * Holo Projector without a computer, for checks. {@code holo <pos> look <block> <source>} sets one up to look at: a projector at the
 * position, the block two east of it with the readout pinned to it, and the player standing six south, facing them (the owner's yes,
 * 2026-12-05, idea n1205c-idea-holo-look-command).
 */
public final class HoloCommand {
    private static final SimpleCommandExceptionType NOT_A_PROJECTOR =
            new SimpleCommandExceptionType(Component.translatable("commands.void_reclaimer.holo.not_a_projector"));
    private static final SimpleCommandExceptionType PIN_OUT_OF_REACH =
            new SimpleCommandExceptionType(Component.translatable("commands.void_reclaimer.holo.pin_out_of_reach"));

    private static final SimpleCommandExceptionType UNKNOWN_BLOCK = new SimpleCommandExceptionType(Component.literal("No block has that id"));
    private static final SimpleCommandExceptionType NOT_LOADED =
            new SimpleCommandExceptionType(Component.literal("That position, the block's or the place to stand is not loaded"));

    /** Where the block goes from the projector, and where the player stands to look at both. */
    public static final Vec3i LOOK_BLOCK = new Vec3i(2, 0, 0);
    static final Vec3i LOOK_STAND = new Vec3i(1, 0, 6);

    private HoloCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("holo").then(Commands.argument("pos", BlockPosArgument.blockPos())
                .then(Commands.literal("line").then(Commands.argument("line", IntegerArgumentType.integer(1, HoloDisplay.MAX_LINES))
                        .then(Commands.argument("text", StringArgumentType.greedyString()).executes(ctx -> {
                            projector(ctx).setLine(IntegerArgumentType.getInteger(ctx, "line") - 1, StringArgumentType.getString(ctx, "text"), HoloDisplay.NO_COLOR);
                            return Command.SINGLE_SUCCESS;
                        }))))
                .then(Commands.literal("scale").then(Commands.argument("scale", FloatArgumentType.floatArg(HoloDisplay.MIN_SCALE, HoloDisplay.MAX_SCALE)).executes(ctx -> {
                    projector(ctx).setScale(FloatArgumentType.getFloat(ctx, "scale"));
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("source").then(Commands.argument("source", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(ModRegistries.HOLO_READOUTS.keySet(), builder))
                        .executes(ctx -> {
                            projector(ctx).setSource(ResourceLocationArgument.getId(ctx, "source"));
                            return Command.SINGLE_SUCCESS;
                        })))
                .then(Commands.literal("billboard").then(Commands.argument("on", BoolArgumentType.bool()).executes(ctx -> {
                    projector(ctx).setBillboard(BoolArgumentType.getBool(ctx, "on"));
                    return Command.SINGLE_SUCCESS;
                })))
                .then(Commands.literal("model").then(Commands.argument("id", ResourceLocationArgument.id()).executes(ctx -> {
                    projector(ctx).setModel(ResourceLocationArgument.getId(ctx, "id"));
                    return Command.SINGLE_SUCCESS;
                })))
                // Any id: one that is not registered is shown as a gone addon's mode would be, kept and doing nothing.
                .then(Commands.literal("mode").then(Commands.argument("id", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(ModRegistries.HOLO_MODES.keySet(), builder))
                        .executes(ctx -> {
                            projector(ctx).show(ResourceLocationArgument.getId(ctx, "id"), "");
                            return Command.SINGLE_SUCCESS;
                        })
                        .then(Commands.argument("setting", StringArgumentType.greedyString()).executes(ctx -> {
                            projector(ctx).show(ResourceLocationArgument.getId(ctx, "id"), StringArgumentType.getString(ctx, "setting"));
                            return Command.SINGLE_SUCCESS;
                        }))))
                .then(Commands.literal("body").executes(ctx -> {
                    projector(ctx).setBody();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("globe").then(Commands.argument("globe", StringArgumentType.word())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(HoloGlobes.NAMES, builder))
                        .executes(ctx -> projector(ctx).setGlobe(StringArgumentType.getString(ctx, "globe")) ? Command.SINGLE_SUCCESS : 0)))
                .then(Commands.literal("ship").executes(ctx -> {
                    projector(ctx).setShip();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("map").executes(ctx -> {
                    projector(ctx).setMap();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("network").executes(ctx -> {
                    projector(ctx).setNetworkMap();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("contacts").executes(ctx -> {
                    projector(ctx).setContactMap();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("pin").then(Commands.argument("dx", IntegerArgumentType.integer())
                        .then(Commands.argument("dy", IntegerArgumentType.integer()).then(Commands.argument("dz", IntegerArgumentType.integer()).executes(ctx -> {
                            Vec3i offset = new Vec3i(IntegerArgumentType.getInteger(ctx, "dx"), IntegerArgumentType.getInteger(ctx, "dy"),
                                    IntegerArgumentType.getInteger(ctx, "dz"));
                            if (!projector(ctx).pinTo(offset)) {
                                throw PIN_OUT_OF_REACH.create();
                            }
                            return Command.SINGLE_SUCCESS;
                        })))))
                .then(Commands.literal("unpin").executes(ctx -> {
                    projector(ctx).unpin();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("clear").executes(ctx -> {
                    projector(ctx).clearLines();
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("look").then(Commands.argument("block", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder))
                        .then(Commands.argument("source", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(ModRegistries.HOLO_READOUTS.keySet(), builder))
                                .executes(HoloCommand::look)))));
    }

    private static int look(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        BlockPos at = BlockPosArgument.getBlockPos(ctx, "pos");
        Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocationArgument.getId(ctx, "block")).orElseThrow(UNKNOWN_BLOCK::create);
        BlockPos stand = at.offset(LOOK_STAND);
        if (!level.isLoaded(at) || !level.isLoaded(at.offset(LOOK_BLOCK)) || !level.isLoaded(stand)) {
            throw NOT_LOADED.create();
        }
        ResourceLocation readout = ResourceLocationArgument.getId(ctx, "source");
        if (setUp(level, at, block, readout) == null) {
            throw PIN_OUT_OF_REACH.create();
        }
        // Yaw 180 faces north, back at the projector and the block from six south of them.
        source.getPlayerOrException().teleportTo(level, stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 180f, 0f);
        source.sendSuccess(() -> Component.literal("A Holo Projector at " + at.toShortString() + " shows " + readout + ", pinned to "
                + BuiltInRegistries.BLOCK.getKey(block) + " two east of it; you stand six south, facing them"), false);
        return Command.SINGLE_SUCCESS;
    }

    /**
     * Puts a projector at {@code at} and {@code block} at {@link #LOOK_BLOCK} from it (each replacing what was there), shows
     * {@code readout} and pins it to the block. The projector, or null when the pin was refused ({@code holo.sourceRange} under 2).
     */
    public static @Nullable HoloProjectorBlockEntity setUp(ServerLevel level, BlockPos at, Block block, ResourceLocation readout) {
        level.setBlockAndUpdate(at, ModBlocks.HOLO_PROJECTOR.get().defaultBlockState());
        level.setBlockAndUpdate(at.offset(LOOK_BLOCK), block.defaultBlockState());
        if (!(level.getBlockEntity(at) instanceof HoloProjectorBlockEntity projector)) {
            return null;
        }
        projector.setSource(readout);
        return projector.pinTo(LOOK_BLOCK) ? projector : null;
    }

    private static HoloProjectorBlockEntity projector(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        if (ctx.getSource().getLevel().getBlockEntity(BlockPosArgument.getBlockPos(ctx, "pos")) instanceof HoloProjectorBlockEntity projector) {
            return projector;
        }
        throw NOT_A_PROJECTOR.create();
    }
}
