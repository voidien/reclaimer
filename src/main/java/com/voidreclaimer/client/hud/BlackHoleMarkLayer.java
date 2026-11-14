package com.voidreclaimer.client.hud;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.ClientResets;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The black holes found in deep space, shown there only (black holes Phase 3, {@link KnownBlackHolesPayload}): a disc in a ring on or at the edge of the
 * screen for each, the nearest few labelled with how far off they are. Found black holes are known for good, so nothing blinds these
 * marks, not even an ion storm; {@link ModKeyMappings#TOGGLE_BLACK_HOLE_MARKS} hides and shows them.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class BlackHoleMarkLayer {
    /** The marks' lilac, shared by the Signal Map and the Probe Launcher's chart. */
    public static final int COLOUR = 0xFFCE93D8;
    private static final int MARGIN = 24;
    private static final int BOTTOM_MARGIN = 72;
    private static final int LABELLED = 3;

    private static volatile KnownBlackHolesPayload known = KnownBlackHolesPayload.NONE;
    /** Hidden by the key; stays as it is until the key is pressed again or the game closes. */
    private static boolean hidden;
    /** The marks nearest first, the nearest few labelled: sorted and measured once a tick. */
    private static final PerTick<List<EdgeMark>> SHOWN = new PerTick<>();

    static {
        ClientResets.register("black hole marks", () -> known.holes().size(), () -> known = KnownBlackHolesPayload.NONE);
    }

    private BlackHoleMarkLayer() {}

    /** Installed as {@link KnownBlackHolesPayload#clientHandler}. */
    public static void onKnown(KnownBlackHolesPayload payload) {
        known = payload;
    }

    /** What the server last said: deep space's found black holes, and whether this player is there. */
    public static KnownBlackHolesPayload known() {
        return known;
    }

    /** Whether the key has hidden the marks. */
    public static boolean hidden() {
        return hidden;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        KnownBlackHolesPayload told = known;
        List<KnownBlackHolesPayload.Known> marks = told.holes();
        // The client's own level too, not only the server's word: that comes once a second, so through a portal it lags by up to that.
        if (hidden || !told.here() || marks.isEmpty() || mc.options.hideGui || mc.level == null
                || !mc.level.dimension().equals(com.voidreclaimer.space.ModDimensions.DEEP_SPACE) || !(mc.getCameraEntity() instanceof Player player)) {
            return;
        }
        Vec3 eyes = player.getEyePosition();
        List<EdgeMark> shown = SHOWN.get(player, () -> EdgeMark.nearestFirst(marks, eyes, LABELLED, KnownBlackHolesPayload.Known::centre,
                mark -> COLOUR, (mark, distance) -> Component.translatable("hud.void_reclaimer.black_hole_mark", distance), mc.font::width));
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (EdgeMark mark : shown) {
            ScreenProjection.Point point = ScreenProjection.project(mc.gameRenderer.getMainCamera(), mark.at().subtract(eyes).normalize(), mc.options.fov().get(), width, height, MARGIN, BOTTOM_MARGIN);
            point = HudKeepOut.clear(point);
            MarkerShape.BLACK_HOLE.draw(graphics, point.x(), point.y(), mark.colour());
            if (mark.label() != null) {
                int textWidth = mark.labelWidth();
                int x = Mth.clamp(point.x() - textWidth / 2, 2, width - textWidth - 2);
                boolean up = point.y() > height / 2;
                int y = HudKeepOut.label(x, point.y() + (up ? -12 : 5), textWidth, up);
                graphics.drawString(mc.font, mark.label(), x, y, mark.colour());
            }
        }
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        while (ModKeyMappings.TOGGLE_BLACK_HOLE_MARKS.consumeClick()) {
            if (mc.player != null && mc.screen == null) {
                hidden = !hidden;
                mc.player.displayClientMessage(Component.translatable(hidden ? "message.void_reclaimer.black_hole_marks_hidden" : "message.void_reclaimer.black_hole_marks_shown"), true);
            }
        }
    }
}
