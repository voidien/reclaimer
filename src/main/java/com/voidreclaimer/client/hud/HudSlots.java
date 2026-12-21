package com.voidreclaimer.client.hud;

import java.util.List;

/**
 * Where the HUD's stacking slots sit (docs/design/ui.md, "HUD slots"). A slot holds pieces in a fixed order, each placed against the one
 * before it, so two never overlap however many show, and each is cut to the room the slot has. Plain numbers, so the overlap test
 * ({@code HudSlotsTest}) needs no game.
 */
public final class HudSlots {
    /** Half the vanilla hotbar's width: it is drawn from the screen's middle less this. */
    public static final int HOTBAR_HALF = 91;
    /** The hotbar's height, up from the bottom of the screen. */
    public static final int HOTBAR_HEIGHT = 22;
    /** Between the hotbar's right end and the stack beside it. */
    public static final int BESIDE_HOTBAR = 5;
    /** Kept clear along the screen's edge. */
    public static final int EDGE = 2;
    /** The top of the stack at the top centre when no boss bar shows. */
    public static final int TOP = 4;
    /** A vanilla boss bar's width and height (its name is over it). */
    public static final int BOSS_WIDTH = 182;
    public static final int BOSS_BAR = 5;
    /** Between the last boss bar and the stack at the top centre. */
    public static final int UNDER_BOSS = 3;
    /** Between the stack at the top centre and the dust meter at the top left. */
    public static final int BESIDE_METER = 4;
    /**
     * Where vanilla starts the stacks over the hotbar's two halves ({@code Gui.leftHeight} and {@code rightHeight}): the next 9 px row
     * there is drawn from {@code guiHeight} less the height, and each row adds 10 to it.
     */
    public static final int OVER_HOTBAR = 39;
    /** The ten energy cells, ending at the hotbar's right end. */
    public static final int ENERGY_WIDTH = 81;
    /** Vanilla's chat ends this far over the screen's bottom. */
    public static final int CHAT_BOTTOM = 40;
    /** Between the chat and what it rises over. */
    public static final int CHAT_GAP = 1;
    /** Half the pilot's attitude box, and the rows over it while on a ship (the vessel or where it is docked, the heading, then pitch and roll). */
    public static final int ATTITUDE_HALF = 22;
    public static final int ATTITUDE_ROWS = 3;
    /** Between the attitude box's outline and the hotbar's left end, and between it and the screen's bottom. */
    public static final int ATTITUDE_BESIDE = 10;
    public static final int ATTITUDE_ABOVE = 13;

    private HudSlots() {}

    /** Vanilla's action bar line (the overlay message): its text's top is this far over the Y it is centred on. */
    public static final int ACTION_BAR_TEXT_UP = 4;
    /** How far the action bar's backdrop reaches past its text on each side. */
    public static final int ACTION_BAR_PAD = 2;
    /** From one row of a wrapped action bar line to the next. */
    public static final int ACTION_BAR_PITCH = 11;
    /** The most rows a long action bar line wraps onto between what stands beside it; past that it is cut on one row. */
    public static final int ACTION_BAR_ROWS = 3;

    /** The Y vanilla centres the action bar line on: 68 over the bottom, or 9 over the stacks over the hotbar (NeoForge's shift). */
    public static int actionBarCentreY(int guiHeight, int leftHeight, int rightHeight) {
        return guiHeight - Math.max(Math.max(leftHeight, rightHeight) + 68 - 59, 68);
    }

    /** The bottom of the action bar's backdrop (its text 9 tall), centred on {@code centreY}: anything whose top is over it stands beside the line. */
    public static int actionBarBottom(int centreY) {
        return centreY - ACTION_BAR_TEXT_UP + 9 + ACTION_BAR_PAD;
    }

    /**
     * How many rows a long action bar line centred on {@code centreY} may wrap onto, its top row's backdrop no higher than {@code ceiling}
     * (the docking block's bottom while it shows): at least 1, at most {@link #ACTION_BAR_ROWS}.
     */
    public static int actionBarRows(int centreY, int ceiling) {
        int lastTop = centreY - ACTION_BAR_TEXT_UP - ACTION_BAR_PAD;
        return Math.max(1, Math.min(ACTION_BAR_ROWS, Math.floorDiv(lastTop - ceiling, ACTION_BAR_PITCH) + 1));
    }

    /**
     * The widest action bar text, centred on the screen as vanilla centres it, whose backdrop keeps a pixel clear of what stands beside it:
     * {@code clearLeft} is the first free X right of what is on the left, {@code clearRight} the first X taken on the right.
     */
    public static int actionBarRoom(int guiWidth, int clearLeft, int clearRight) {
        int centre = guiWidth / 2;
        int half = Math.min(centre - clearLeft, clearRight - centre) - ACTION_BAR_PAD - 1;
        return Math.max(0, 2 * half);
    }

    /** The left edge of the stack right of the hotbar. */
    public static int rightOfHotbarX(int guiWidth) {
        return guiWidth / 2 + HOTBAR_HALF + BESIDE_HOTBAR;
    }

    /**
     * How wide a piece of the body's cluster may be (the UI redo's bottom left, {@link BodyClusterLayer}): from the screen's left edge to
     * the hotbar, as the stack right of it has to the right edge. A longer line is cut.
     */
    public static int leftOfHotbarRoom(int guiWidth) {
        return Math.max(0, guiWidth / 2 - HOTBAR_HALF - BESIDE_HOTBAR - EDGE);
    }

    /**
     * Where the body's cluster ends at the bottom: the screen's bottom, or a pixel over the attitude indicator while it shows (at a Helm),
     * which stands bottom left of the hotbar.
     */
    public static int bodyClusterBottom(int guiHeight, boolean attitude, boolean onShip) {
        return attitude ? attitudeTop(guiHeight, onShip) - CHAT_GAP : guiHeight;
    }

    /** How wide a piece right of the hotbar may be, to the screen's edge: a longer line is cut. */
    public static int rightOfHotbarRoom(int guiWidth) {
        return Math.max(0, guiWidth - EDGE - rightOfHotbarX(guiWidth));
    }

    /**
     * The left edge of the vessel's cluster at the bottom right (the UI redo, {@link RightOfHotbarLayer}), its widest piece {@code widest}
     * wide: against the screen's right edge, {@link #EDGE} clear, as SE's ship cluster stands, and no wider than the room right of the
     * hotbar, so it never reaches left of {@link #rightOfHotbarX}.
     */
    public static int vesselClusterX(int guiWidth, int widest) {
        return vesselClusterX(guiWidth, widest, rightOfHotbarRoom(guiWidth));
    }

    /** As {@link #vesselClusterX(int, int)} with the room right of the hotbar {@code room}: the cluster's own frame when it has a size of its own ({@link HudScale#clusterRoom}). */
    public static int vesselClusterX(int guiWidth, int widest, int room) {
        return guiWidth - EDGE - Math.clamp(widest, 0, room);
    }

    /**
     * At a Helm the stack right of the hotbar has room at its top for one more line on the smallest screen (320 x 240 under a boss bar,
     * {@code HudSlotsTest}), the Leave Seat line's place. The hull row takes it while it warns ({@code hull}: the vessel's load near its
     * limit, n1118c-hud-ship-g, the default taken on n1120z-hull-load-slot); else the gravity felt while the Helm stands in a field
     * ({@code gravity}): the reminder of how to get up can wait. The G-force meter no longer takes it: it stands in the warning band at the
     * bottom left (the UI redo, {@link #warningBandBottom}). True while the Leave Seat line shows.
     */
    public static boolean leaveLineShows(boolean hull, boolean gravity) {
        return !hull && !gravity;
    }

    /** At a Helm, whether the gravity felt shows: it gives way to the hull row ({@link #leaveLineShows}). */
    public static boolean gravityShowsAtHelm(boolean hull) {
        return !hull;
    }

    /** Vanilla's selected item name stands at least this far over the bottom, and higher over taller stacks over the hotbar. */
    public static final int ITEM_NAME_LOWEST = 59;
    /** Vanilla's action bar line is centred at least this far over the bottom, and as far over the item name's place as this is over 59. */
    public static final int ACTION_BAR_LOWEST = 68;
    /** How far the action bar's backdrop reaches over its centre: its text from 4 px over, the backdrop 2 px more. */
    public static final int ACTION_BAR_REACH = 6;
    /** The centre notification line's height ({@link FallingLayer}): the font's. */
    public static final int FALLING_LINE = 9;

    /**
     * The top of the centre notification line ({@link FallingLayer}, the walking Mech's FALLING warning) for vanilla's stacks over the
     * hotbar {@code stacks} px tall ({@code Gui.leftHeight}, {@code rightHeight}, the taller): over the action bar's line and its backdrop,
     * its plate {@link #CHAT_GAP} clear, so the warning, the action bar and the selected item's name never cover each other.
     */
    public static int fallingTop(int guiHeight, int stacks) {
        int actionBar = guiHeight - Math.max(stacks + (ACTION_BAR_LOWEST - ITEM_NAME_LOWEST), ACTION_BAR_LOWEST);
        return actionBar - ACTION_BAR_REACH - CHAT_GAP - HudPlate.PAD - FALLING_LINE;
    }

    /** Between the warning band's plate and the body's cluster's plate under it. */
    public static final int WARNING_GAP = 1;

    /**
     * Where the warning band's lowest row ends (the UI redo's warning band, {@link BodyClusterLayer}): over the body's cluster on a plate of
     * its own, {@link #WARNING_GAP} clear of the cluster's plate, whose top (its pad included) is {@code clusterTop}; at {@code bottom},
     * where the cluster would start, when the cluster shows nothing ({@code clusterTop} null). Its rows stack upward from there in a
     * fixed order, so a warning that comes or goes never moves the cluster under it or takes another's row.
     */
    public static int warningBandBottom(int bottom, Integer clusterTop) {
        return clusterTop == null ? bottom : clusterTop - WARNING_GAP - HudPlate.PAD;
    }

    /**
     * The ceiling the body's cluster grows up to ({@link #fitting}) under the pinned objective's foot {@code objectiveBottom}, with the
     * warning band {@code band} px tall over it (0 when no warning shows): the band's plate and its gap are kept free, so the cluster leaves
     * out its top pieces before a warning goes.
     */
    public static int bodyClusterCeiling(int objectiveBottom, int band) {
        int ceiling = objectiveBottom + HudPlate.PAD + 1;
        return band > 0 ? ceiling + band + 2 * HudPlate.PAD + WARNING_GAP : ceiling;
    }

    /**
     * The highest the stack at the bottom left reaches however short the room, its plate included: the warning band's rows whole from
     * {@code bottom} ({@code band} px, 0 for none), or with no warning the body's cluster's lowest piece ({@code lowest} px, 0 for none),
     * which always shows ({@link #bodyClusterKept}). A folded hint's line under the pinned objective keeps above it ({@link #foldFits}).
     */
    public static int leastStackTop(int bottom, int lowest, int band) {
        if (band > 0) {
            return bottom - band - HudPlate.PAD;
        }
        return lowest > 0 ? bottom - lowest - HudPlate.PAD : bottom;
    }

    /**
     * Whether a folded hint's line under the pinned objective, its plate's foot at {@code foldFoot}, shows: only where it keeps a pixel over
     * the least the stack at the bottom left takes ({@link #leastStackTop}), which never gives way; the body's cluster's top pieces then
     * wait for it, as for the objective (sat-card-fold, 2026-12-20: at a Helm on a ship at 320 x 240 the line met the warning band).
     */
    public static boolean foldFits(int foldFoot, int leastStackTop) {
        return foldFoot + 1 <= leastStackTop;
    }

    /** The tops of pieces {@code heights} tall, stacked upward in order from {@code bottom}: the first is the lowest. */
    public static int[] up(int bottom, int... heights) {
        int[] tops = new int[heights.length];
        int edge = bottom;
        for (int i = 0; i < heights.length; i++) {
            edge -= heights[i];
            tops[i] = edge;
        }
        return tops;
    }

    /**
     * How many of a stack's pieces {@code heights} tall, stacked upward in order from {@code bottom}, keep below {@code ceiling}: the ones
     * after them, at the top of the stack, are left out. The lowest always shows. The body's cluster grows up no higher than the pinned
     * objective's foot this way, leaving out the dust meter first (the UI redo, ui-cluster-meter).
     */
    public static int fitting(int bottom, int ceiling, int... heights) {
        int edge = bottom;
        int kept = 0;
        for (int height : heights) {
            if (kept > 0 && edge - height < ceiling) {
                break;
            }
            edge -= height;
            kept++;
        }
        return kept;
    }

    /**
     * How many of the body's cluster's pieces show ({@link #fitting}) under {@code ceiling}, with the warning band over it while
     * {@code band} shows: the band keeps its room before any of the cluster, so with a warning showing even the lowest piece waits when it
     * would reach past the ceiling (at a Helm on a ship on the smallest GUI, the tether and the G-force meter over the tool module).
     */
    public static int bodyClusterKept(int bottom, int ceiling, boolean band, int... heights) {
        if (band && heights.length > 0 && bottom - heights[0] < ceiling) {
            return 0;
        }
        return fitting(bottom, ceiling, heights);
    }

    /** The top of the stack at the top centre, under the boss bars when they show ({@code bossBottom} 0 when none). */
    public static int topCentreTop(int bossBottom) {
        return Math.max(TOP, bossBottom + UNDER_BOSS);
    }

    /** Where the stack at the top centre goes across: from x {@code left}, {@code room} wide, its pieces centred in it. */
    public record Band(int left, int room) {
        public int centre() {
            return left + room / 2;
        }
    }

    /**
     * The band the stack at the top centre goes in, for its widest piece {@code widest}: centred on the screen, moved right just enough to
     * clear the dust meter at the top left ({@code meterRight}, 0 when it isn't shown), and as wide as it can be on both sides of its centre
     * within the screen less its edges. A piece wider than the band is cut.
     */
    public static Band topCentreBand(int guiWidth, int widest, int meterRight) {
        return topCentreBand(guiWidth, widest, meterRight, guiWidth);
    }

    /**
     * {@link #topCentreBand(int, int, int)} with something at the top right too (the signal bars, the map under them), starting at
     * {@code cornerLeft}, the screen's width when nothing shows there: the band also moves left just enough to clear it, and when it
     * can clear only one side it sits midway between the two. A piece wider than the band wraps or is cut.
     */
    public static Band topCentreBand(int guiWidth, int widest, int meterRight, int cornerLeft) {
        int left = meterRight > 0 ? meterRight + BESIDE_METER : EDGE;
        int right = Math.max(left, cornerLeft < guiWidth ? cornerLeft - BESIDE_METER : guiWidth - EDGE);
        int halfWidest = (widest + 1) / 2;
        int centre = left + halfWidest <= right - halfWidest ? Math.clamp(guiWidth / 2, left + halfWidest, right - halfWidest) : (left + right) / 2;
        int half = Math.max(0, Math.min(centre - left, right - centre));
        return new Band(centre - half, 2 * half);
    }

    /** The tops of pieces {@code heights} tall, stacked downward in order from {@code top}: the first is the highest. */
    public static int[] down(int top, int... heights) {
        int[] tops = new int[heights.length];
        int edge = top;
        for (int i = 0; i < heights.length; i++) {
            tops[i] = edge;
            edge += heights[i];
        }
        return tops;
    }

    /** Whether a health bar {@code healthWidth} wide, from the hotbar's left end, ends at least a pixel short of the energy cells. */
    public static boolean healthBesideEnergy(int healthWidth) {
        return healthWidth + 1 < 2 * HOTBAR_HALF - ENERGY_WIDTH;
    }

    /**
     * The stack over the hotbar's right half ({@code Gui.rightHeight}) once a health bar {@code healthWidth} by {@code healthHeight} is drawn
     * from {@code leftHeight}: as it was while the bar ends beside the energy cells, otherwise high enough that the cells' 9 px end a pixel
     * over the bar's outline.
     */
    public static int rightHeightOverHealth(int rightHeight, int leftHeight, int healthWidth, int healthHeight) {
        return healthBesideEnergy(healthWidth) ? rightHeight : Math.max(rightHeight, leftHeight + healthHeight + 2);
    }

    /** The centre of the pilot's attitude box, left of the hotbar near the screen's bottom. */
    public static int attitudeX(int guiWidth) {
        return guiWidth / 2 - HOTBAR_HALF - ATTITUDE_BESIDE - ATTITUDE_HALF - 1;
    }

    public static int attitudeY(int guiHeight) {
        return guiHeight - ATTITUDE_ABOVE - ATTITUDE_HALF - 1;
    }

    /** The top of the attitude box's outline, or of the rows over it while on a ship. */
    public static int attitudeTop(int guiHeight, boolean onShip) {
        int box = attitudeY(guiHeight) - ATTITUDE_HALF - 1;
        return onShip ? box - 1 - ATTITUDE_ROWS * HudPiece.ROW : box;
    }

    /** Something at the bottom of the screen the chat rises over: from x {@code left} rightward, its top at {@code top}. */
    public record Below(int left, int top) {}

    /** The stack over the hotbar's left half, from vanilla's {@code Gui.leftHeight}: its top is a row under where the next row would go. */
    public static Below overHotbarLeft(int guiWidth, int guiHeight, int leftHeight) {
        return new Below(guiWidth / 2 - HOTBAR_HALF, guiHeight - leftHeight + HudPiece.ROW);
    }

    /** The stack over the hotbar's right half (the energy cells, vanilla's air), from {@code Gui.rightHeight}. */
    public static Below overHotbarRight(int guiWidth, int guiHeight, int rightHeight) {
        return new Below(guiWidth / 2 + HOTBAR_HALF - ENERGY_WIDTH, guiHeight - rightHeight + HudPiece.ROW);
    }

    /** The chat's right edge: from {@code posX}, its lines {@code chatWidth} wide in a background 12 px wider, all at {@code scale}. */
    public static int chatRight(int posX, int chatWidth, double scale) {
        return posX + (int) Math.ceil((Math.ceil(chatWidth / scale) + 12) * scale);
    }

    /**
     * Where the chat's lowest line ends: vanilla's {@link #CHAT_BOTTOM} over the screen's bottom, or a pixel over the highest top of what
     * it reaches below. The chat starts at the screen's left edge, so it reaches what starts left of {@code chatRight}.
     */
    public static int chatBottom(int chatRight, int guiHeight, List<Below> below) {
        int bottom = guiHeight - CHAT_BOTTOM;
        for (Below thing : below) {
            if (chatRight > thing.left()) {
                bottom = Math.min(bottom, thing.top() - CHAT_GAP);
            }
        }
        return bottom;
    }

    /**
     * The Y for NeoForge's chat event ({@code CustomizeGuiOverlayEvent.Chat}, given {@code posY}) that ends the chat at {@code bottom}, or
     * {@code posY} when that is as high already. NeoForge 21.1 moves the chat by the change in Y divided by the chat's scale, so the change
     * is multiplied back.
     */
    public static int chatPosY(int posY, int guiHeight, int bottom, double scale) {
        int vanilla = guiHeight - CHAT_BOTTOM;
        return Math.min(posY, vanilla - (int) Math.ceil((vanilla - bottom) * scale));
    }
}
