package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.body.InventoryLock;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.debug.FrameCost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.LecternScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Vanilla's container screens drawn in kit 3 (the owner, 2026-12-03; {@code docs/design/ui.md}, "Vanilla screens in kit 3"): each kit mixin
 * wraps its vanilla class's background blit, asks {@link #claim} and, when it may, draws {@link #draw} in its place, never cancelling
 * {@code renderBg}. The client config's {@code hud.kitVanillaScreens} turns it off ({@link #claim}), and each container screen's frame leaves
 * a verdict per class ({@link #noteVerdict}) that {@code /vrclient vanillakit} reads. Client thread only.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class VanillaKit {
    /** The screen whose background the kit drew this frame, or null; cleared at the start of each container screen's render. */
    private static Screen drawnBy;
    /**
     * True only while a kitted screen draws its labels ({@code renderLabels}, wrapped in {@code AbstractContainerScreenKitMixin}), so the
     * label funnel ({@code GuiGraphicsLabelKitMixin}) lifts their colour through {@link VanillaKitLayout#labelColour}; at any other time
     * every {@code drawString} pays one static boolean test.
     */
    private static boolean lightLabels;
    /** The screen a kit wrap asked {@link #claim} about this frame, or null; cleared with {@link #drawnBy}. */
    private static Screen askedBy;
    /** The screen a kit wrap declined this frame for passing its own texture ({@link #decline}), or null; cleared with {@link #drawnBy}. */
    private static Screen declinedBy;
    /** The last verdict of each container screen class seen in this world, newest first, at most {@link VanillaKitLayout#VERDICTS_KEPT}. */
    private static final List<VanillaKitLayout.Verdict> VERDICTS = new ArrayList<>();

    static {
        ClientResets.register("vanilla kit verdicts", VERDICTS::size, VERDICTS::clear);
    }

    private VanillaKit() {}

    /**
     * Whether the kit may draw this screen's background: the one question every wrap asks before drawing. No while the client config's
     * {@code hud.kitVanillaScreens} is off, read every frame, so a screen open at the change follows it at once.
     */
    public static boolean claim(Screen screen) {
        boolean covered = covers(screen);
        if (covered) {
            askedBy = screen;
        }
        return VanillaKitLayout.claims(covered, switchOn());
    }

    /**
     * Whether the screen is one the kit may draw at all: a container screen, or the lectern's ({@code LecternScreen}, a book screen over a
     * menu, not a container screen; {@code BookViewScreenKitMixin}). A book read from the hand stays vanilla (row n1203i-da-vkit-lectern).
     */
    public static boolean covers(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> || screen instanceof LecternScreen;
    }

    /** The client config's switch, {@code hud.kitVanillaScreens} (the owner's q1, 2026-12-03; on by default). */
    public static boolean switchOn() {
        return ClientConfig.KIT_VANILLA_SCREENS.get();
    }

    /**
     * Said by a wrap that leaves a screen alone because it passes its own texture rather than vanilla's (the owner's q2: a mod's own texture
     * keeps its art), so {@code /vrclient vanillakit} gives that as the reason.
     */
    public static void decline(Screen screen) {
        declinedBy = screen;
    }

    /**
     * Writes this frame's verdict on the screen's class, once its background is drawn and before its labels (called from
     * {@code AbstractContainerScreenKitMixin}'s label wrap, and for the lectern from {@code BookViewScreenKitMixin}'s book wrap): restyled,
     * or left alone and why ({@link VanillaKitLayout#verdictWhy}). It writes only when the class's verdict changes
     * ({@link VanillaKitLayout#remember}), not every frame.
     */
    public static void noteVerdict(Screen screen) {
        boolean drawn = drawnBy(screen);
        boolean asked = askedBy == screen;
        String why = VanillaKitLayout.verdictWhy(drawn, declinedBy == screen, asked, !asked || switchOn());
        VanillaKitLayout.remember(VERDICTS, screen.getClass().getName(), drawn, why);
    }

    /** The verdicts kept, newest first: a copy, for {@code /vrclient vanillakit}. */
    public static List<VanillaKitLayout.Verdict> verdicts() {
        return List.copyOf(VERDICTS);
    }

    /** Marks the screen as drawn by the kit this frame: for a kit drawing that is not {@link #draw}'s panel and wells (the lectern's book). */
    static void markDrawn(Screen screen) {
        drawnBy = screen;
    }

    /** Whether the kit drew this screen's background this frame, so its other background blits draw nothing. */
    public static boolean drawnBy(Screen screen) {
        return screen != null && drawnBy == screen;
    }

    /**
     * Whether the left mouse button is down now, read from GLFW: {@code MouseHandler.isLeftPressed} is only kept while no screen is open,
     * so a screen's drag cannot be read there. For a list's thumb, cyan while it is dragged ({@link KitMarks#listThumb}).
     */
    public static boolean leftButtonDown() {
        return GLFW.glfwGetMouseButton(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
    }

    /** Whether the label funnel is on: a kitted screen is drawing its labels. */
    public static boolean lightLabels() {
        return lightLabels;
    }

    /** Turns the label funnel on round a kitted screen's {@code renderLabels}, and off again after it, thrown or not. */
    public static void lightLabels(boolean on) {
        lightLabels = on;
    }

    /** Forgets the screen drawn: at the start of every container screen's render, as the lectern's book is drawn, and as a screen closes. */
    public static void clear() {
        drawnBy = null;
        askedBy = null;
        declinedBy = null;
    }

    /**
     * {@link #draw(GuiGraphics, AbstractContainerScreen, int, int, int, int)} with the slots given, for a screen whose marks change which
     * slots get a well ({@link KitMarks#crafterSpots}: the crafter's disabled slots are bare panel).
     */
    public static void draw(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y, int width, int height,
            List<VanillaKitLayout.SlotSpot> spots) {
        long started = FrameCost.start();
        drawnBy = screen;
        VanillaKitLayout.Rect panel = VanillaKitLayout.panelRect(width, height);
        Kit.panel(graphics, x + panel.x(), y + panel.y(), panel.width(), panel.height(), 0);
        // Kit.slot's sprite, with blending on once for every well rather than on and off round each (a chest has up to 90).
        RenderSystem.enableBlend();
        for (VanillaKitLayout.Rect well : VanillaKitLayout.wells(spots, width, height)) {
            graphics.blitSprite(Kit.SLOT, x + well.x(), y + well.y(), well.width(), well.height());
        }
        RenderSystem.disableBlend();
        FrameCost.end(FrameCost.VANILLA_KIT, started);
    }

    /**
     * Kit 3's panel over the image at x, y of w x h (the wrapped blit's own place and the screen's image size), then a well at every slot
     * {@link VanillaKitLayout#wells} gives ({@link Kit#slot}'s sprite), and marks the screen as drawn. Timed under {@link FrameCost#VANILLA_KIT}.
     */
    public static void draw(GuiGraphics graphics, AbstractContainerScreen<?> screen, int x, int y, int width, int height) {
        draw(graphics, screen, x, y, width, height, spots(screen));
    }

    /** The menu's slots as the layout reads them; the body's lock is asked only of the player's own inventory slots. */
    static List<VanillaKitLayout.SlotSpot> spots(AbstractContainerScreen<?> screen) {
        LocalPlayer player = Minecraft.getInstance().player;
        List<VanillaKitLayout.SlotSpot> spots = new ArrayList<>(screen.getMenu().slots.size());
        for (Slot slot : screen.getMenu().slots) {
            boolean inInventory = slot.container instanceof Inventory;
            boolean locked = inInventory && player != null && InventoryLock.isLocked(player, slot.getContainerSlot());
            spots.add(new VanillaKitLayout.SlotSpot(slot.x, slot.y, slot.isActive(), inInventory, locked, slot.hasItem()));
        }
        return spots;
    }

    @SubscribeEvent
    static void onClosing(ScreenEvent.Closing event) {
        clear();
    }
}
