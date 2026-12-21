package com.voidreclaimer.client.screen;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.core.BackupCoreList;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.network.RespawnChoicePayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import com.voidreclaimer.core.CoreCharging;
import com.voidreclaimer.core.RespawnCards;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Adds a "Restore at" panel to the death screen: a card for the free deep space spawn, one for every Backup Core with a charge (name,
 * charge pips, distance from where you died) and one for every Remote Shell, plus a short line from the AI under the score. The choice
 * is sent to the server, which uses it when the vanilla Respawn button is pressed. When they don't all fit, a "+N more" button under them
 * pages through them (and the mouse wheel over them scrolls), so every card can be reached on the shortest screen (docs/design/ui.md,
 * "Respawn cards").
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID, value = Dist.CLIENT)
public final class DeathScreenCores {
    private static final int X = 10;
    /** Below the dust meter, which stays drawn behind the death screen. */
    private static final int TOP = 90;
    private static final int CARD_WIDTH = 168;
    /** A shell card's line when the new body could not reach that shell from the spawn. */
    static final String SHELL_OUT_OF_RANGE = "screen.void_reclaimer.respawn.shell.out_of_range";
    private static final int CARD_HEIGHT = 28;
    private static final int GAP = 4;
    private static final int RIGHT_OF_CARDS = X + CARD_WIDTH + GAP * 2;
    private static final int MORE_HEIGHT = 12;
    /** Where the death screen's second button ends, below a quarter of the screen's height (vanilla: the button at 96, 20 high). */
    private static final int BUTTONS_END = 116;

    private static Choice selected = Choice.SPAWN;
    private static final List<Card> cards = new ArrayList<>();
    /** The first card on show and how many show; the rest wait behind {@link #more}. */
    private static int first;
    private static int shown;
    @javax.annotation.Nullable
    private static More more;
    /** The shells the server said can be woken in at this death. */
    private static List<ShellRow> shells = List.of();
    /** Whether the server said this death left nothing behind (a black hole's edge), for the AI's line. */
    private static boolean nothingCameBack;
    /** The stacks the server said this death's wreck holds (0 with no wreck) and the new body carries, for the line under the buttons. */
    private static int wreckStacks;
    private static int carryStacks;
    /** The cores with a charge the cards were built from, to build them again when one gains or loses a charge while the screen is open. */
    private static List<BackupCoreList.Entry> coresShown = List.of();
    /** Set while the cards are built again over the same screen, so the choice and the page stay as they were. */
    private static boolean remaking;

    static {
        // i102, 2026-11-12: the shells listed at a death in one world could show as cards at the first death in the next.
        com.voidreclaimer.client.ClientResets.register("death screen cards and shells", () -> cards.size() + shells.size(), () -> {
            cards.clear();
            more = null;
            first = 0;
            shown = 0;
            selected = Choice.SPAWN;
            shells = List.of();
            nothingCameBack = false;
            wreckStacks = 0;
            carryStacks = 0;
            coresShown = List.of();
            remaking = false;
        });
    }

    private DeathScreenCores() {}

    /** Installed as {@link com.voidreclaimer.network.DeathShellsPayload#clientHandler}. */
    public static void onShells(com.voidreclaimer.network.DeathShellsPayload payload) {
        shells = payload.rows();
        nothingCameBack = payload.nothingCameBack();
        wreckStacks = payload.wreckStacks();
        carryStacks = payload.carryStacks();
    }

    /**
     * Installed as {@link com.voidreclaimer.network.DeathCoresPayload#clientHandler}: a core's change while the player lies dead, set on
     * the player here because the attachment's own sync misses a player its level has let go. {@link #onClientTick} builds the cards again.
     */
    public static void onCores(com.voidreclaimer.network.DeathCoresPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.setData(ModAttachments.BACKUP_CORES, payload.list());
        }
    }

    /** The AI's line under the score: its own after a death that left nothing behind, else the backup line. */
    static String aiLine(boolean nothingCameBack) {
        return nothingCameBack ? "screen.void_reclaimer.respawn.ai_line_gone" : "screen.void_reclaimer.respawn.ai_line";
    }

    /** Where to go: the spawn, with neither, a Backup Core or a shell. */
    private record Choice(Optional<GlobalPos> core, Optional<UUID> shell) {
        static final Choice SPAWN = new Choice(Optional.empty(), Optional.empty());
    }

    /** One choice. */
    private static final class Card extends AbstractWidget {
        private final Choice choice;
        private final Component name;
        private final Component detail;
        private final Runnable onChoose;

        Card(int x, int y, Choice choice, Component name, Component detail, Runnable onChoose) {
            super(x, y, CARD_WIDTH, CARD_HEIGHT, name);
            this.choice = choice;
            this.name = name;
            this.detail = detail;
            this.onChoose = onChoose;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean chosen = choice.equals(selected);
            // Kit 3's thin look (the UI redo's small screens): the face and edge a thin button has, chosen cyan, lit under the mouse.
            ThinLook look = ThinLook.of(active, chosen, isHoveredOrFocused());
            Kit.thin(graphics, getX(), getY(), getX() + width, getY() + height, look, ClientConfig.SCREEN_OPACITY.get());
            Font font = Minecraft.getInstance().font;
            graphics.drawString(font, name, getX() + 6, getY() + 5, look.text(), false);
            graphics.drawString(font, detail, getX() + 6, getY() + 16, Kit.DIM, false);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            onChoose.run();
        }

        /** Enter or Space chooses the focused card, so the keyboard alone can pick one. */
        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (active && visible && net.minecraft.client.gui.navigation.CommonInputs.selected(keyCode)) {
                onChoose.run();
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    /** Under the cards when they don't all fit: "+N more" pages on, and on the last page "Back to the first" goes back. */
    private static final class More extends AbstractWidget {
        More(int x, int y) {
            super(x, y, CARD_WIDTH, MORE_HEIGHT, Component.empty());
        }

        @Override
        public Component getMessage() {
            int after = cards.size() - first - shown;
            return after > 0 ? Component.translatable("screen.void_reclaimer.respawn.more", after)
                    : Component.translatable("screen.void_reclaimer.respawn.back");
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            Kit.thin(graphics, getX(), getY(), getX() + width, getY() + height, ThinLook.of(true, false, isHoveredOrFocused()),
                    ClientConfig.SCREEN_OPACITY.get());
            Font font = Minecraft.getInstance().font;
            graphics.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + 2, Kit.ACCENT);
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            page();
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (active && visible && net.minecraft.client.gui.navigation.CommonInputs.selected(keyCode)) {
                page();
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    @SubscribeEvent
    static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof DeathScreen)) {
            return;
        }
        Choice keep = selected;
        int keepFirst = first;
        cards.clear();
        more = null;
        first = 0;
        shown = 0;
        selected = Choice.SPAWN;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        List<BackupCoreList.Entry> cores = charged(mc.player);
        coresShown = cores;
        if (cores.isEmpty() && shells.isEmpty()) {
            if (remaking && !keep.equals(Choice.SPAWN)) {
                // The last charged core was chosen and lost its charge: the server is told the spawn, as the screen now shows.
                select(Choice.SPAWN);
            }
            return;
        }
        int y = TOP;
        add(event, Choice.SPAWN, Component.translatable("screen.void_reclaimer.respawn.spawn"),
                Component.translatable("screen.void_reclaimer.respawn.spawn.detail"), y);
        for (BackupCoreList.Entry entry : cores) {
            y += CARD_HEIGHT + GAP;
            Component detail = Component.literal(RespawnCards.pips(entry.charges(), CoreCharging.MAX_CHARGES) + "  ");
            // A core aboard a ship or station sits in its plot, far from where the ship is: measure to the ship's place in the world, and
            // say nothing when this client can't see that ship.
            Vec3 at = entry.pos().dimension().equals(mc.player.level().dimension()) ? Ships.worldCentre(mc.player.level(), entry.pos().pos()) : null;
            if (at != null) {
                int blocks = RespawnCards.blocks(at.x - mc.player.getX(), at.y - mc.player.getY(), at.z - mc.player.getZ());
                detail = detail.copy().append(Component.translatable(RespawnCards.distanceKey(blocks), blocks));
            }
            add(event, new Choice(Optional.of(entry.pos()), Optional.empty()), Component.literal(entry.name()), detail, y);
        }
        for (ShellRow row : shells) {
            y += CARD_HEIGHT + GAP;
            // A shell the new body could not reach from the spawn is listed, dim, and can't be chosen: choosing it would only wake a new Drone.
            Component detail = !row.ready() ? Component.translatable(SHELL_OUT_OF_RANGE)
                    : row.sameDimension() ? Component.translatable(RespawnCards.distanceKey(Math.round(row.distance())), Math.round(row.distance()))
                    : Component.translatable("screen.void_reclaimer.respawn.shell.away");
            add(event, new Choice(Optional.empty(), Optional.of(row.shell())), Component.translatable("screen.void_reclaimer.respawn.shell", row.number()), detail, y)
                    .active = row.ready();
        }
        shown = RespawnCards.shown(cards.size(), event.getScreen().height - GAP - TOP, CARD_HEIGHT, GAP, MORE_HEIGHT);
        if (shown < cards.size()) {
            more = new More(X, TOP + shown * (CARD_HEIGHT + GAP));
            event.addListener(more);
        }
        if (remaking) {
            // Built again over the same screen: the choice stays while its card can still be chosen, and the list where it was scrolled.
            select(RespawnCards.kept(keep, cards.stream().filter(card -> card.active).map(card -> card.choice).toList(), Choice.SPAWN));
            first = RespawnCards.scrolled(keepFirst, 0, cards.size(), shown);
        } else {
            select(Choice.SPAWN);
        }
        layout();
        clearOfTheCards(event);
    }

    /** The player's cores with a charge left, as the death screen lists them. */
    private static List<BackupCoreList.Entry> charged(net.minecraft.world.entity.player.Player player) {
        return player.getData(ModAttachments.BACKUP_CORES).cores().stream().filter(entry -> entry.charges() > 0).toList();
    }

    /**
     * A core that gains or loses a charge while the death screen is open (a Charging Pad or a generator feeding it) shows at once: the
     * server sends a dead player the list on every change ({@code BackupCores.store}, {@link #onCores}), and the cards are built again
     * from it, keeping the choice, the page and the screen's buttons as they were.
     */
    @SubscribeEvent
    static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        long started = FrameCost.start();
        clientTick(event);
        FrameCost.end(FrameCost.DEATH_SCREEN_CORES_TICK, started);
    }

    private static void clientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof DeathScreen screen) || mc.player == null || charged(mc.player).equals(coresShown)) {
            return;
        }
        // Built again, the screen greys its buttons for a second: give back the time it had, so buttons already lit light again next tick.
        int ticks = ((com.voidreclaimer.mixin.DeathScreenAccessor) screen).void_reclaimer$delayTicker();
        remaking = true;
        try {
            ((com.voidreclaimer.mixin.ScreenRebuildInvoker) screen).void_reclaimer$rebuildWidgets();
        } finally {
            remaking = false;
        }
        ((com.voidreclaimer.mixin.DeathScreenAccessor) screen).void_reclaimer$setDelayTicker(Math.min(ticks, 19));
    }

    /** Shows the cards from {@link #first} in the slots, and hides the others so neither the mouse nor Tab reaches them. */
    private static void layout() {
        for (int i = 0; i < cards.size(); i++) {
            Card card = cards.get(i);
            card.visible = i >= first && i < first + shown;
            card.setY(TOP + Math.max(0, i - first) * (CARD_HEIGHT + GAP));
        }
    }

    private static void page() {
        first = RespawnCards.nextPage(first, cards.size(), shown);
        layout();
    }

    /** The mouse wheel over the cards moves them a card at a time. */
    @SubscribeEvent
    static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof DeathScreen) || more == null || event.getMouseX() >= RIGHT_OF_CARDS || event.getScrollDeltaY() == 0) {
            return;
        }
        first = RespawnCards.scrolled(first, event.getScrollDeltaY() > 0 ? -1 : 1, cards.size(), shown);
        layout();
        event.setCanceled(true);
    }

    /** On a narrow window the screen's own buttons would sit under the cards: they move right, and a wide window leaves them alone. */
    private static void clearOfTheCards(ScreenEvent.Init.Post event) {
        for (var widget : event.getListenersList()) {
            if (widget instanceof AbstractWidget button && !(widget instanceof Card) && !(widget instanceof More) && button.getX() < RIGHT_OF_CARDS) {
                button.setX(RIGHT_OF_CARDS);
            }
        }
    }

    private static Card add(ScreenEvent.Init.Post event, Choice choice, Component name, Component detail, int y) {
        Card card = new Card(X, y, choice, name, detail, () -> select(choice));
        event.addListener(card);
        cards.add(card);
        return card;
    }

    private static void select(Choice choice) {
        selected = choice;
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(new RespawnChoicePayload(choice.core(), choice.shell()));
        }
    }

    @SubscribeEvent
    static void onRender(ScreenEvent.Render.Post event) {
        long started = FrameCost.start();
        render(event);
        FrameCost.end(FrameCost.DEATH_SCREEN_CORES_SCREEN, started);
    }

    private static void render(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof DeathScreen)) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        GuiGraphics graphics = event.getGuiGraphics();
        // A short line from the AI under the score, whether or not a core can be chosen, beside the cards if there are any.
        int left = cards.isEmpty() ? 0 : RIGHT_OF_CARDS;
        int width = event.getScreen().width - left - GAP;
        int line = 0;
        for (var text : font.split(Component.translatable(aiLine(nothingCameBack)), width)) {
            graphics.drawCenteredString(font, text, left + width / 2, 116 + line++ * font.lineHeight, Kit.DIM);
        }
        // Under the screen's two buttons, what the way back will take: the wreck's stacks and the new body's (n1123e-death-trips).
        int under = event.getScreen().height / 4 + BUTTONS_END + GAP * 2;
        int row = 0;
        if (RespawnCards.wreckLineKey(wreckStacks).isPresent()) {
            for (var text : font.split(Component.translatable(RespawnCards.wreckLineKey(wreckStacks).get(), wreckStacks, carryStacks), width)) {
                graphics.drawCenteredString(font, text, left + width / 2, under + row++ * font.lineHeight, Kit.TEXT);
            }
        }
        // Without the HUD Link no death marker will show (it waits for the Link): say so, in amber (the 12-20 playthrough, item 21).
        var noLink = RespawnCards.noLinkLineKey(wreckStacks, com.voidreclaimer.client.hud.HudGate.complete());
        if (noLink.isPresent()) {
            for (var text : font.split(Component.translatable(noLink.get()), width)) {
                graphics.drawCenteredString(font, text, left + width / 2, under + row++ * font.lineHeight, Kit.CAUTION);
            }
        }
        if (!cards.isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.void_reclaimer.respawn.title"), X, TOP - 12, Kit.ACCENT);
        }
    }
}
