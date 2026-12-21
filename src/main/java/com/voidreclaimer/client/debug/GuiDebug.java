package com.voidreclaimer.client.debug;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.debug.GuiLayout;
import com.voidreclaimer.debug.GuiSlots;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarrationThunk;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.lwjgl.glfw.GLFW;

/**
 * GUI layout debug, toggled with F6 on any screen: every button and click region outlined with its size, anything that overlaps in
 * red, hit areas inside widgets (a recipe row's star) in amber, and the mouse's GUI position. The same list goes to {@code debug/gui.txt}
 * in the game folder each time a screen opens or the toggle turns on, so a layout can be read rather than judged from a picture; on a
 * container screen it also lists every shown slot with where to click and what it holds ({@link GuiSlots}).
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class GuiDebug {
    private static final int OUTLINE = 0xFF50E070;
    private static final int OVERLAP = 0xFFFF3030;
    /** A hit area inside a widget, such as a recipe row's star: never counted as an overlap. */
    private static final int SPOT = 0xFFE0C040;
    private static final int TEXT = 0xFFFFFFFF;
    private static final int BACK = 0xC0000000;

    /** A screen with click regions that are not widgets, such as the Body tab's tree. */
    public interface Regions {
        List<GuiLayout.Rect> debugRegions();

        /**
         * Click spots that are not checked for overlaps, as they sit inside a widget by design or are drawn by the screen alone: the
         * Fabricator's recipe-row stars, the Replicator's cancel crosses. Listed under "Hit areas" (gui-slots-stars).
         */
        default List<GuiLayout.Rect> debugSpots() {
            return List.of();
        }

        /** What a slot of this screen's menu belongs to, such as "output", or null to name it by its container. */
        default String debugSlotGroup(Slot slot) {
            return null;
        }
    }

    private static boolean on;

    private GuiDebug() {}

    private static List<GuiLayout.Rect> rects(Screen screen) {
        List<GuiLayout.Rect> rects = new ArrayList<>();
        for (var child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.visible) {
                rects.add(new GuiLayout.Rect(GuiLayout.name(widget.getMessage().getString(), narrated(widget)), widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
            }
        }
        if (screen instanceof Regions regions) {
            rects.addAll(regions.debugRegions());
        }
        return rects;
    }

    /** What the narrator calls {@code widget}: the title it gives, or nothing. A widget whose narration throws is only left unnamed. */
    private static String narrated(AbstractWidget widget) {
        StringBuilder title = new StringBuilder();
        NarrationElementOutput output = new NarrationElementOutput() {
            @Override
            public void add(NarratedElementType type, NarrationThunk<?> text) {
                if (type == NarratedElementType.TITLE) {
                    text.getText(part -> title.append(title.isEmpty() ? "" : " ").append(part));
                }
            }

            @Override
            public NarrationElementOutput nest() {
                return this;
            }
        };
        try {
            widget.updateNarration(output);
        } catch (RuntimeException e) {
            return "";
        }
        return title.toString();
    }

    /** The shown slots of a container screen, at their GUI positions, each in a group by what it belongs to. */
    private static List<GuiSlots.Slot> slots(AbstractContainerScreen<?> screen) {
        List<GuiSlots.Slot> slots = new ArrayList<>();
        Map<Object, String> groups = new IdentityHashMap<>();
        Set<String> taken = new HashSet<>();
        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) {
                continue;
            }
            String named = screen instanceof Regions regions ? regions.debugSlotGroup(slot) : null;
            String group = named != null ? named : groups.computeIfAbsent(owner(slot), owner -> {
                // Two containers of one kind (a machine's input and output handlers) stay two groups.
                String base = label(slot);
                String label = base;
                for (int n = 2; !taken.add(label); n++) {
                    label = base + " " + n;
                }
                return label;
            });
            ItemStack stack = slot.getItem();
            slots.add(new GuiSlots.Slot(slot.index, slot.getContainerSlot(), group, screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16,
                    stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), stack.getCount()));
        }
        return slots;
    }

    /** What a slot belongs to: its item handler, for a handler's slot, whose container is a shared empty one; otherwise its container. */
    private static Object owner(Slot slot) {
        return slot instanceof SlotItemHandler handler ? handler.getItemHandler() : slot.container;
    }

    private static String label(Slot slot) {
        if (slot.container instanceof Inventory) {
            return "player inventory";
        }
        String kind = owner(slot).getClass().getSimpleName();
        return "block (" + (kind.isEmpty() ? slot.getClass().getName() : kind) + ")";
    }

    private static void dump(Screen screen) {
        List<GuiLayout.Rect> rects = rects(screen);
        List<String> lines = new ArrayList<>();
        lines.add(screen.getClass().getSimpleName() + " in a " + screen.width + " x " + screen.height + " GUI");
        rects.forEach(r -> lines.add(String.format(Locale.ROOT, "  %4d %4d  %3d x %3d  %s", r.x(), r.y(), r.width(), r.height(), r.name())));
        List<GuiLayout.Overlap> overlaps = GuiLayout.overlaps(rects);
        lines.add(overlaps.isEmpty() ? "No overlaps" : overlaps.size() + " overlaps:");
        overlaps.forEach(o -> lines.add("  " + o.first().name() + " and " + o.second().name()));
        if (screen instanceof Regions regions) {
            lines.addAll(GuiSlots.spotLines(regions.debugSpots()));
        }
        if (screen instanceof AbstractContainerScreen<?> container) {
            int hidden = (int) container.getMenu().slots.stream().filter(slot -> !slot.isActive()).count();
            lines.addAll(GuiSlots.lines(slots(container), hidden));
        }
        Path path = Minecraft.getInstance().gameDirectory.toPath().resolve("debug").resolve("gui.txt");
        try {
            Files.createDirectories(path.getParent());
            Files.write(path, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            VoidReclaimer.LOGGER.warn("Could not write {}: {}", path, e.toString());
        }
    }

    @SubscribeEvent
    static void onKey(ScreenEvent.KeyPressed.Pre event) {
        if (event.getKeyCode() == GLFW.GLFW_KEY_F6) {
            on = !on;
            if (on) {
                dump(event.getScreen());
            }
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Post event) {
        if (on) {
            dump(event.getScreen());
        }
    }

    @SubscribeEvent
    static void onRender(ScreenEvent.Render.Post event) {
        long started = FrameCost.start();
        render(event);
        FrameCost.end(FrameCost.GUI_DEBUG_SCREEN, started);
    }

    private static void render(ScreenEvent.Render.Post event) {
        if (!on) {
            return;
        }
        Screen screen = event.getScreen();
        GuiGraphics graphics = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        List<GuiLayout.Rect> rects = rects(screen);
        List<GuiLayout.Overlap> overlaps = GuiLayout.overlaps(rects);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 600);
        for (GuiLayout.Rect rect : rects) {
            boolean clash = overlaps.stream().anyMatch(o -> o.first().equals(rect) || o.second().equals(rect));
            graphics.renderOutline(rect.x(), rect.y(), rect.width(), rect.height(), clash ? OVERLAP : OUTLINE);
        }
        List<GuiLayout.Rect> spots = screen instanceof Regions regions ? regions.debugSpots() : List.of();
        spots.forEach(spot -> graphics.renderOutline(spot.x(), spot.y(), spot.width(), spot.height(), SPOT));
        int mouseX = event.getMouseX();
        int mouseY = event.getMouseY();
        StringBuilder line = new StringBuilder(screen.getClass().getSimpleName() + "  " + screen.width + " x " + screen.height + "  mouse " + mouseX + " " + mouseY);
        java.util.stream.Stream.concat(rects.stream(), spots.stream()).filter(r -> r.contains(mouseX, mouseY)).forEach(r -> line.append("  [").append(r.name()).append(' ').append(r.width()).append('x').append(r.height()).append(']'));
        if (!overlaps.isEmpty()) {
            line.append("  ").append(overlaps.size()).append(" OVERLAPS");
        }
        String text = line.toString();
        graphics.fill(0, 0, font.width(text) + 4, 11, BACK);
        graphics.drawString(font, text, 2, 2, overlaps.isEmpty() ? TEXT : OVERLAP, false);
        graphics.pose().popPose();
    }
}
