package com.voidreclaimer.client.debug;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

/**
 * The client side of {@link FrameCost}: {@code /vrclient framecost [frames]} (registered with the other {@code /vrclient} commands in
 * {@code ClientResetEvents}), the frames it counts, its report and the HUD layers it times. The report's heading and its largest paths
 * go to chat, and the whole table, with the scene it was taken in, to {@code logs/framecost-<date>_<time>.txt} in the game's folder, so
 * it can be sent as it is. Read only: nothing changes while no measurement runs, and a measurement only reads clocks.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class FrameCostClient {
    /** The paths shown in chat; the file has them all. */
    public static final int CHAT_ROWS = 10;
    /** The performance mods every check runs with (docs/toolchain.md), named in the file when loaded. */
    private static final List<String> PERFORMANCE_MODS = List.of("sodium", "modernfix", "ferritecore", "immediatelyfast");
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss", Locale.ROOT);

    private FrameCostClient() {}

    /** {@code framecost} and {@code framecost <frames>}, under {@code /vrclient}. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("framecost").executes(c -> begin(c, FrameCost.DEFAULT_FRAMES))
                .then(Commands.argument("frames", IntegerArgumentType.integer(1, FrameCost.MAX_FRAMES))
                        .executes(c -> begin(c, IntegerArgumentType.getInteger(c, "frames"))));
    }

    private static int begin(CommandContext<CommandSourceStack> context, int frames) {
        FrameCost.FlywheelBackend atStart = flywheelBackend();
        String refused = FrameCost.begin(frames, tally -> report(tally, atStart));
        if (refused != null) {
            context.getSource().sendFailure(Component.literal(refused));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Timing our client code over the next %d frames; the report comes here and to logs/framecost-<time>.txt", frames)), false);
        return frames;
    }

    /** First of every frame: closes the last frame with the game's own time for drawing it, and starts or ends a measurement. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onFrameStart(RenderFrameEvent.Pre event) {
        if (FrameCost.running()) {
            FrameCost.frame(System.nanoTime(), Minecraft.getInstance().getFrameTimeNs());
        }
    }

    /** Leaving a world drops a measurement unreported: its frames would be the menus'. */
    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (FrameCost.cancel()) {
            VoidReclaimer.LOGGER.info("[framecost] left the world: the frame cost measurement was dropped");
        }
    }

    /**
     * The heading and the largest paths in chat and the log, and the whole table in a file. {@code flywheelAtStart} is Flywheel's
     * backend when the measurement began, so a switch during it shows in the file's head.
     */
    private static void report(FrameCost.Tally tally, FrameCost.FlywheelBackend flywheelAtStart) {
        Minecraft mc = Minecraft.getInstance();
        List<String> covered = FrameCost.covered();
        List<String> chat = tally.lines(covered, CHAT_ROWS);
        for (String line : chat) {
            mc.gui.getChat().addMessage(Component.literal(line));
        }
        LocalDateTime now = LocalDateTime.now();
        Path file = mc.gameDirectory.toPath().resolve("logs").resolve("framecost-" + FILE_TIME.format(now) + ".txt");
        List<String> whole = new ArrayList<>(scene(mc, now, flywheelAtStart));
        whole.addAll(tally.lines(covered, -1));
        whole.forEach(line -> VoidReclaimer.LOGGER.info("[framecost] {}", line));
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, whole);
            Path shown = mc.gameDirectory.toPath().relativize(file);
            mc.gui.getChat().addMessage(Component.literal("The whole table: ").append(Component.literal(shown.toString())
                    .withStyle(ChatFormatting.UNDERLINE)
                    .withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_FILE, file.toAbsolutePath().toString())))));
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("[framecost] could not write {}", file, e);
            mc.gui.getChat().addMessage(Component.literal("Could not write " + file + ": " + e.getMessage()).withStyle(ChatFormatting.RED));
        }
    }

    /** Where and how the frames were drawn, for the file's head: a table sent on its own says what it measured. */
    private static List<String> scene(Minecraft mc, LocalDateTime now, FrameCost.FlywheelBackend flywheelAtStart) {
        List<String> out = new ArrayList<>();
        out.add("Void Reclaimer frame cost, " + now.withNano(0) + ", Minecraft " + SharedConstants.getCurrentVersion().getName());
        if (mc.player != null && mc.level != null) {
            Vec3 at = mc.player.position();
            out.add(String.format(Locale.ROOT, "In %s at %.0f %.0f %.0f, %d entities in the client's world", mc.level.dimension().location(),
                    at.x, at.y, at.z, mc.level.getEntityCount()));
        }
        var options = mc.options;
        out.add(String.format(Locale.ROOT, "Window %d x %d, render distance %d, frame limit %d, vsync %s, graphics %s", mc.getWindow().getWidth(),
                mc.getWindow().getHeight(), options.getEffectiveRenderDistance(), options.framerateLimit().get(), options.enableVsync().get(),
                options.graphicsMode().get()));
        List<String> loaded = PERFORMANCE_MODS.stream().filter(ModList.get()::isLoaded).toList();
        out.addAll(FrameCost.drawnBy(loaded, flywheelAtStart, flywheelBackend()));
        return out;
    }

    /**
     * Flywheel's backend as its own API gives it ({@code BackendManager}, {@code Backend.REGISTRY}). "Not loaded" is told by its API's
     * classes being absent rather than by the mod list, whose answer for Sodium in the line above is wrong in dev runs for a
     * reason not yet found (idea n1201f-framecost-sodium-line).
     */
    private static FrameCost.FlywheelBackend flywheelBackend() {
        try {
            dev.engine_room.flywheel.api.backend.Backend backend = dev.engine_room.flywheel.api.backend.BackendManager.currentBackend();
            ResourceLocation id = backend == null ? null : dev.engine_room.flywheel.api.backend.Backend.REGISTRY.getId(backend);
            String name = id != null ? id.toString() : "an unnamed backend";
            return new FrameCost.FlywheelBackend(name, dev.engine_room.flywheel.api.backend.BackendManager.isBackendOn());
        } catch (LinkageError absent) {
            return FrameCost.FlywheelBackend.ABSENT;
        }
    }

    /** A HUD layer timed as {@code layer <id>}: what it draws is unchanged, and with no measurement running it costs one field's read. */
    public static LayeredDraw.Layer timed(ResourceLocation id, LayeredDraw.Layer layer) {
        String name = FrameCost.layer(id.toString());
        return (graphics, delta) -> {
            long started = FrameCost.start();
            layer.render(graphics, delta);
            FrameCost.end(name, started);
        };
    }

    /** The layer registration event with every layer it is given timed ({@link #timed}). */
    public static Layers timed(RegisterGuiLayersEvent event) {
        return new Layers(event);
    }

    /** {@link RegisterGuiLayersEvent}'s registrations, each layer timed on its way in, so a layer registered through it cannot be missed. */
    public static final class Layers {
        private final RegisterGuiLayersEvent event;

        private Layers(RegisterGuiLayersEvent event) {
            this.event = event;
        }

        public void registerBelowAll(ResourceLocation id, LayeredDraw.Layer layer) {
            event.registerBelowAll(id, timed(id, layer));
        }

        public void registerBelow(ResourceLocation other, ResourceLocation id, LayeredDraw.Layer layer) {
            event.registerBelow(other, id, timed(id, layer));
        }

        public void registerAbove(ResourceLocation other, ResourceLocation id, LayeredDraw.Layer layer) {
            event.registerAbove(other, id, timed(id, layer));
        }

        public void registerAboveAll(ResourceLocation id, LayeredDraw.Layer layer) {
            event.registerAboveAll(id, timed(id, layer));
        }

        /** A vanilla layer we draw instead, timed under the vanilla id. */
        public void replaceLayer(ResourceLocation id, LayeredDraw.Layer replacement) {
            event.replaceLayer(id, timed(id, replacement));
        }
    }
}
