package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.client.debug.BackdropCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.GuiSpriteManager;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import org.joml.Matrix4f;

/**
 * The one look of every screen of ours (kit 3, {@code docs/design/ui.md}): the sprites in {@code textures/gui/sprites/kit/} and the
 * helpers screens draw them with, thin andesite frames with brass studs. Kit 2's circuit panel and button (the owner's art of
 * 2026-11-03) lie beside them, drawn by nothing since 2026-12-23.
 */
public final class Kit {
    public static final ResourceLocation SLOT = VoidReclaimer.id("kit/slot");
    public static final ResourceLocation SLOT_LIT = VoidReclaimer.id("kit/slot_lit");
    /**
     * Kit 3's thin frame (the UI redo, row n1202k-ui-art-kit): a 1 px dark outline, a 1 px andesite rim and brass corner studs round a
     * see-through middle, a nine-slice with a {@link #THIN_BORDER} px border, drawn in code.
     */
    public static final ResourceLocation THIN_PANEL = VoidReclaimer.id("kit/thin_panel");
    /** How far in the thin frame's corner studs reach. */
    public static final int THIN_BORDER = 4;
    /** How far a thin panel reaches out round its content when there is room: content starts 4 px clear of the studs. */
    public static final int THIN_MARGIN = THIN_BORDER + 4;
    /** How far in the panel's plain middle starts. */
    public static final int BORDER = 24;
    /** How far the frame reaches out round a screen's content when there is room: content laid out 6 px in then starts on the plain middle. */
    public static final int MARGIN = BORDER - 6;

    // Colours taken from the kit's own pixels.
    public static final int OUTLINE = 0xFF1E182F;
    public static final int RIM = 0xFF556785;
    public static final int INSET = 0xFF2A2332;
    public static final int ROW = 0xFF2B2E40;
    public static final int ROW_SELECTED = 0xFF2C5D86;
    public static final int CYAN = 0xFF43D5EA;
    public static final int CYAN_DIM = 0xFF2C5D86;
    /** The style guide's caution: a warning the player can do something about. */
    public static final int CAUTION = 0xFFF2A33A;
    /** The new-design dot ({@link #newDot}). */
    public static final int NEW = 0xFFF4FAFF;
    /**
     * The HUD's dark ground: the redo's space iron (docs/design/ui.md, "Redo (2026-12)"), the fill of the plates behind the HUD's
     * clusters, and what a colour from data is lifted against until it reads ({@link Contrast#readable}).
     */
    public static final int HUD_GROUND = 0xFF101820;
    /** The tint over the world behind our screens: black at a quarter, light enough that the world shows through ({@link #backdrop}). */
    public static final int BACKDROP_TINT = 0x40000000;
    /** Kit 3's andesite: the thin frame's rim and a pane's edge. */
    public static final int ANDESITE = 0xFF5B6166;

    // The one set of text colours every screen uses (the style guide in docs/design/ui.md). Each reads at 4.5:1 or better on the kit's plum (KitColoursTest).
    /** Plain text: andesite's light. */
    public static final int TEXT = 0xFFF4F6F7;
    /** Labels, hints and what is not available now: andesite's mid. */
    public static final int DIM = 0xFF959A9C;
    /** Titles and what the AI can act on: the light AI cyan, as {@link #CYAN} is for bars, rims and marks. */
    public static final int ACCENT = 0xFF8BE8F7;
    /** Ready, done or better: the status green. */
    public static final int OK = 0xFF5BD16A;
    /**
     * Empty or broken: the status red, one red for text and marks alike (the owner's answer of 2026-11-07, over a lighter tint for text).
     * It reads at about 2.7:1 on the plum, so it goes on short words only. Red never means a warning the player can act on: that is
     * {@link #CAUTION}.
     */
    public static final int CRITICAL = 0xFFC8363B;

    private Kit() {}

    /** A container screen drawn in the kit's frame, which reaches outside its slots area: a recipe viewer keeps clear of the whole frame. */
    public interface Framed {
        Rect2i frameArea();

        /** Every area the screen's frames cover, for a screen drawn in several panels; one, {@link #frameArea}, unless it says more. */
        default List<Rect2i> frameAreas() {
            return List.of(frameArea());
        }
    }

    /** The area a frame of {@code margin} covers round a panel at x, y. */
    public static Rect2i area(int x, int y, int width, int height, int margin) {
        return new Rect2i(x - margin, y - margin, width + 2 * margin, height + 2 * margin);
    }

    /**
     * How far the frame reaches out round content of this size: {@link #MARGIN}, or less on a screen with no room for it (a 720p
     * window at GUI scale 3 is 240 tall, and the Replicator 236), where the frame's band shows inside the content's margins instead.
     */
    public static int margin(int contentWidth, int contentHeight, int screenWidth, int screenHeight) {
        return Math.max(0, Math.min(MARGIN, Math.min((screenWidth - contentWidth) / 2, (screenHeight - contentHeight) / 2)));
    }

    /**
     * What a screen of ours draws behind itself in place of vanilla's blur and dark menu texture (the UI redo, row n1202k-ui-backdrop):
     * a light tint, so the world shows through. Under {@code /vrclient backdrop} a stand-in scene goes under the tint
     * ({@link BackdropCheck}). A screen calls it from {@code renderMenuBackground} and draws no blur; a container screen, whose
     * {@code renderBackground} never calls those two, from {@code renderTransparentBackground} (the Matter Extractor).
     */
    public static void backdrop(GuiGraphics graphics, int width, int height) {
        BackdropCheck.draw(graphics, width, height);
        graphics.fill(0, 0, width, height, BACKDROP_TINT);
    }

    /** {@link #margin} for kit 3's thin panel: {@link #THIN_MARGIN}, or less on a screen with no room for it. */
    public static int thinMargin(int contentWidth, int contentHeight, int screenWidth, int screenHeight) {
        return Math.max(0, Math.min(THIN_MARGIN, Math.min((screenWidth - contentWidth) / 2, (screenHeight - contentHeight) / 2)));
    }

    /**
     * Kit 3's panel round content at x, y, reaching out by {@code margin} (the UI redo, rows n1202k-ui-art-kit and n1202k-ui-backdrop):
     * a middle of the HUD's ground as solid as the client config's screen opacity says, under the thin frame. The fill carries its alpha
     * in its own colour, so batching mods draw it the same.
     */
    public static void panel(GuiGraphics graphics, int x, int y, int width, int height, int margin) {
        int x0 = x - margin;
        int y0 = y - margin;
        int x1 = x + width + margin;
        int y1 = y + height + margin;
        graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, ScreenOpacity.of(HUD_GROUND, ClientConfig.SCREEN_OPACITY.get()));
        frame(graphics, THIN_PANEL, x0, y0, x1 - x0, y1 - y0);
    }

    /**
     * A pane inside a kit 3 panel: the HUD's ground again at the screen opacity, so it reads as a darker well where the world shows
     * through less, in an andesite edge. Kit 3's {@link #inset}.
     */
    public static void pane(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        graphics.fill(x0, y0, x1, y1, ScreenOpacity.of(HUD_GROUND, ClientConfig.SCREEN_OPACITY.get()));
        graphics.renderOutline(x0, y0, x1 - x0, y1 - y0, ANDESITE);
    }

    /** A kit 3 control's face and 1 px edge ({@link ThinLook}): the face at {@code percent} solid, the edge solid. */
    public static void thin(GuiGraphics graphics, int x0, int y0, int x1, int y1, ThinLook look, int percent) {
        graphics.fill(x0, y0, x1, y1, ScreenOpacity.of(look.fill(), percent));
        graphics.renderOutline(x0, y0, x1 - x0, y1 - y0, look.edge());
    }

    /** A box inside a panel: the kit's dark plum, edged in steel. */
    public static void inset(GuiGraphics graphics, int x0, int y0, int x1, int y1) {
        graphics.fill(x0, y0, x1, y1, INSET);
        graphics.renderOutline(x0, y0, x1 - x0, y1 - y0, RIM);
    }

    /**
     * A card for a toast or a hint, in kit 3 (the UI redo's step 16, "hint card and toasts restyled"): the HUD's ground as solid as the
     * screens' opacity says ({@link #cardGround}), so the world shows through it as through a kit 3 panel, in a 1 px andesite edge, with a
     * 2 px cyan bar down its left inside the edge. Text starts at x + 8 and stays solid.
     */
    public static void card(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, cardGround(ClientConfig.SCREEN_OPACITY.get()));
        graphics.renderOutline(x, y, width, height, ANDESITE);
        graphics.fill(x + 1, y + 1, x + 3, y + height - 1, CYAN);
    }

    /**
     * A card's ground at the screens' opacity {@code percent}: the HUD's ground, as a kit 3 panel's middle, but never less solid than
     * {@link #CARD_FLOOR}: a toast or a hint has no backdrop tint under it, and its words must read over a sun.
     */
    public static int cardGround(int percent) {
        return ScreenOpacity.of(HUD_GROUND, Math.max(percent, CARD_FLOOR));
    }

    /** The least solid a card's ground gets, in percent, whatever the screens' opacity: every text colour reads on it over a sun. */
    static final int CARD_FLOOR = 90;

    /** The size of {@link #newDot}. */
    public static final int DOT = 5;

    /**
     * The mark on something new (a design not yet seen, and its tab): a white dot in an outline, {@link #DOT} px across, its top left at
     * {@code x, y}. White, as the frame's cyan rivets would hide a cyan one. Drawn in front of items, so it can sit on a slot's corner.
     */
    public static void newDot(GuiGraphics graphics, int x, int y) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        graphics.fill(x, y, x + DOT, y + DOT, OUTLINE);
        graphics.fill(x + 1, y + 1, x + DOT - 1, y + DOT - 1, NEW);
        graphics.pose().popPose();
    }

    /** The width of {@link #scrollBar}. */
    public static final int SCROLL_BAR = 4;

    /**
     * A list's scroll bar with its left edge at {@code x} ({@link ScrollBar} has the track and the thumb): an outline-dark track and a steel
     * thumb, cyan while held. Nothing for a list that fits.
     */
    public static void scrollBar(GuiGraphics graphics, int x, ScrollBar bar, int offset, boolean held) {
        if (!bar.needed()) {
            return;
        }
        graphics.fill(x, bar.top(), x + SCROLL_BAR, bar.top() + bar.height(), OUTLINE);
        int thumbTop = bar.thumbTop(offset);
        graphics.fill(x, thumbTop, x + SCROLL_BAR, thumbTop + bar.thumbHeight(), held ? CYAN : RIM);
    }

    /** An 18x18 item slot: its item goes at x + 1, y + 1. Lit for a chosen one. */
    public static void slot(GuiGraphics graphics, int x, int y, boolean lit) {
        sprite(graphics, lit ? SLOT_LIT : SLOT, x, y, 18, 18);
    }

    /** Text on a dark plate, so it reads on any part of the frame. */
    public static void label(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        graphics.fill(x - 2, y - 2, x + font.width(text) + 2, y + 9, 0xC0000000 | (OUTLINE & 0xFFFFFF));
        graphics.drawString(font, text, x, y, color, false);
    }

    /** {@link #label(GuiGraphics, Font, Component, int, int, int)} for one line of a text broken into several. */
    public static void label(GuiGraphics graphics, Font font, net.minecraft.util.FormattedCharSequence text, int x, int y, int color) {
        graphics.fill(x - 2, y - 2, x + font.width(text) + 2, y + 9, 0xC0000000 | (OUTLINE & 0xFFFFFF));
        graphics.drawString(font, text, x, y, color, false);
    }

    /**
     * A nine-slice sprite drawn in one go, its edges and middle stretched ({@link NineCells}) where vanilla lays them as tiles, each a draw
     * of its own: the thin frame's 4 px see-through middle was some 6,000 draws round the Replicator, 26 of its 30 ms a frame. For a
     * sprite whose edges are the same all along, as a frame's are: it looks the same. A resource pack's own borders hold.
     */
    static void frame(GuiGraphics graphics, ResourceLocation id, int x, int y, int width, int height) {
        GuiSpriteManager sprites = Minecraft.getInstance().getGuiSprites();
        TextureAtlasSprite sprite = sprites.getSprite(id);
        if (!(sprites.getSpriteScaling(sprite) instanceof GuiSpriteScaling.NineSlice slice)) {
            sprite(graphics, id, x, y, width, height);
            return;
        }
        List<NineCells.Cell> cells = NineCells.of(width, height, slice.width(), slice.height(), slice.border().left(), slice.border().top(),
                slice.border().right(), slice.border().bottom());
        if (cells.isEmpty()) {
            return;
        }
        Matrix4f pose = graphics.pose().last().pose();
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (NineCells.Cell cell : cells) {
            float x0 = x + cell.x();
            float y0 = y + cell.y();
            float x1 = x0 + cell.width();
            float y1 = y0 + cell.height();
            float u0 = sprite.getU((float) cell.u() / slice.width());
            float u1 = sprite.getU((float) (cell.u() + cell.uWidth()) / slice.width());
            float v0 = sprite.getV((float) cell.v() / slice.height());
            float v1 = sprite.getV((float) (cell.v() + cell.vHeight()) / slice.height());
            buffer.addVertex(pose, x0, y0, 0).setUv(u0, v0);
            buffer.addVertex(pose, x0, y1, 0).setUv(u0, v1);
            buffer.addVertex(pose, x1, y1, 0).setUv(u1, v1);
            buffer.addVertex(pose, x1, y0, 0).setUv(u1, v0);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        RenderSystem.disableBlend();
    }

    /** A sprite with transparent edges, with blending on for it alone. */
    static void sprite(GuiGraphics graphics, ResourceLocation sprite, int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        graphics.blitSprite(sprite, x, y, width, height);
        RenderSystem.disableBlend();
    }
}
