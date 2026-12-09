package com.voidreclaimer.client.hud;

import java.util.List;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.display.HoloMapImage;
import com.voidreclaimer.link.SignalMapper;
import com.voidreclaimer.network.KnownBlackHolesPayload;
import com.voidreclaimer.network.SignalMapperPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.MapColor;

/**
 * A Signal Mapper's map: coverage round the body, under the signal bars, and the found black holes (black holes Phase 3 PR 1b), where they
 * lie or on the rim toward them. An ion storm blinds it, as it does any sensor.
 */
public final class SignalMapperLayer {
    private static final ResourceLocation MAP = VoidReclaimer.id("signal_mapper");
    private static final int MARGIN = 6;
    /** Clear of the signal bars above it. */
    private static final int TOP = 26;
    private static final int BACKGROUND = 0x70000000;
    private static final int FRAME = 0x60000000 | Kit.CYAN & 0xFFFFFF;
    private static final int TEXT = Kit.TEXT;
    /** Between the map's frame and its label. */
    private static final int LABEL_GAP = 3;
    /** How wide the nearest signal's words wrap under the map (relic-signal-words), in GUI pixels. */
    private static final int WORDS_WIDTH = 150;
    /** The lines the nearest signal's words took when last drawn, so what goes under the map goes under them too. */
    private static int wordLines;
    /** Its size from the screen's top right corner, its frame and the label under it included ({@link HudScale#topRight}). */
    static final int WIDTH = MARGIN + HoloMapImage.SIZE + 1;
    static final int HEIGHT = TOP + HoloMapImage.SIZE + LABEL_GAP + 9;
    /** Maps arrive every two seconds: after this the body has lost its Mapper, or the world has changed. */
    private static final int STALE_TICKS = 100;

    private static DynamicTexture texture;
    private static SignalMapperPayload waiting;
    private static int radius;
    /** Where the body was as the shown map arrived, and the waiting one: the server draws the map round it. */
    private static double centreX;
    private static double centreZ;
    private static double waitingX;
    private static double waitingZ;
    /** A game time no map was heard at: far enough before 0 that a new world's first ticks are not within {@link #STALE_TICKS} of it. */
    private static final long NEVER = -1_000_000L;
    private static long heardAt = NEVER;
    /** What the swarm's mapping satellites see round the body (swarm-mapping-marks), as last sent. */
    private static List<com.voidreclaimer.dyson.SwarmMapping.Mark> swarmMarks = List.of();

    static {
        // i102, 2026-11-12: a world joined within STALE_TICKS of the last map's game time showed the old world's map until its own came.
        com.voidreclaimer.client.ClientResets.register("signal map", () -> (texture == null ? 0 : 1) + (waiting == null ? 0 : 1) + swarmMarks.size(), () -> {
            waiting = null;
            swarmMarks = List.of();
            heardAt = NEVER;
            radius = 0;
            if (texture != null) {
                Minecraft.getInstance().getTextureManager().release(MAP);
                texture = null;
            }
        });
    }

    private SignalMapperLayer() {}

    /** Installed as {@link SignalMapperPayload#clientHandler}. */
    public static void onMap(SignalMapperPayload payload) {
        waiting = payload;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            waitingX = mc.player.getX();
            waitingZ = mc.player.getZ();
        }
        heardAt = mc.level == null ? NEVER : mc.level.getGameTime();
    }

    /** Installed as {@link com.voidreclaimer.network.SwarmMarksPayload#clientHandler}. */
    public static void onSwarmMarks(com.voidreclaimer.network.SwarmMarksPayload payload) {
        swarmMarks = List.copyOf(payload.marks());
    }

    /** How far the map reaches in from the screen's right edge, in the corner's frame ({@link HudScale#topRight}); 0 while it doesn't show. */
    static int width(Minecraft mc) {
        return shown(mc) && (texture != null || waiting != null) ? WIDTH : 0;
    }

    /** Where the map and its label end, in the corner's frame; 0 while it doesn't show. The Swarm Uplink's lines go under it. */
    static int bottom(Minecraft mc) {
        return width(mc) > 0 ? TOP + HoloMapImage.SIZE + LABEL_GAP + mc.font.lineHeight * (1 + wordLines) : 0;
    }

    private static boolean shown(Minecraft mc) {
        return !mc.options.hideGui && com.voidreclaimer.ClientConfig.SIGNAL_MAP.get() && mc.level != null && mc.getCameraEntity() instanceof Player player && SignalMapper.has(player)
                && Math.abs(mc.level.getGameTime() - heardAt) <= STALE_TICKS && WeatherScramble.of(mc.level) <= 0f;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (!shown(mc)) {
            wordLines = 0;
            return;
        }
        SignalMapperPayload next = waiting;
        if (next != null) {
            waiting = null;
            show(mc, next);
        }
        if (texture == null) {
            return;
        }
        int x = graphics.guiWidth() - MARGIN - HoloMapImage.SIZE;
        graphics.fill(x - 1, TOP - 1, x + HoloMapImage.SIZE + 1, TOP + HoloMapImage.SIZE + 1, HudBackground.of(BACKGROUND));
        graphics.renderOutline(x - 1, TOP - 1, HoloMapImage.SIZE + 2, HoloMapImage.SIZE + 2, FRAME);
        RenderSystem.enableBlend();
        graphics.blit(MAP, x, TOP, 0f, 0f, HoloMapImage.SIZE, HoloMapImage.SIZE, HoloMapImage.SIZE, HoloMapImage.SIZE);
        RenderSystem.disableBlend();
        drawSwarmMarks(graphics, x, mc);
        drawBlackHoles(graphics, x);
        drawSignals(graphics, x, mc);
        Component label = Component.translatable("hud.void_reclaimer.signal_mapper", radius);
        graphics.drawString(mc.font, label, x + HoloMapImage.SIZE - mc.font.width(label), TOP + HoloMapImage.SIZE + LABEL_GAP, TEXT);
        wordLines = drawWords(graphics, x + HoloMapImage.SIZE, TOP + HoloMapImage.SIZE + LABEL_GAP + mc.font.lineHeight, mc);
        int left = wordLines > 0 ? Math.min(x - 1, x + HoloMapImage.SIZE - WORDS_WIDTH) : x - 1;
        HudKeepOut.claim("signal_map", graphics, left, 0, graphics.guiWidth(), TOP + HoloMapImage.SIZE + LABEL_GAP + mc.font.lineHeight * (1 + wordLines));
    }

    /**
     * The found black holes, from {@link BlackHoleMarkLayer#known()}: in deep space where they lie on the map, or on its rim toward them;
     * on Earth (the owner's answer of 2026-11-14) by the same x and z, which puts them on the rim as a reminder of what is known out there.
     */
    private static void drawBlackHoles(GuiGraphics graphics, int left) {
        for (KnownBlackHolesPayload.Known hole : BlackHoleMarkLayer.known().holes()) {
            MapMarks.Spot spot = MapMarks.place(hole.centre().x - centreX, hole.centre().z - centreZ, radius);
            MarkerShape.BLACK_HOLE.draw(graphics, left + spot.x(), TOP + spot.y(), BlackHoleMarkLayer.COLOUR);
        }
    }

    /**
     * What the swarm's mapping satellites see (swarm-mapping-marks): each wreck as a relic's diamond in its signal kind's colour, each black
     * hole as a found one is, where it lies or on the rim toward it. Drawn first, so a found black hole and the scanner's arcs lie on top.
     */
    private static void drawSwarmMarks(GuiGraphics graphics, int left, Minecraft mc) {
        for (com.voidreclaimer.dyson.SwarmMapping.Mark mark : swarmMarks) {
            MapMarks.Spot spot = MapMarks.place(mark.x() - centreX, mark.z() - centreZ, radius);
            if (mark.blackHole()) {
                MarkerShape.BLACK_HOLE.draw(graphics, left + spot.x(), TOP + spot.y(), BlackHoleMarkLayer.COLOUR);
            } else {
                int colour = SignalArc.colour(mc.level == null ? null : mc.level.registryAccess(), mark.signal().orElse(com.voidreclaimer.api.relic.RelicSignal.DISTRESS));
                MarkerShape.RELIC.draw(graphics, left + spot.x(), TOP + spot.y(), colour);
            }
        }
    }

    /**
     * The Relic Scanner's last marks (relic-signal-arc): an arc on the map's rim toward each wreck, in its signal kind's colour, narrowing
     * as the body closes in ({@link SignalArc}), with the relic's diamond at its middle.
     */
    private static void drawSignals(GuiGraphics graphics, int left, Minecraft mc) {
        List<com.voidreclaimer.relic.RelicScanner.Mark> marks = RelicScannerLayer.shownMarks(mc);
        if (marks.isEmpty() || mc.getCameraEntity() == null) {
            return;
        }
        net.minecraft.world.phys.Vec3 body = mc.getCameraEntity().position();
        double rim = HoloMapImage.SIZE / 2.0 - 3;
        int range = com.voidreclaimer.Config.RELIC_SCAN_RANGE.get();
        for (com.voidreclaimer.relic.RelicScanner.Mark mark : marks) {
            double east = mark.at().getX() + 0.5 - body.x;
            double south = mark.at().getZ() + 0.5 - body.z;
            double distance = net.minecraft.world.phys.Vec3.atCenterOf(mark.at()).distanceTo(body);
            int colour = SignalArc.colour(mc.level == null ? null : mc.level.registryAccess(), mark.signal());
            List<SignalArc.Pixel> arc = SignalArc.pixels(east, south, SignalArc.halfWidth(distance, range), HoloMapImage.SIZE, rim);
            for (SignalArc.Pixel pixel : arc) {
                graphics.fill(left + pixel.x(), TOP + pixel.y(), left + pixel.x() + 1, TOP + pixel.y() + 1, colour);
            }
            if (!arc.isEmpty()) {
                SignalArc.Pixel middle = arc.get(arc.size() / 2);
                MarkerShape.RELIC.draw(graphics, left + middle.x(), TOP + middle.y(), colour);
            }
        }
    }

    /**
     * The nearest scanned signal's broken words (relic-signal-words), under the map's label, right-aligned to the map and wrapped, in its
     * kind's colour: the far-heard words from anywhere, the rest filling in as the body closes in ({@link SignalWords}). A kind with no
     * words in the lang file (a datapack's own) shows none. Returns the lines drawn.
     */
    private static int drawWords(GuiGraphics graphics, int right, int top, Minecraft mc) {
        List<com.voidreclaimer.relic.RelicScanner.Mark> marks = RelicScannerLayer.shownMarks(mc);
        if (marks.isEmpty() || mc.getCameraEntity() == null) {
            return 0;
        }
        net.minecraft.world.phys.Vec3 body = mc.getCameraEntity().position();
        com.voidreclaimer.relic.RelicScanner.Mark nearest = null;
        double distance = Double.MAX_VALUE;
        for (com.voidreclaimer.relic.RelicScanner.Mark mark : marks) {
            double d = net.minecraft.world.phys.Vec3.atCenterOf(mark.at()).distanceTo(body);
            if (d < distance) {
                distance = d;
                nearest = mark;
            }
        }
        String key = "hud.void_reclaimer.signal_words." + nearest.signal().getNamespace() + "." + nearest.signal().getPath();
        if (!net.minecraft.client.resources.language.I18n.exists(key)) {
            return 0;
        }
        String heard = SignalWords.heard(net.minecraft.client.resources.language.I18n.get(key), SignalWords.closeness(distance, com.voidreclaimer.Config.RELIC_SCAN_RANGE.get()));
        int colour = SignalArc.colour(mc.level == null ? null : mc.level.registryAccess(), nearest.signal());
        List<net.minecraft.util.FormattedCharSequence> lines = mc.font.split(Component.literal(heard), WORDS_WIDTH);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(mc.font, lines.get(i), right - mc.font.width(lines.get(i)), top + i * mc.font.lineHeight, colour);
        }
        return lines.size();
    }

    private static void show(Minecraft mc, SignalMapperPayload map) {
        if (map.image().length != HoloMapImage.SIZE * HoloMapImage.SIZE) {
            return;
        }
        centreX = waitingX;
        centreZ = waitingZ;
        if (texture == null) {
            texture = new DynamicTexture(HoloMapImage.SIZE, HoloMapImage.SIZE, false);
            mc.getTextureManager().register(MAP, texture);
        }
        radius = map.radius();
        NativeImage pixels = texture.getPixels();
        for (int y = 0; y < HoloMapImage.SIZE; y++) {
            for (int x = 0; x < HoloMapImage.SIZE; x++) {
                int packed = map.image()[y * HoloMapImage.SIZE + x] & 0xFF;
                // getColorFromPackedId gives ABGR, which is what NativeImage holds; 0 is clear.
                pixels.setPixelRGBA(x, y, packed == 0 ? 0 : MapColor.getColorFromPackedId(packed));
            }
        }
        texture.upload();
    }
}
