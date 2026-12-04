package com.voidreclaimer.client.debug;

import com.mojang.blaze3d.platform.NativeImage;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * {@code /vrphoto twinsheet [states] [name]} (n1203u-idea-vk-twin-sheet): opens each vanilla twin ({@link VanillaScreens}) in turn, waits
 * for it to settle, shoots its panel with its name drawn over it, and tiles all the panels into one picture,
 * {@code screenshots/twin-sheet[-name].png} in the game's folder, with {@code .txt} beside it saying which panel is which. With
 * {@code states} each twin's states follow its plain picture. One look at every vanilla screen the kit restyles, instead of a script that
 * opens them one by one. Client only, read only: a twin is a made-up screen over a stub menu ({@link DebugScreens}); the two LIVE twins
 * ({@code vanilla_inventory}, {@code vanilla_creative}) are opened and left at once, with no click, so nothing real moves. The pointer is put
 * in the window's corner for each shot so no hover or tooltip covers a panel, and back where it was at the end. The arithmetic is
 * {@link TwinSheetLayout}.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class TwinSheet {
    /** Ticks a twin is given to settle (a beacon's buttons take their state on the first tick, a list on its second) before it is shot. */
    static final int SETTLE_TICKS = 12;
    /** Ticks between the pointer moving and the shot, so a frame has been drawn with it in the corner. */
    static final int FRAMES_AFTER_POINTER = 3;

    @Nullable
    private static Run run;
    /** Where the mouse handler had the pointer before the first shot, to put it back. */
    @Nullable
    private static double[] pointerAtStart;

    private TwinSheet() {}

    /** The panel of one shot, its label and the screen that was open for it. */
    private record Panel(String label, NativeImage image) {}

    /** The state of a sheet in the making. */
    private static final class Run {
        final List<TwinSheetLayout.Shot> shots;
        final String fileName;
        final List<Panel> panels = new ArrayList<>();
        final List<String> skipped = new ArrayList<>();
        int next;
        int waited;
        @Nullable Screen screen;
        @Nullable String label;

        Run(List<TwinSheetLayout.Shot> shots, String fileName) {
            this.shots = shots;
            this.fileName = fileName;
        }
    }

    /** Starts a sheet on the next tick; says so in chat when one is already being made. */
    public static void begin(boolean states, @Nullable String name) {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.player == null || mc.level == null) {
                say(mc, "Not in a world");
                return;
            }
            if (run != null) {
                say(mc, "A twin sheet is already being made: " + run.next + " of " + run.shots.size());
                return;
            }
            run = new Run(TwinSheetLayout.shots(DebugScreens.ENTRIES, states), TwinSheetLayout.fileName(name));
            say(mc, "Twin sheet: " + run.shots.size() + " screens, about " + run.shots.size() * (SETTLE_TICKS + FRAMES_AFTER_POINTER + 2) / 20 + " s");
        });
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        tick();
        FrameCost.end(FrameCost.TWIN_SHEET_TICK, started);
    }

    private static void tick() {
        Run current = run;
        if (current == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            abort(mc, "left the world");
            return;
        }
        try {
            step(mc, current);
        } catch (RuntimeException | IOException error) {
            VoidReclaimer.LOGGER.warn("[twinsheet] failed", error);
            abort(mc, error.toString());
        }
    }

    private static void step(Minecraft mc, Run current) throws IOException {
        if (current.screen == null) {
            if (current.next >= current.shots.size()) {
                finish(mc, current);
                return;
            }
            TwinSheetLayout.Shot shot = current.shots.get(current.next++);
            Screen made = shot.maker().apply(mc);
            if (made == null) {
                current.skipped.add(shot.label());
                return;
            }
            current.label = shot.label();
            current.screen = made;
            current.waited = 0;
            TwinOptions.show(mc, made);
            if (mc.screen != made) {
                current.skipped.add(shot.label());
                current.screen = null;
            }
            return;
        }
        if (mc.screen != current.screen) {
            current.skipped.add(current.label + " (closed itself)");
            current.screen = null;
            return;
        }
        current.waited++;
        if (current.waited == SETTLE_TICKS) {
            corner(mc);
        } else if (current.waited == SETTLE_TICKS + FRAMES_AFTER_POINTER) {
            current.panels.add(new Panel(current.label, shoot(mc, current.screen)));
            current.screen = null;
        }
    }

    /**
     * The pointer the screens draw for in the window's bottom right corner, where no panel is: the mouse handler's own position, which
     * every frame's hover and tooltip read ({@code MouseHandler.xpos}). A window with no focus (the headless one) ignores a warp of the real
     * cursor, so the handler's fields are set, and put back by {@link #restorePointer}.
     */
    private static void corner(Minecraft mc) {
        if (pointerAtStart == null) {
            pointerAtStart = new double[] {mc.mouseHandler.xpos(), mc.mouseHandler.ypos()};
        }
        setPointer(mc, mc.getWindow().getScreenWidth() - 2, mc.getWindow().getScreenHeight() - 2);
    }

    private static void restorePointer(Minecraft mc) {
        if (pointerAtStart != null) {
            setPointer(mc, pointerAtStart[0], pointerAtStart[1]);
            pointerAtStart = null;
        }
    }

    private static void setPointer(Minecraft mc, double x, double y) {
        try {
            ObfuscationReflectionHelper.findField(MouseHandler.class, "xpos").setDouble(mc.mouseHandler, x);
            ObfuscationReflectionHelper.findField(MouseHandler.class, "ypos").setDouble(mc.mouseHandler, y);
        } catch (IllegalAccessException | RuntimeException error) {
            VoidReclaimer.LOGGER.warn("[twinsheet] could not move the pointer: {}", error.toString());
        }
    }

    /** The window as drawn, cut to {@code screen}'s panel (a screen that is no container screen gives the whole window). */
    private static NativeImage shoot(Minecraft mc, Screen screen) {
        try (NativeImage full = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int scale = (int) mc.getWindow().getGuiScale();
            TwinSheetLayout.Rect box = screen instanceof AbstractContainerScreen<?> container
                    ? TwinSheetLayout.crop(container.getGuiLeft(), container.getGuiTop(), container.getXSize(), container.getYSize(), scale,
                            full.getWidth(), full.getHeight())
                    : TwinSheetLayout.fallbackBox(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(), scale,
                            full.getWidth(), full.getHeight());
            NativeImage panel = new NativeImage(box.w(), box.h(), false);
            full.copyRect(panel, box.x(), box.y(), 0, 0, box.w(), box.h(), false, false);
            return panel;
        }
    }

    private static void finish(Minecraft mc, Run current) throws IOException {
        run = null;
        mc.setScreen(null);
        restorePointer(mc);
        if (current.panels.isEmpty()) {
            say(mc, "Twin sheet: no screen opened");
            return;
        }
        // run is already null, so abort() cannot free the panels if a write below throws: they are freed here, whatever happens.
        closingAll(current.panels.stream().map(Panel::image).toList(), () -> writeSheet(mc, current));
    }

    /** An action that may fail with an {@link IOException}. */
    @FunctionalInterface
    interface IoAction {
        void run() throws IOException;
    }

    /** Runs {@code action}, then closes every one of {@code resources} however it ended (off-heap images leak otherwise). */
    static void closingAll(List<? extends AutoCloseable> resources, IoAction action) throws IOException {
        try {
            action.run();
        } finally {
            for (AutoCloseable resource : resources) {
                try {
                    resource.close();
                } catch (Exception error) {
                    VoidReclaimer.LOGGER.warn("[twinsheet] could not free a panel: {}", error.toString());
                }
            }
        }
    }

    private static void writeSheet(Minecraft mc, Run current) throws IOException {
        List<TwinSheetLayout.Rect> sizes = current.panels.stream().map(p -> new TwinSheetLayout.Rect(0, 0, p.image().getWidth(), p.image().getHeight())).toList();
        TwinSheetLayout.Sheet sheet = TwinSheetLayout.place(sizes, TwinSheetLayout.rowWidth(sizes));
        Path folder = mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR);
        Files.createDirectories(folder);
        Path file = folder.resolve(current.fileName + ".png");
        StringBuilder index = new StringBuilder(TwinOptions.settings().describe()).append('\n');
        try (NativeImage image = new NativeImage(sheet.width(), sheet.height(), false)) {
            image.fillRect(0, 0, sheet.width(), sheet.height(), 0xFF1F1B1B);
            for (int i = 0; i < current.panels.size(); i++) {
                Panel panel = current.panels.get(i);
                TwinSheetLayout.Placed at = sheet.places().get(i);
                panel.image().copyRect(image, 0, 0, at.x(), at.y(), panel.image().getWidth(), panel.image().getHeight(), false, false);
                index.append(String.format("%2d  %s  at %d,%d  %dx%d%n", i + 1, panel.label(), at.x(), at.y(), panel.image().getWidth(), panel.image().getHeight()));
            }
            image.writeToFile(file);
        }
        if (!current.skipped.isEmpty()) {
            index.append("skipped: ").append(String.join(", ", current.skipped)).append('\n');
        }
        Files.writeString(folder.resolve(current.fileName + ".txt"), index.toString());
        say(mc, "Twin sheet: " + current.panels.size() + " screens, " + sheet.width() + "x" + sheet.height() + " in " + file.toAbsolutePath()
                + (current.skipped.isEmpty() ? "" : "; skipped " + String.join(", ", current.skipped)));
    }

    private static void abort(Minecraft mc, String why) {
        Run current = run;
        run = null;
        if (current != null) {
            current.panels.forEach(panel -> panel.image().close());
        }
        mc.setScreen(null);
        restorePointer(mc);
        say(mc, "Twin sheet stopped: " + why);
    }

    /** Draws each twin's name over its panel while it is being shot, so the sheet says which panel is which. */
    @SubscribeEvent
    static void onRender(ScreenEvent.Render.Post event) {
        long started = FrameCost.start();
        label(event);
        FrameCost.end(FrameCost.TWIN_SHEET_SCREEN, started);
    }

    private static void label(ScreenEvent.Render.Post event) {
        Run current = run;
        if (current == null || current.label == null || event.getScreen() != current.screen) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        int left = event.getScreen() instanceof AbstractContainerScreen<?> container ? container.getGuiLeft()
                : Math.max(0, (mc.getWindow().getGuiScaledWidth() - TwinSheetLayout.FALLBACK_WIDTH) / 2);
        int top = event.getScreen() instanceof AbstractContainerScreen<?> container ? container.getGuiTop() : TwinSheetLayout.LABEL_STRIP + TwinSheetLayout.PAD;
        event.getGuiGraphics().drawString(mc.font, current.label, left, top - TwinSheetLayout.LABEL_STRIP + 2, 0xFFFFFFFF, true);
    }

    private static void say(Minecraft mc, String line) {
        mc.gui.getChat().addMessage(Component.literal(line));
        VoidReclaimer.LOGGER.info("[twinsheet] {}", line);
    }
}
