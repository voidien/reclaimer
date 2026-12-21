package com.voidreclaimer.debug;

import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.Util;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * {@code /void_reclaimer debug pace start|lap [label]|show|stop}: a stopwatch for balance (the owner's yes of 2026-12-20). From
 * {@code start} it counts, for the player who ran it, the time, the dust they gathered by kind, the items they picked up and the
 * blocks they broke ({@link PaceTally}), and prints per-minute rates at each {@code lap}; {@code stop} also writes them to
 * {@code debug/pace-<time>.json} in the server's folder ({@code run/debug/} in a dev run), which {@code tools/pace.py --rates} reads.
 * It only listens: nothing is saved to the world, nothing is sent, nothing in play changes, and a server stop forgets every run.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PaceWatch {
    private PaceWatch() {}

    private static final Map<UUID, PaceTally> RUNS = new ConcurrentHashMap<>();
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("pace")
                .then(Commands.literal("start").executes(ctx -> start(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("lap")
                        .executes(ctx -> lap(ctx.getSource(), ctx.getSource().getPlayerOrException(), ""))
                        .then(Commands.argument("label", StringArgumentType.greedyString())
                                .executes(ctx -> lap(ctx.getSource(), ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "label")))))
                .then(Commands.literal("show").executes(ctx -> show(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("stop").executes(ctx -> stop(ctx.getSource(), ctx.getSource().getPlayerOrException())));
    }

    private static int start(CommandSourceStack source, ServerPlayer player) {
        boolean again = RUNS.containsKey(player.getUUID());
        RUNS.put(player.getUUID(), new PaceTally(player.server.getTickCount(), Util.getMillis(), collected(player)));
        tell(source, List.of((again ? "Pace stopwatch started again (the last run is dropped)" : "Pace stopwatch started")
                + ": counting time, dust gathered, items picked up and blocks broken for " + player.getGameProfile().getName()
                + ". `lap [label]` prints rates, `stop` writes them for tools/pace.py --rates."));
        return 1;
    }

    private static int lap(CommandSourceStack source, ServerPlayer player, String label) {
        PaceTally run = run(source, player);
        if (run == null) {
            return 0;
        }
        tell(source, PaceTally.lapLines(run.lap(label, player.server.getTickCount(), collected(player))));
        return 1;
    }

    private static int show(CommandSourceStack source, ServerPlayer player) {
        PaceTally run = run(source, player);
        if (run == null) {
            return 0;
        }
        tell(source, run.totalLines(player.server.getTickCount(), Util.getMillis(), collected(player)));
        return 1;
    }

    private static int stop(CommandSourceStack source, ServerPlayer player) {
        PaceTally run = run(source, player);
        if (run == null) {
            return 0;
        }
        long tick = player.server.getTickCount();
        long millis = Util.getMillis();
        Map<String, Float> collected = collected(player);
        List<String> lines = new java.util.ArrayList<>(run.totalLines(tick, millis, collected));
        Path file = player.server.getServerDirectory().resolve("debug").resolve("pace-" + LocalDateTime.now().format(STAMP) + ".json");
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(run.json(tick, millis, collected)) + "\n");
            lines.add("Wrote " + file.toAbsolutePath().normalize() + " (python3 tools/pace.py ITEM N --rates FILE)");
        } catch (IOException e) {
            lines.add("Could not write " + file + ": " + e.getMessage());
        }
        RUNS.remove(player.getUUID());
        tell(source, lines);
        return 1;
    }

    private static PaceTally run(CommandSourceStack source, ServerPlayer player) {
        PaceTally run = RUNS.get(player.getUUID());
        if (run == null) {
            source.sendFailure(Component.literal("No pace stopwatch is running for you: /void_reclaimer debug pace start"));
        }
        return run;
    }

    private static void tell(CommandSourceStack source, List<String> lines) {
        for (String line : lines) {
            source.sendSuccess(() -> Component.literal(line), false);
        }
    }

    /** The player's gathered-dust record ({@code dust/DustLedger}), by kind id. */
    private static Map<String, Float> collected(ServerPlayer player) {
        Map<String, Float> out = new TreeMap<>();
        player.getData(ModAttachments.DUST_COLLECTED).amounts().forEach((kind, amount) -> out.put(kind.toString(), amount));
        return out;
    }

    @SubscribeEvent
    static void onPickup(ItemEntityPickupEvent.Post event) {
        if (RUNS.isEmpty() || !(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        PaceTally run = RUNS.get(player.getUUID());
        if (run != null) {
            ItemStack original = event.getOriginalStack();
            run.pickedUp(BuiltInRegistries.ITEM.getKey(original.getItem()).toString(), original.getCount() - event.getCurrentStack().getCount());
        }
    }

    /** Last, and cancelled ones too: our drill grinds rock by cancelling the break and removing the block itself. */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onBreak(BlockEvent.BreakEvent event) {
        if (RUNS.isEmpty() || !(event.getPlayer() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        PaceTally run = RUNS.get(player.getUUID());
        if (run != null && PaceTally.broken(event.isCanceled(), event.getLevel().getBlockState(event.getPos()).is(event.getState().getBlock()))) {
            run.broke(BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString());
        }
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        RUNS.clear();
    }
}
