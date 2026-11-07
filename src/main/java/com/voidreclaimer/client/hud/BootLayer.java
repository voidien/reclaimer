package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.api.body.ModuleKind;
import com.voidreclaimer.api.body.SizeClass;
import com.voidreclaimer.body.BodyData;
import com.voidreclaimer.body.Bodies;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.player.LocalPlayer;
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
 * "Systems online": for a second after the body takes a frame of a new size class, or a sensor not fitted before this session, a scan line
 * lights the HUD from top to bottom and the screen says what came online (docs/design/ui.md, "Systems online"), and the AI writes a line
 * in the chat about it. With flashing reduced, the words fade in and out instead. Nothing at joining or coming back: the body was already there. When it plays is {@link SystemsBoot}'s.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BootLayer {
    public static final ResourceLocation ID = VoidReclaimer.id("boot");
    private static final int COLOR_TEXT = 0x9FE8FF;
    private static final int COLOR_NAME = 0xC8F2FF;
    private static final int COLOR_LINE = 0xFF9FE8FF;
    /** The glow trailing above the line, and the veil over what the line has yet to reach. */
    private static final int COLOR_GLOW = 0x309FE8FF;
    private static final int COLOR_VEIL = 0x50000000;
    /** The box behind the words, at their full alpha: they cross the chat and the markers for their second, and must still read. */
    private static final int COLOR_BACK = 0x90000000;
    /** The chat line's shape, and the text of a frame with no line of its own. */
    static final String LOG = "hud.void_reclaimer.boot.log";
    static final String FRAME_LOG = "hud.void_reclaimer.boot.log.frame";
    private static final int GLOW = 6;
    private static final int PAD = 3;

    /** The player the last look was at: a new one (joined, came back, changed dimension) is a first look. */
    private static LocalPlayer watched;
    private static ResourceKey<SizeClass> frame;
    /** Every sensor fitted since joining the world. */
    private static final Set<Item> SEEN = new HashSet<>();
    /** Ticks of the boot left, and what came online. */
    private static int left;
    private static Component what = Component.empty();

    private BootLayer() {}

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (left > 0 && !mc.isPaused()) {
            left--;
        }
        LocalPlayer player = mc.player;
        if (player == null) {
            watched = null;
            frame = null;
            SEEN.clear();
            left = 0;
            return;
        }
        ResourceKey<SizeClass> size = Bodies.stats(player).size();
        List<Item> sensors = sensors(Bodies.data(player));
        SystemsBoot.Change<ResourceKey<SizeClass>, Item> change = SystemsBoot.change(player == watched ? frame : null, SEEN, size, sensors);
        watched = player;
        frame = size;
        SEEN.addAll(sensors);
        if (change.frame() != null) {
            SizeClass sizeClass = Bodies.view(player).sizes().apply(size);
            Component name = sizeClass == null ? Component.literal(size.location().getPath()) : sizeClass.displayName(size.location());
            Component online = Component.translatable("hud.void_reclaimer.boot.frame", name);
            start(online);
            log(online, SystemsBoot.onlineKey("body." + size.location().getNamespace() + ".size." + size.location().getPath()), FRAME_LOG);
        } else if (change.part() != null) {
            Component online = new ItemStack(change.part()).getHoverName();
            start(online);
            log(online, SystemsBoot.onlineKey(change.part().getDescriptionId()), null);
        }
    }

    /**
     * The AI's line in the chat about what came online, where it stays to be read again: "Wreck Finder online. It marks my wrecks ...". The
     * text is the thing's own {@code .online} line, else {@code fallback}; with neither, as for an addon's sensor with no line, there is none.
     * Our own lines name their keys as bound ({@link SystemsBoot#keys}).
     */
    private static void log(Component online, String own, @Nullable String fallback) {
        String key = SystemsBoot.logKey(own, fallback, I18n::exists);
        if (key != null) {
            Minecraft.getInstance().gui.getChat().addMessage(
                    Component.translatable(LOG, online.copy().withColor(COLOR_TEXT),
                            Component.translatable(key, SystemsBoot.keys(key).stream().map(Component::keybind).toArray())));
        }
    }

    /** Plays the boot for {@code online} from its start. */
    static void start(Component online) {
        what = online;
        left = SystemsBoot.TICKS;
    }

    /** The sensors fitted to {@code body}, in its mounts' order. */
    private static List<Item> sensors(BodyData body) {
        List<Item> out = new ArrayList<>();
        for (Map.Entry<BodyData.Mount, ItemStack> module : body.modules().entrySet()) {
            if (module.getKey().kind() == ModuleKind.SENSOR && !module.getValue().isEmpty()) {
                out.add(module.getValue().getItem());
            }
        }
        return out;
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
}
