package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.VoidReclaimerRegistries;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.api.body.SystemKind;
import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.body.OnlineSystems;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.OrderedRegistry;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * "Systems online": for a second after the body takes a frame of a new size class, or a sensor not fitted before this session, or docks into a
 * frame (each time: "Mech frame online"), a scan line
 * lights the HUD from top to bottom and the screen says what came online (docs/design/ui.md, "Systems online"). With flashing reduced, the
 * words fade in and out instead. Nothing at joining or coming back: the body was already there. When it plays is {@link SystemsBoot}'s.
 * The AI's line about it is a row in the Codex's Journal, from the server's log ({@link #row}), not a chat line.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BootLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("boot");
    private static final int COLOR_TEXT = Kit.TEXT & 0xFFFFFF;
    private static final int COLOR_NAME = Kit.ACCENT & 0xFFFFFF;
    private static final int COLOR_LINE = Kit.CYAN;
    /** The glow trailing above the line, and the veil over what the line has yet to reach. */
    private static final int COLOR_GLOW = 0x30000000 | Kit.CYAN & 0xFFFFFF;
    private static final int COLOR_VEIL = 0x50000000;
    /** The box behind the words, at their full alpha: they cross the chat and the markers for their second, and must still read. */
    private static final int COLOR_BACK = 0x90000000;
    private static final int GLOW = 6;
    private static final int PAD = 3;

    /** The player the last look was at: a new one (joined, came back, changed dimension) is a first look. */
    private static LocalPlayer watched;
    /** Whether {@link #watched}'s body held a docked body at the last look, null before the first. */
    @Nullable
    private static Boolean docked;
    /** How many entries the server's log of systems online had at the last look, -1 before one. */
    private static int logged = -1;
    /** Ticks of the boot left, and what came online. */
    private static int left;
    private static Component what = Component.empty();

    static {
        // i102, 2026-11-12: a tick with no player already forgot these; leaving a world now does too, whether or not such a tick comes.
        com.voidreclaimer.client.ClientResets.register("boot: player watched and log seen", () -> watched == null ? 0 : 1, BootLayer::forget);
    }

    private BootLayer() {}

    private static void forget() {
        watched = null;
        docked = null;
        logged = -1;
        left = 0;
        what = Component.empty();
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.BOOT_TICK, started);
    }

    private static void clientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (left > 0 && !mc.isPaused()) {
            left--;
        }
        LocalPlayer player = mc.player;
        if (player == null) {
            forget();
            return;
        }
        // The boot follows the server's log of systems online, first time ever, so it plays exactly when a Journal row is written (i005).
        List<OnlineSystems.Entry> log = player.getData(ModAttachments.ONLINE_SYSTEMS).online();
        OnlineSystems.Entry entry = SystemsBoot.grown(player == watched ? logged : -1, log, online -> online.kind() == SystemKind.FRAME);
        // A dock boots the frame the body docked into, each time (modular body PR 3c); the log has it only the first time ever.
        boolean dockedNow = Bodies.data(player).docked() != null;
        boolean justDocked = SystemsBoot.docked(player == watched ? docked : null, dockedNow);
        watched = player;
        docked = dockedNow;
        logged = log.size();
        if (entry != null) {
            start(name(player.registryAccess(), entry));
        } else if (justDocked) {
            start(frame(player.registryAccess(), Bodies.view(player).chassis().sizeClass().location()));
        }
    }

    /** What came online, as the boot and the Journal name it: "Mech frame", "Wreck Finder"; the bare id for one no pack has any more. */
    static Component name(RegistryAccess access, OnlineSystems.Entry entry) {
        if (entry.kind() == SystemKind.FRAME) {
            return frame(access, entry.id());
        }
        // A defaulted registry gives air for an id it doesn't have: ask for the id itself.
        return BuiltInRegistries.ITEM.containsKey(entry.id()) ? new ItemStack(BuiltInRegistries.ITEM.get(entry.id())).getHoverName()
                : Component.literal(entry.id().toString());
    }

    /** A Journal row about a system that came online: what it is ("Mech frame", "Wreck Finder") and the AI's line about it. */
    public record Row(Component name, Component text) {}

    /**
     * The Journal's row for {@code entry} of the server's log (docs/design/ui.md, "Systems online"): its name, and the thing's own
     * {@code .online} line, else a frame's frame line ({@link SystemsBoot#rowKey}). Our own lines name their keys as bound
     * ({@link SystemsBoot#keys}). Null when there is none: a size class or an item no pack has any more, or a sensor with no line, such as
     * an addon's.
     */
    @Nullable
    public static Row row(RegistryAccess access, OnlineSystems.Entry entry) {
        Component name;
        String descriptionId;
        if (entry.kind() == SystemKind.FRAME) {
            SizeClass size = OrderedRegistry.get(access, VoidReclaimerRegistries.SIZE_CLASS, ResourceKey.create(VoidReclaimerRegistries.SIZE_CLASS, entry.id()));
            if (size == null) {
                return null;
            }
            name = Component.translatable("hud.void_reclaimer.boot.frame", size.displayName(entry.id()));
            descriptionId = SystemsBoot.frameId(entry.id());
        } else {
            // A defaulted registry gives air for an id it doesn't have: ask for the id itself.
            if (!BuiltInRegistries.ITEM.containsKey(entry.id())) {
                return null;
            }
            Item item = BuiltInRegistries.ITEM.get(entry.id());
            name = new ItemStack(item).getHoverName();
            descriptionId = item.getDescriptionId();
        }
        String key = SystemsBoot.rowKey(entry.kind(), descriptionId, I18n::exists);
        return key == null ? null : new Row(name, Component.translatable(key, SystemsBoot.keys(key).stream().map(Component::keybind).toArray()));
    }

    /** A frame of the size class {@code size}, as the boot names it: "Mech frame". */
    static Component frame(RegistryAccess access, ResourceLocation size) {
        SizeClass sizeClass = OrderedRegistry.get(access, VoidReclaimerRegistries.SIZE_CLASS, ResourceKey.create(VoidReclaimerRegistries.SIZE_CLASS, size));
        return Component.translatable("hud.void_reclaimer.boot.frame", sizeClass == null ? Component.literal(size.getPath()) : sizeClass.displayName(size));
    }

    /** Plays the boot for {@code online} from its start. */
    static void start(Component online) {
        what = online;
        left = SystemsBoot.TICKS;
    }


    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (left <= 0 || mc.options.hideGui) {
            return;
        }
        int elapsed = SystemsBoot.TICKS - left;
        double t = Math.min(1.0, (elapsed + deltaTracker.getGameTimeDeltaPartialTick(false)) / SystemsBoot.TICKS);
        SystemsBoot.Look look = SystemsBoot.at(t, Flashing.reduced(), elapsed);
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // The clusters switch on as the line reaches them: a cyan edge round each plate (the 12-02 audit's step 16).
        lightCluster(graphics, look, height, 0, BodyClusterLayer.top(), BodyClusterLayer.right());
        lightCluster(graphics, look, height, RightOfHotbarLayer.left(), RightOfHotbarLayer.top(), width);
        if (look.scan() >= 0) {
            int y = (int) Math.round(look.scan() * height);
            graphics.fill(0, y, width, height, COLOR_VEIL);
            graphics.fill(0, Math.max(0, y - GLOW), width, y, COLOR_GLOW);
            graphics.fill(0, y, width, y + 1, COLOR_LINE);
        }
        // Text drawn with an alpha under 4 shows solid, so the faintest is kept just over it.
        int alpha = (int) Math.round(look.text() * 255);
        if (alpha < 8) {
            return;
        }
        Font font = mc.font;
        Component title = Component.translatable("hud.void_reclaimer.boot");
        int top = height / 3 - HudPiece.ROW;
        int half = Math.max(font.width(title), font.width(what)) / 2 + PAD;
        int back = HudBackground.fade(HudBackground.of(COLOR_BACK), look.text());
        graphics.fill(width / 2 - half, top - PAD, width / 2 + half, top + HudPiece.ROW + font.lineHeight + PAD - 1, back);
        graphics.drawString(font, title, (width - font.width(title)) / 2, top, alpha << 24 | COLOR_TEXT);
        graphics.drawString(font, what, (width - font.width(what)) / 2, top + HudPiece.ROW, alpha << 24 | COLOR_NAME);
    }

    /**
     * A 1 px cyan edge round a cluster's plate from {@code left} to {@code right}, {@code top} to the screen's foot, as lit as
     * {@link SystemsBoot#clusterLight} says; nothing when the cluster shows nothing (its top at the screen's foot).
     */
    private static void lightCluster(GuiGraphics graphics, SystemsBoot.Look look, int height, int left, int top, int right) {
        if (top >= height || right <= left) {
            return;
        }
        int alpha = (int) Math.round(SystemsBoot.clusterLight(look, top / (double) height) * 255);
        if (alpha < 8) {
            return;
        }
        int edge = alpha << 24 | COLOR_LINE & 0xFFFFFF;
        graphics.fill(left, top, right, top + 1, edge);
        graphics.fill(left, top + 1, left + 1, height, edge);
        graphics.fill(right - 1, top + 1, right, height, edge);
    }
}
