package com.voidreclaimer.client.hud;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The vessel cluster's thrust coverage glyph (the UI redo, docs/design/ui.md, "Redo (2026-12)"; the 12-02 audit's "a 6-arrow cross where
 * dim arrows are uncovered axes, replacing 'ROLL L R PITCH U D'"): two small crosses side by side, MOVE and TURN, each with its caption
 * under it. Each arrow is one way the thrusters can push or turn, lit as the axis rows' words were ({@link PilotHudLayer#colour}): lit
 * from {@link PilotHudLayer#COVERED} of a full push, partly lit with any, dim with none.
 * <ul>
 * <li>MOVE: forward up, back down, left and right at the sides, and up and down as the small pair in the middle.</li>
 * <li>TURN: nose up and down, yaw left and right at the sides, and roll left and right as the wedges in the top corners.</li>
 * </ul>
 * The shapes are rows of pixels in a {@link #SIZE} square ({@link #rows}), pure, so {@code CoverageGlyphTest} checks that no two meet
 * and every way has one.
 */
final class CoverageGlyph {
    /** A cross's square, in GUI pixels. */
    static final int SIZE = 15;
    /** Between the cross and its caption, and between the two crosses' cells. */
    static final int CAPTION_GAP = 2;
    static final int CELL_GAP = 7;
    /** The whole piece's height: the crosses, the gap, the caption's line. */
    static final int HEIGHT = SIZE + CAPTION_GAP + 9;
    static final String CAPTION_KEY = "hud.void_reclaimer.pilot.glyph.";

    /** Where an arrow sits in the square and which way it points. */
    enum Shape { TOP, BOTTOM, LEFT, RIGHT, MIDDLE_UP, MIDDLE_DOWN, CORNER_LEFT, CORNER_RIGHT, CENTRE }

    /** One arrow: its shape and the way it shows, an index into the readout's {@code move} or {@code turn}. */
    record Arrow(Shape shape, int way) {}

    /** The readout's {@code move}: forward 0, back 1, right 2, left 3, up 4, down 5. */
    static final List<Arrow> MOVE = List.of(new Arrow(Shape.TOP, 0), new Arrow(Shape.BOTTOM, 1), new Arrow(Shape.LEFT, 3),
            new Arrow(Shape.RIGHT, 2), new Arrow(Shape.MIDDLE_UP, 4), new Arrow(Shape.MIDDLE_DOWN, 5));
    /** The readout's {@code turn}: roll right 0, roll left 1, nose up 2, nose down 3, yaw left 4, yaw right 5. */
    static final List<Arrow> TURN = List.of(new Arrow(Shape.TOP, 2), new Arrow(Shape.BOTTOM, 3), new Arrow(Shape.LEFT, 4),
            new Arrow(Shape.RIGHT, 5), new Arrow(Shape.CORNER_LEFT, 1), new Arrow(Shape.CORNER_RIGHT, 0));

    private CoverageGlyph() {}

    /** A shape's pixels as rows {x0, x1, y}, x1 not included, in the {@link #SIZE} square. */
    static int[][] rows(Shape shape) {
        return switch (shape) {
            case TOP -> new int[][] {{7, 8, 0}, {6, 9, 1}, {5, 10, 2}};
            case BOTTOM -> new int[][] {{5, 10, 12}, {6, 9, 13}, {7, 8, 14}};
            case LEFT -> new int[][] {{2, 3, 5}, {1, 3, 6}, {0, 3, 7}, {1, 3, 8}, {2, 3, 9}};
            case RIGHT -> new int[][] {{12, 13, 5}, {12, 14, 6}, {12, 15, 7}, {12, 14, 8}, {12, 13, 9}};
            case MIDDLE_UP -> new int[][] {{7, 8, 4}, {6, 9, 5}};
            case MIDDLE_DOWN -> new int[][] {{6, 9, 9}, {7, 8, 10}};
            case CORNER_LEFT -> new int[][] {{0, 3, 0}, {0, 2, 1}, {0, 1, 2}};
            case CORNER_RIGHT -> new int[][] {{12, 15, 0}, {13, 15, 1}, {14, 15, 2}};
            case CENTRE -> new int[][] {{7, 8, 7}};
        };
    }

    /** One cell's width: the cross, or its caption where that is wider. */
    static int cellWidth(int captionWidth) {
        return Math.max(SIZE, captionWidth);
    }

    /** The piece's width with captions {@code moveCaption} and {@code turnCaption} px wide. */
    static int width(int moveCaption, int turnCaption) {
        return cellWidth(moveCaption) + CELL_GAP + cellWidth(turnCaption);
    }

    /** The piece for the stack right of the hotbar, against the slot's right edge: MOVE, then TURN. */
    static HudPiece piece(double[] move, double[] turn) {
        Font font = Minecraft.getInstance().font;
        Component moveCaption = Component.translatable(CAPTION_KEY + "move");
        Component turnCaption = Component.translatable(CAPTION_KEY + "turn");
        int moveCell = cellWidth(font.width(moveCaption));
        int turnCell = cellWidth(font.width(turnCaption));
        int width = moveCell + CELL_GAP + turnCell;
        return new HudPiece(width, HEIGHT, (graphics, x, y, room) -> {
            int left = x + room - width;
            cell(graphics, font, left, y, moveCell, MOVE, move, moveCaption);
            cell(graphics, font, left + moveCell + CELL_GAP, y, turnCell, TURN, turn, turnCaption);
        });
    }

    private static void cell(GuiGraphics graphics, Font font, int x, int y, int cellWidth, List<Arrow> arrows, double[] reach,
            Component caption) {
        int cx = x + (cellWidth - SIZE) / 2;
        // Shadows first, a pixel down and right as the text's, so no arrow's shadow lies over another arrow.
        for (Arrow arrow : arrows) {
            draw(graphics, cx + 1, y + 1, arrow.shape(), shadow(colour(reach, arrow.way())));
        }
        draw(graphics, cx + 1, y + 1, Shape.CENTRE, shadow(PilotHudLayer.colour(0, 0)));
        for (Arrow arrow : arrows) {
            draw(graphics, cx, y, arrow.shape(), 0xFF000000 | colour(reach, arrow.way()));
        }
        draw(graphics, cx, y, Shape.CENTRE, 0xFF000000 | PilotHudLayer.colour(0, 0));
        graphics.drawCenteredString(font, caption, x + cellWidth / 2, y + SIZE + CAPTION_GAP, PilotHudLayer.colour(0, 0));
    }

    private static int colour(double[] reach, int way) {
        double r = way < reach.length ? reach[way] : 0;
        return PilotHudLayer.colour(r, r);
    }

    /** Vanilla's text shadow: the colour at a quarter, opaque. */
    static int shadow(int rgb) {
        return 0xFF000000 | (rgb & 0xFCFCFC) >> 2;
    }

    private static void draw(GuiGraphics graphics, int x, int y, Shape shape, int argb) {
        for (int[] row : rows(shape)) {
            graphics.fill(x + row[0], y + row[2], x + row[1], y + row[2] + 1, argb);
        }
    }
}
