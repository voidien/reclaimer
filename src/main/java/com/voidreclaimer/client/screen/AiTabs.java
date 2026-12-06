package com.voidreclaimer.client.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;

/**
 * The one tab bar of the AI's own screens (UI 4.1; docs/design/ui.md, "The AI's screens"): Inventory, Replicator, Body, Codex and Control,
 * in that order and in the same place at the top of every one of them, the open tab lit. Under it each tab keeps a row of its own: the Replicator's
 * recipe categories as chips, the Body's Assembly button, the Codex's pages (Journal, Systems, Controls). E opens the Inventory and R the Replicator from anywhere in them; the key of the
 * tab already open closes.
 *
 * <p>The terminal's keys (the UI redo, rows n1202k-ui-terminal-key and n1202k-ui-prospector-key): K opens these screens on the tab they
 * were last closed on ({@link #last}, the Inventory until one closes this game) and closes them from any tab; the Body, Codex and Control
 * tabs have keys of their own, unbound at first, each opening its tab from the game or another tab and closing it from its own ({@link #closes}).
 */
public final class AiTabs {
    public static final int INVENTORY = 0;
    public static final int REPLICATOR = 1;
    public static final int BODY = 2;
    public static final int CODEX = 3;
    /** The Control Panel's tab (its own screen, {@link ControlScreen}): the machines the player can open from afar, more to come. */
    public static final int CONTROL = 4;
    /** A tab's room round its label, both sides together: a tab is its label's width and this. */
    static final int PAD = 8;
    /** The least room round a label, when the labels overflow the bar: the margin {@link KitButton} keeps inside each edge. */
    static final int TIGHT_PAD = 2 * KitButton.EDGE;
    static final int GAP = 2;
    /** Where the bar starts, from the panel's left, and the room it keeps on the right. */
    static final int SIDE = 6;
    /** The bar's top and height, from the panel's top: it sits in the frame's title row. */
    public static final int TOP = 2;
    public static final int HEIGHT = 14;
    /** The row under the bar: the Replicator's chips, the Body's Assembly button, the Codex's chips. */
    public static final int ROW_TOP = 19;
    public static final int ROW_HEIGHT = 14;
    /** The widest a chip gets, when there are few. */
    static final int CHIP_MOST = 56;
    private static final String[] KEYS = {"menu.void_reclaimer.inventory", "replicator.void_reclaimer.tab.replicator",
            "replicator.void_reclaimer.tab.body", "replicator.void_reclaimer.tab.codex", "replicator.void_reclaimer.tab.control"};

    /** The tab the AI's screens were last closed on, this game: K opens them there. */
    private static int last = INVENTORY;

    private AiTabs() {}

    /** The tab K opens: the one the AI's screens were last closed on, the Inventory before any has closed. */
    public static int last() {
        return last;
    }

    /** Called as one of the AI's screens closes on {@code tab} (its {@code removed}), so K opens there next. */
    public static void closedOn(int tab) {
        if (tab >= INVENTORY && tab <= CONTROL) {
            last = tab;
        }
    }

    /** Whether a tab's key, pressed on {@code current}, closes the screens (its own tab is open) rather than opening its tab. */
    public static boolean closes(int keyTab, int current) {
        return keyTab == current;
    }

    /**
     * Where a tab leads: the body's inventory, the Replicator's screen on one of the tabs it holds, or the Control tab's own screen
     * ({@link #screen}). Each caller opens the Inventory its own
     * way (the Replicator's tab click asks the server for the body inventory, which turns a creative player away; the keys go through
     * {@code ClientInventoryController}, vanilla's inventory in creative), so the route names the target and leaves the opening to them.
     */
    public enum Target {
        INVENTORY(null), REPLICATOR(ReplicatorScreen.Start.RECIPES), BODY(ReplicatorScreen.Start.BODY), CODEX(ReplicatorScreen.Start.CODEX), CONTROL(null);

        private final ReplicatorScreen.Start start;

        Target(ReplicatorScreen.Start start) {
            this.start = start;
        }

        /** How the Replicator's screen starts for this target: the recipes, the Body's tab or the Codex (where it was left). */
        public ReplicatorScreen.Start start() {
            if (start == null) {
                throw new IllegalStateException(this + " is not a tab of the Replicator's screen");
            }
            return start;
        }
    }

    /** The one routing of the tab bar and the tabs' keys: tab {@code tab}'s target. A number that is no tab throws rather than opening anything. */
    public static Target route(int tab) {
        return switch (tab) {
            case INVENTORY -> Target.INVENTORY;
            case REPLICATOR -> Target.REPLICATOR;
            case BODY -> Target.BODY;
            case CODEX -> Target.CODEX;
            case CONTROL -> Target.CONTROL;
            default -> throw new IllegalArgumentException("not a tab of the AI's screens: " + tab);
        };
    }

    /**
     * The screen a target other than the Inventory opens on: the Control tab's own, or the Replicator's on its tab. The Inventory throws,
     * as each caller opens it its own way.
     */
    public static net.minecraft.client.gui.screens.Screen screen(Target target) {
        return target == Target.CONTROL ? new ControlScreen() : new ReplicatorScreen(target.start());
    }

    /**
     * Adds the bar to a screen whose panel starts at {@code left, top} and is {@code panelWidth} wide, through {@code add} (the screen's
     * {@code addRenderableWidget}); {@code width} measures a label (the font's). {@code current} says which tab is lit, as it changes;
     * pressing another calls {@code open} with its index, and pressing the lit one does nothing. Returns where the tabs sit, for the dots.
     */
    public static Bar add(Function<KitButton, KitButton> add, ToIntFunction<String> width, int left, int top, int panelWidth, IntSupplier current,
            IntConsumer open) {
        List<String> labels = new ArrayList<>();
        for (String key : KEYS) {
            labels.add(Component.translatable(key).getString());
        }
        Bar bar = Bar.of(widths(labels, width, panelWidth - 2 * SIDE));
        for (int i = 0; i < KEYS.length; i++) {
            int index = i;
            // A label still too long for its tab is shrunk, then cut with "..." and read whole under the mouse (KitButton).
            // In kit 3's thin look on every screen (the redo's "terminal's tab strip" step): kit 2's button picture, squeezed to 14 px, put
            // its cyan studs and circuit lines behind the letters.
            add.apply(new KitButton(left + bar.x(i), top + TOP, bar.width(i), HEIGHT, Component.translatable(KEYS[i]), b -> {
                if (current.getAsInt() != index) {
                    open.accept(index);
                }
            }, () -> current.getAsInt() == index).thin());
        }
        return bar;
    }

    /**
     * Each tab's width for {@code labels}, as {@code width} measures them, in {@code room} px with {@link #GAP} between tabs (UI redo, row
     * n1203j-da-room-width): a label's width and {@link #PAD}, so a longer translation grows its tab. When they overflow, the room round
     * the labels is squeezed, down to {@link #TIGHT_PAD}; past that the longest tabs are narrowed, the longest first, to the one width that
     * fits (a label then shrinks, and past three quarters of its size is cut with "...", whole under the mouse). Pure, for the unit test.
     */
    public static int[] widths(List<String> labels, ToIntFunction<String> width, int room) {
        int count = labels.size();
        int[] label = new int[count];
        for (int i = 0; i < count; i++) {
            label[i] = Math.max(0, width.applyAsInt(labels.get(i)));
        }
        int tabsRoom = room - GAP * Math.max(0, count - 1);
        int labelsWidth = Arrays.stream(label).sum();
        for (int pad = PAD; pad >= TIGHT_PAD; pad--) {
            if (labelsWidth + pad * count <= tabsRoom) {
                int padding = pad;
                return Arrays.stream(label).map(w -> w + padding).toArray();
            }
        }
        int[] tight = Arrays.stream(label).map(w -> w + TIGHT_PAD).toArray();
        int most = Math.max(1, cap(tight, tabsRoom));
        return Arrays.stream(tight).map(w -> Math.min(w, most)).toArray();
    }

    /** The widest a tab may be so that {@code tabs}, each held to it, fill no more than {@code room}: the longest give way first. */
    private static int cap(int[] tabs, int room) {
        int[] sorted = tabs.clone();
        Arrays.sort(sorted);
        int below = 0;
        for (int i = 0; i < sorted.length; i++) {
            // The tabs from i on are all held to one width, the ones before keep theirs.
            int cap = (room - below) / (sorted.length - i);
            if (cap < sorted[i]) {
                return cap;
            }
            below += sorted[i];
        }
        return sorted.length == 0 ? room : sorted[sorted.length - 1];
    }

    /** Where the bar's tabs sit, from the panel's left: each tab's left and width, in the order of the tabs. */
    public record Bar(int[] lefts, int[] widths) {
        static Bar of(int[] widths) {
            int[] lefts = new int[widths.length];
            int x = SIDE;
            for (int i = 0; i < widths.length; i++) {
                lefts[i] = x;
                x += widths[i] + GAP;
            }
            return new Bar(lefts, widths.clone());
        }

        /** Where tab {@code index} starts, from the panel's left. */
        public int x(int index) {
            return lefts[index];
        }

        public int width(int index) {
            return widths[index];
        }

        /** Where the bar ends on the right, from the panel's left. */
        public int end() {
            return widths.length == 0 ? SIDE : lefts[widths.length - 1] + widths[widths.length - 1];
        }
    }

    /** A new-design dot's left for a button at {@code x}, {@code width} wide: on its top right corner, clear of its label. */
    public static int dotX(int x, int width) {
        return x + width - Kit.DOT + 2;
    }

    /** A new-design dot's top for a button whose top is {@code y}. */
    public static int dotY(int y) {
        return y - 2;
    }

    /** Each of {@code count} chips' width across {@code room}: {@link #CHIP_MOST} at most, narrower when a datapack adds many. */
    public static int chipWidth(int count, int room) {
        return Math.max(1, Math.min(CHIP_MOST, (room + GAP) / Math.max(1, count) - GAP));
    }
}
