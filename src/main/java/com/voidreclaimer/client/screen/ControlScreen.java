package com.voidreclaimer.client.screen;

import com.voidreclaimer.client.input.ClientInventoryController;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.control.BlockNames;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.marks.HudMarks;
import com.voidreclaimer.network.AskControlRowsPayload;
import com.voidreclaimer.network.AskFarScreensPayload;
import com.voidreclaimer.network.ControlRowsPayload;
import com.voidreclaimer.network.ControlSettingAnswerPayload;
import com.voidreclaimer.network.ControlSettingPayload;
import com.voidreclaimer.network.GridDronesPayload;
import com.voidreclaimer.network.OpenFarScreenPayload;
import com.voidreclaimer.network.OpenInventoryPayload;
import com.voidreclaimer.network.PinBlockPayload;
import com.voidreclaimer.network.RenameBlockPayload;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The terminal's Control tab (docs/design/ui.md, "The Control Panel"): under the one tab bar, one pane listing the server's sections
 * ({@link ControlRowsPayload}) as one scrolled list, each a header and its rows: the grid the player is on first, then REMOTE, the far
 * screens list ({@link ControlLayout#lines}), each row named by the name a player gave its block, else the block's own. A click picks a
 * row: a detail pane under the list shows its name, place and state lines (or "no readout"), and its open button opens the machine's
 * screen from afar ({@link OpenFarScreenPayload}), as the far screens list's buttons do: a ready row of that list, or a ready block row of
 * a grid whose block is in {@code #void_reclaimer:far_screens} (far-open-grid), has it, as the server opens just those. The pick and the view stay on their blocks when the rows come again. The tab asks for
 * both as it opens and again every 2 s while open ({@link AskControlRowsPayload}, {@link AskFarScreensPayload}); their answers come back through the client's handlers
 * ({@link #sections}, {@link #rows}), each relisting it. Each row's words come from {@link FarRowText}, shared
 * with the far screens list. A picked block row's name is a text box on the detail pane's title line (control-tab-rename): Enter sends
 * the typed name ({@link RenameBlockPayload}, an empty one clearing it), Esc leaves the box, and while it has the keys the tab's keys are
 * letters; the new name comes with the next rows. A picked row's settings stand in a column on the detail pane's right
 * (control-tab-settings): each click sends one write ({@link ControlSettingPayload}, a step or a toggle's other value, {@link
 * ControlLayout#press}) and shows nothing changed until the server answers ({@link #answer}): what the block set, or why it refused,
 * kept until the next rows come. A toggle waits for those rows before it takes another click, so it never sends a value read before its
 * own write. The helper drones linked to the grid ({@link GridDronesPayload}, sent after each rows answer) stand under HELPER DRONES, after
 * the grid's sections (control-tab-drones): who, route and mark, a not-loaded one dim, its place under the mouse; they are not picked.
 * Holds no items, so JEI keeps away from it.
 */
public final class ControlScreen extends Screen {
    /** Whether this tab asks the server for its rows: {@code /vrphoto screen control} shows made-up ones and asks nothing. */
    private final boolean asks;
    private boolean asked;
    /** Client ticks since it first asked: it asks again every {@link ControlLayout#ASK_AGAIN_TICKS}. */
    private int ticksOpen;
    /** The server's sections, or null until the answer comes; none for a spectator. */
    @Nullable
    private List<ControlRowsPayload.Section> sections;
    /** The helper drones linked to the grid the player is on, as the server last sent them. */
    private GridDronesPayload drones;
    /** The far screens list's ready places: the rows a click opens. */
    private Set<GlobalPos> openable;
    /** The list the sections make ({@link ControlLayout#lines}); empty until they come. */
    private List<ControlLayout.Line> lines = List.of();
    /** The picked row's block, or null: kept across answers by its id, else its place, and dropped when its block is no longer listed. */
    @Nullable
    private ControlLayout.Anchor picked;
    /** The picked row's index in {@link #lines}, or -1. */
    private int pickedIndex = -1;
    @Nullable
    private KitButton openButton;
    /** The picked row's name, typed over in place; shown only for a row {@link ControlLayout#renamable}. */
    @Nullable
    private KitTextBox nameBox;
    /** The picked row's "Show on HUD" switch, lit while the synced list holds its block (control-tab-pin-switch). */
    private KitButton pinButton;
    /** Ticks this tab has been open, for the switch's wait. */
    private int ticksShown;
    /** The synced list when the switch last sent, while it waits for the server's change (at most {@link #PIN_WAIT} ticks); else null. */
    @Nullable
    private HudMarks pinSent;
    private int pinSentAt;
    private static final int PIN_WAIT = 40;
    /** The row whose pin the cap refused: its refusal shows until the pick changes or the cap no longer refuses it. */
    @Nullable
    private ControlLayout.Anchor pinRefusedFor;
    private ControlLayout layout = ControlLayout.centred(0, 0);
    private int margin;
    private int scroll;
    private boolean draggingBar;
    private double grab;
    /** The settings column's first setting in view. */
    private int settingScroll;
    /** One line of the settings column each: a toggle's or a choice's button, and a number's - and +. Made in {@link #init}. */
    private final List<SettingLine> settingLines = new ArrayList<>();
    /** The server's answers to this tab's writes since the last rows: they stand in for the rows' values until the next rows come. */
    private final Map<SettingKey, ControlSettingAnswerPayload> answers = new HashMap<>();
    /** A toggle written and not yet seen in rows read after its answer: the tick it was sent, or {@link #ANSWERED} once answered. */
    private final Map<SettingKey, Integer> waiting = new HashMap<>();
    private static final int ANSWERED = -1;

    /** A setting of a block, as an answer names it. */
    private record SettingKey(GlobalPos place, ResourceLocation setting) {}

    /** The widgets of one line of the settings column, and the name and value they narrate. */
    private static final class SettingLine {
        KitButton value;
        KitButton less;
        KitButton more;
        Component name = Component.empty();
        Component shown = Component.empty();
    }

    /** The tab as the bar and the keys open it: it asks for its rows. */
    public ControlScreen() {
        this(null, Set.of(), true);
    }

    /**
     * The tab showing {@code sections}, with the rows at {@code openable} lit under the mouse, and asking nothing ({@code /vrphoto screen
     * control}); null shows it still reading.
     */
    public ControlScreen(@Nullable List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable) {
        this(sections, openable, null);
    }

    /** {@link #ControlScreen(List, Set)} with the row at {@code picked} picked, its detail pane open. */
    public ControlScreen(@Nullable List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable, @Nullable GlobalPos picked) {
        this(sections, openable, picked, GridDronesPayload.NONE);
    }

    /** {@link #ControlScreen(List, Set, GlobalPos)} with {@code drones} under HELPER DRONES. */
    public ControlScreen(@Nullable List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable, @Nullable GlobalPos picked,
            GridDronesPayload drones) {
        this(sections, openable, false, drones);
        pick(ControlLayout.find(lines, picked));
    }

    private ControlScreen(@Nullable List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable, boolean asks) {
        this(sections, openable, asks, GridDronesPayload.NONE);
    }

    private ControlScreen(@Nullable List<ControlRowsPayload.Section> sections, Set<GlobalPos> openable, boolean asks, GridDronesPayload drones) {
        super(Component.translatable("replicator.void_reclaimer.tab.control"));
        this.asks = asks;
        this.sections = sections;
        this.openable = Set.copyOf(openable);
        this.drones = drones;
        relist();
    }

    /** The grid's helper drones, sent right after each rows answer. A tab that asked nothing keeps its own. */
    public void drones(GridDronesPayload answer) {
        if (asks) {
            drones = answer;
            relist();
        }
    }

    /** The far screens list's answer: which rows open from here now. A tab that asked nothing keeps its own. */
    public void rows(List<FarScreenRow> answer) {
        if (asks) {
            openable = answer.stream().filter(FarScreenRow::ready).map(FarScreenRow::place).collect(Collectors.toUnmodifiableSet());
            relist();
        }
    }

    /** The server's sections, as they are now. A tab that asked nothing keeps its own. */
    public void sections(ControlRowsPayload answer) {
        if (asks) {
            sections = answer.sections();
            // These rows were read after every answer come so far: their values are the block's now. A toggle whose answer has not come
            // waits on; one whose answer never comes (a write dropped) is let go after two asks.
            answers.clear();
            waiting.values().removeIf(sent -> sent == ANSWERED || ticksOpen - sent > 2 * ControlLayout.ASK_AGAIN_TICKS);
            relist();
        }
    }

    private void relist() {
        // A grid's machine in #void_reclaimer:far_screens opens from its row, listed or not (far-open-grid); the tag is the client's copy.
        List<ControlLayout.Line> before = lines;
        // No game in a unit test: no player, so no drone is "your own".
        Minecraft game = Minecraft.getInstance();
        Optional<String> self = Optional.ofNullable(game == null ? null : game.player).map(player -> player.getGameProfile().getName());
        lines = sections == null ? List.of() : ControlLayout.lines(sections, openable,
                block -> BuiltInRegistries.BLOCK.get(block).defaultBlockState().is(ModBlocks.FAR_SCREENS), drones, self,
                this::linkName);
        pickedIndex = ControlLayout.findBlock(lines, picked);
        if (pickedIndex < 0) {
            picked = null;
        } else if (lines.get(pickedIndex) instanceof ControlLayout.Item item) {
            // The row may have gained its id since the pick (a rename gives one): follow that from now on.
            picked = ControlLayout.Anchor.of(item);
        }
        // The view stays on the same blocks (control-live-rows): the rows nearest its top that are still listed keep their line.
        scroll = ControlLayout.keepScroll(before, scroll, lines, picking());
        showOpen();
        // A name being typed is kept; otherwise the box shows the name the rows came with, a rename's new one included.
        if (nameBox != null && !nameBox.isFocused()) {
            fillName();
        }
    }

    /**
     * The name of the block a drone's link names: the grid's row there (the name a player gave it, else the block's), else the block
     * the client sees there, else its place.
     */
    private Component linkName(GridDronesPayload.Link link) {
        for (ControlRowsPayload.Section section : sections == null ? List.<ControlRowsPayload.Section>of() : sections) {
            if (section.kind().equals(ControlRowsPayload.REMOTE)) {
                continue;
            }
            for (ControlRowsPayload.Row row : section.rows()) {
                if (row.place().pos().equals(link.pos())) {
                    FarScreenRow far = ControlLayout.farRow(row);
                    return row.name().<Component>map(Component::literal).orElseGet(() -> FarRowText.name(far, FarRowText.block(far).map(Block::getName)));
                }
            }
        }
        Minecraft game = Minecraft.getInstance();
        net.minecraft.client.multiplayer.ClientLevel level = game == null ? null : game.level;
        if (level != null && level.isLoaded(link.pos()) && !level.getBlockState(link.pos()).isAir()) {
            return level.getBlockState(link.pos()).getBlock().getName();
        }
        return Component.translatable("screen.void_reclaimer.control.drone.at", link.pos().getX(), link.pos().getY(), link.pos().getZ());
    }

    private boolean picking() {
        return pickedIndex >= 0;
    }

    /** Picks line {@code index} (a row), or nothing for -1, and scrolls it into view above the detail pane. */
    private void pick(int index) {
        settingScroll = 0;
        pickedIndex = index >= 0 && lines.get(index) instanceof ControlLayout.Item ? index : -1;
        picked = picking() && lines.get(pickedIndex) instanceof ControlLayout.Item item ? ControlLayout.Anchor.of(item) : null;
        scroll = picking() ? ControlLayout.scrollToShow(scroll, pickedIndex, lines.size(), true) : ControlLayout.clampScroll(scroll, lines.size());
        showOpen();
        // A new pick starts from its own name, the box not typing.
        leaveNameBox();
        fillName();
    }

    @Nullable
    private ControlLayout.Item pickedItem() {
        return picking() && lines.get(pickedIndex) instanceof ControlLayout.Item item ? item : null;
    }

    /** The open button shows only on a picked row a click can open; the name box on a picked row that may be renamed, up to the button. */
    private void showOpen() {
        ControlLayout.Item item = pickedItem();
        if (openButton != null) {
            openButton.visible = item != null && item.openable();
        }
        if (nameBox != null) {
            nameBox.visible = item != null && ControlLayout.renamable(item);
            nameBox.setWidth(ControlLayout.nameBoxWidth(item != null && item.openable()));
            if (!nameBox.visible) {
                leaveNameBox();
            }
        }
        showSettings();
    }

    /** The player's synced "show on HUD" list ({@code hud_marks}); none with no game, as in a unit test. */
    private static HudMarks marks() {
        Minecraft game = Minecraft.getInstance();
        return game == null || game.player == null ? HudMarks.NONE : game.player.getData(ModAttachments.HUD_MARKS);
    }

    /**
     * The switch shows on a picked row that may be pinned, lit by the synced list, never by what a click assumed: after a click it waits
     * for the list to change, at most {@link #PIN_WAIT} ticks. Each frame, as the list may change under it.
     */
    private void showPin(HudMarks marks) {
        if (pinButton == null) {
            return;
        }
        ControlLayout.Item item = ControlLayout.message(sections) == null ? pickedItem() : null;
        pinButton.visible = item != null && ControlLayout.pinnable(item, marks);
        if (pinSent != null && (!pinSent.equals(marks) || ticksShown - pinSentAt > PIN_WAIT)) {
            pinSent = null;
        }
        pinButton.active = pinSent == null;
        // The refusal stays while the cap still refuses this row: the list is re-sent as its pins settle, with no pin freed.
        if (pinRefusedFor != null && (item == null || !pinRefusedFor.equals(picked) || !ControlLayout.capRefuses(item, marks))) {
            pinRefusedFor = null;
        }
    }

    /**
     * A click on the switch: pins the picked row's block, or unpins it, through the server ({@link PinBlockPayload}), which checks it as
     * every write from afar and refuses a 17th. When the synced list is full the cap's refusal shows in the pin line at once.
     */
    private void pressPin() {
        ControlLayout.Item item = pickedItem();
        HudMarks marks = marks();
        if (item == null || !ControlLayout.pinnable(item, marks) || pinSent != null) {
            return;
        }
        boolean shown = !ControlLayout.pinned(item, marks);
        Optional<ResourceLocation> block = item.row().kind();
        if (shown && block.isEmpty()) {
            return;
        }
        if (shown && ControlLayout.capRefuses(item, marks)) {
            pinRefusedFor = picked;
        } else {
            pinSent = marks;
            pinSentAt = ticksShown;
        }
        if (asks) {
            // An unpin names no block the server reads; the row's kind stands in when its block is unknown.
            PacketDistributor.sendToServer(new PinBlockPayload(item.row().place(), block.orElse(item.kind()), shown));
        }
        showPin(marks);
    }

    /** The picked row's settings, none with nothing picked. */
    private List<ControlRowsPayload.Setting> settings() {
        ControlLayout.Item item = pickedItem();
        return item == null ? List.of() : item.settings();
    }

    /** Puts the settings column's widgets on the settings in view: each line's control by its setting's kind, greyed when not active. */
    private void showSettings() {
        ControlLayout.Item item = pickedItem();
        List<ControlRowsPayload.Setting> settings = settings();
        settingScroll = ControlLayout.clampSettingScroll(settingScroll, settings.size());
        for (int i = 0; i < settingLines.size(); i++) {
            SettingLine line = settingLines.get(i);
            int index = settingScroll + i;
            ControlRowsPayload.Setting setting = index < settings.size() ? settings.get(index) : null;
            boolean slider = setting != null && setting.kind() instanceof ControlRowsPayload.Kind.Slider;
            line.value.visible = setting != null && !slider;
            line.less.visible = slider;
            line.more.visible = slider;
            if (setting == null || item == null) {
                continue;
            }
            SettingKey key = new SettingKey(item.row().place(), setting.id());
            line.name = ControlLayout.settingName(setting.id());
            line.shown = shown(key, setting);
            line.value.setMessage(line.shown);
            line.value.active = setting.active() && !waiting.containsKey(key);
            line.value.setTooltip(setting.kind() instanceof ControlRowsPayload.Kind.Choice
                    ? Tooltip.create(Component.translatable("screen.void_reclaimer.control.cycle")) : null);
            line.less.active = setting.active();
            line.more.active = setting.active();
        }
    }

    /** What a setting shows as its value: what the server set on this tab's last write to it, else what the rows say. */
    private Component shown(SettingKey key, ControlRowsPayload.Setting setting) {
        ControlSettingAnswerPayload answer = answers.get(key);
        return answer != null && answer.applied() ? answer.text() : setting.display();
    }

    /** A click on line {@code slot}'s control: one write for the setting there, a number's step down when {@code less}. */
    private void pressSetting(int slot, boolean less) {
        ControlLayout.Item item = pickedItem();
        List<ControlRowsPayload.Setting> settings = settings();
        int index = settingScroll + slot;
        if (item == null || index >= settings.size() || item.row().kind().isEmpty()) {
            return;
        }
        ControlRowsPayload.Setting setting = settings.get(index);
        SettingKey key = new SettingKey(item.row().place(), setting.id());
        if (waiting.containsKey(key)) {
            return;
        }
        ControlLayout.press(setting, less, hasShiftDown()).ifPresent(value -> {
            answers.remove(key);
            if (setting.kind() instanceof ControlRowsPayload.Kind.Toggle) {
                waiting.put(key, ticksOpen);
            }
            if (asks) {
                PacketDistributor.sendToServer(new ControlSettingPayload(item.row().place(), item.row().kind().get(), setting.id(), value));
            }
        });
        showSettings();
    }

    /**
     * The server's answer to one of this tab's writes: the value it set, shown until the next rows; or why it set nothing, said in the
     * setting's name's place. A toggle's answer asks for the rows again at once, so it takes a click again as soon as they come.
     */
    public void answer(ControlSettingAnswerPayload answer) {
        if (!asks) {
            return;
        }
        SettingKey key = new SettingKey(answer.place(), answer.setting());
        answers.put(key, answer);
        if (waiting.containsKey(key)) {
            waiting.put(key, ANSWERED);
            PacketDistributor.sendToServer(new AskControlRowsPayload());
        }
        showSettings();
    }

    /** The box holds the picked row's own name, empty for none, with the block's name dim behind it. */
    private void fillName() {
        ControlLayout.Item item = pickedItem();
        if (nameBox == null || item == null) {
            return;
        }
        nameBox.setValue(item.name().orElse(""));
        nameBox.setHint(FarRowText.name(item.row(), FarRowText.block(item.row()).map(Block::getName)).copy().withColor(Kit.DIM));
    }

    private void leaveNameBox() {
        if (nameBox != null && nameBox.isFocused()) {
            nameBox.setFocused(false);
        }
        if (getFocused() == nameBox) {
            setFocused(null);
        }
    }

    /** Enter in the box: sends the typed name when it changes the row's, and leaves the box; the new name comes with the next rows. */
    private void rename() {
        ControlLayout.Item item = pickedItem();
        if (nameBox != null && item != null && ControlLayout.renamable(item)) {
            ControlLayout.renameTo(nameBox.getValue(), item.name()).ifPresent(name -> {
                if (asks) {
                    PacketDistributor.sendToServer(new RenameBlockPayload(item.row().place(), item.row().kind().orElseThrow(), name));
                }
            });
        }
        leaveNameBox();
    }

    @Override
    protected void init() {
        layout = ControlLayout.centred(width, height);
        margin = Kit.margin(ControlLayout.WIDTH, ControlLayout.HEIGHT, width, height);
        AiTabs.add(this::addRenderableWidget, font::width, layout.left(), layout.top(), ControlLayout.WIDTH, () -> AiTabs.CONTROL, this::openTab);
        openButton = addRenderableWidget(KitButton.of(Component.translatable("screen.void_reclaimer.control.open"), button -> {
            ControlLayout.Item item = pickedItem();
            if (item != null && item.openable()) {
                open(item.row());
            }
        }, layout.left() + ControlLayout.OPEN_X, layout.top() + ControlLayout.OPEN_Y, ControlLayout.OPEN_WIDTH, ControlLayout.TITLE_HEIGHT).thin());
        Component rename = Component.translatable("screen.void_reclaimer.control.rename");
        nameBox = addRenderableWidget(new KitTextBox(font, layout.left() + ControlLayout.NAME_BOX_X, layout.top() + ControlLayout.NAME_BOX_Y,
                ControlLayout.nameBoxWidth(false), ControlLayout.TITLE_HEIGHT, rename));
        nameBox.setMaxLength(BlockNames.MAX_LENGTH);
        nameBox.setTooltip(Tooltip.create(rename));
        pinButton = addRenderableWidget(new KitButton(layout.left() + ControlLayout.PIN_X, layout.top() + ControlLayout.PIN_Y,
                ControlLayout.PIN_WIDTH, ControlLayout.PIN_LINE, Component.translatable(ControlLayout.SHOW_ON_HUD), button -> pressPin(),
                this::pickedPinned) {
            @Override
            protected MutableComponent createNarrationMessage() {
                return Component.translatable("gui.narrate.button", CommonComponents.optionNameValue(getMessage(),
                        pickedPinned() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF));
            }
        }.thin());
        pinButton.visible = false;
        settingLines.clear();
        Tooltip step = Tooltip.create(Component.translatable("screen.void_reclaimer.control.step"));
        for (int i = 0; i < ControlLayout.settingsThatFit(); i++) {
            int slot = i;
            SettingLine line = new SettingLine();
            int y = layout.settingY(i);
            line.value = addRenderableWidget(new KitButton(Button.builder(Component.empty(), button -> pressSetting(slot, false))
                    .bounds(layout.left() + ControlLayout.CONTROL_X, y, ControlLayout.CONTROL_WIDTH, ControlLayout.SETTING_BUTTON)
                    .createNarration(said -> Component.translatable("gui.narrate.button", CommonComponents.optionNameValue(line.name, line.shown)))
                    ).thin());
            line.less = addRenderableWidget(new KitButton(Button.builder(Component.literal("-"), button -> pressSetting(slot, true))
                    .bounds(layout.left() + ControlLayout.CONTROL_X, y, ControlLayout.STEP_WIDTH, ControlLayout.SETTING_BUTTON).tooltip(step)
                    .createNarration(said -> Component.translatable("narrator.void_reclaimer.gravity_generator.less", line.name))
                    ).thin());
            line.more = addRenderableWidget(new KitButton(Button.builder(Component.literal("+"), button -> pressSetting(slot, false))
                    .bounds(layout.left() + ControlLayout.CONTROL_X + ControlLayout.CONTROL_WIDTH - ControlLayout.STEP_WIDTH, y,
                            ControlLayout.STEP_WIDTH, ControlLayout.SETTING_BUTTON).tooltip(step)
                    .createNarration(said -> Component.translatable("narrator.void_reclaimer.gravity_generator.more", line.name))
                    ).thin());
            settingLines.add(line);
        }
        showOpen();
        fillName();
        // Once per tab, not on every resize; tick() asks again while it is open.
        if (asks && !asked) {
            asked = true;
            ask();
        }
    }

    /** Whether the synced list holds the picked row's block: the switch is lit. */
    private boolean pickedPinned() {
        ControlLayout.Item item = pickedItem();
        return item != null && ControlLayout.pinned(item, marks());
    }

    private static void ask() {
        PacketDistributor.sendToServer(new AskControlRowsPayload());
        PacketDistributor.sendToServer(new AskFarScreensPayload());
    }

    /**
     * Asks again every 2 s while open (control-tab-live): the answers relist it, the picked row and the scroll kept on the same
     * block, by its id, else its place (control-live-rows)
     * ({@link #relist}). The server answers each player at most once in 10 ticks (its {@code AskLimit}s).
     */
    @Override
    public void tick() {
        long started = com.voidreclaimer.debug.FrameCost.start();
        super.tick();
        ticksShown++;
        if (asks && asked && ControlLayout.asksAgain(++ticksOpen)) {
            ask();
        }
        com.voidreclaimer.debug.FrameCost.end(com.voidreclaimer.debug.FrameCost.CONTROL_SCREEN_TICK, started);
    }

    /** Another tab of the bar: the Inventory from the server, as the Replicator's tab click asks for it; the others' own screens. */
    private void openTab(int index) {
        AiTabs.Target target = AiTabs.route(index);
        if (target == AiTabs.Target.INVENTORY) {
            PacketDistributor.sendToServer(OpenInventoryPayload.INSTANCE);
        } else if (target != AiTabs.Target.CONTROL) {
            minecraft.setScreen(AiTabs.screen(target));
        }
    }

    private int total() {
        return lines.size();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // A click off the name box leaves it, so the tab's keys work again, and puts the row's name back, as Esc does: unsent words
        // never stay there looking saved.
        if (nameBox != null && nameBox.isFocused() && !nameBox.isMouseOver(mouseX, mouseY)) {
            leaveNameBox();
            fillName();
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }
        ScrollBar bar = layout.bar(total(), picking());
        if (bar.needed() && layout.onBar(mouseX, mouseY, picking())) {
            // On the thumb it is held where it was grabbed; on the track the thumb's middle jumps there.
            grab = bar.onThumb(mouseY, scroll) ? mouseY - bar.thumbTop(scroll) : bar.thumbHeight() / 2.0;
            scroll = bar.offsetAt(mouseY, grab);
            draggingBar = true;
            return true;
        }
        int index = layout.rowAt(mouseX, mouseY, scroll, total(), picking());
        if (index >= 0 && lines.get(index) instanceof ControlLayout.Item) {
            // A click on the picked row puts the detail pane away again.
            pick(index == pickedIndex ? -1 : index);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingBar) {
            scroll = layout.bar(total(), picking()).offsetAt(mouseY, grab);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingBar = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && picking() && layout.onSettings(mouseX, mouseY) && settings().size() > ControlLayout.settingsThatFit()) {
            settingScroll = ControlLayout.clampSettingScroll(settingScroll - (int) Math.signum(scrollY), settings().size());
            showSettings();
            return true;
        }
        if (scrollY != 0) {
            scroll = ControlLayout.clampScroll(scroll - (int) Math.signum(scrollY), total(), picking());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void open(FarScreenRow row) {
        // Esc in the machine's screen comes back here (ControlReturn); a refusal ends that.
        ControlReturn.asked();
        PacketDistributor.sendToServer(new OpenFarScreenPayload(row.place()));
        // The machine's screen takes this one's place when the server opens it; a refusal is said on the action bar, which shows once this
        // screen is gone.
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // While the name box has the keys every key is the box's: K, I, R and Control's key type letters; Enter saves, Esc leaves the box.
        if (nameBox != null && nameBox.isVisible() && nameBox.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                rename();
            } else if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                leaveNameBox();
                fillName();
            } else {
                nameBox.keyPressed(keyCode, scanCode, modifiers);
            }
            return true;
        }
        // K, Control's own key and the Far Screens key close it; R, the Body's and the Codex's keys open their tabs, and I or E the Inventory (AiTabs).
        if (ModKeyMappings.TERMINAL.matches(keyCode, scanCode) || ModKeyMappings.CONTROL_TAB.matches(keyCode, scanCode)
                || ModKeyMappings.FAR_SCREENS.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        int keyTab = ModKeyMappings.REPLICATOR.matches(keyCode, scanCode) ? AiTabs.REPLICATOR
                : ModKeyMappings.BODY_TAB.matches(keyCode, scanCode) ? AiTabs.BODY
                : ModKeyMappings.CODEX_TAB.matches(keyCode, scanCode) ? AiTabs.CODEX : -1;
        if (keyTab >= 0) {
            minecraft.setScreen(AiTabs.screen(AiTabs.route(keyTab)));
            return true;
        }
        if (ModKeyMappings.INVENTORY.matches(keyCode, scanCode) || minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            ClientInventoryController.open(minecraft);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.panel(graphics, layout.left(), layout.top(), ControlLayout.WIDTH, ControlLayout.HEIGHT, margin);
        Kit.pane(graphics, layout.left() + ControlLayout.PANE_LEFT, layout.top() + ControlLayout.PANE_TOP, layout.left() + ControlLayout.PANE_RIGHT,
                layout.top() + ControlLayout.listBottom(picking()));
        if (picking()) {
            Kit.pane(graphics, layout.left() + ControlLayout.PANE_LEFT, layout.top() + ControlLayout.DETAIL_TOP,
                    layout.left() + ControlLayout.PANE_RIGHT, layout.top() + ControlLayout.PANE_BOTTOM);
        }
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // No blur behind our screens (the UI redo, row n1202k-ui-backdrop): the world shows through Kit's light tint.
    }

    @Override
    protected void renderMenuBackground(GuiGraphics graphics) {
        Kit.backdrop(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.CONTROL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        HudMarks marks = marks();
        showPin(marks);
        super.render(graphics, mouseX, mouseY, partialTick);
        int x0 = layout.left() + ControlLayout.ROW_LEFT;
        int x1 = layout.left() + ControlLayout.PANE_RIGHT - ControlLayout.INSIDE;
        int rowRight = layout.left() + ControlLayout.ROW_RIGHT;
        Component message = ControlLayout.message(sections);
        if (message != null) {
            graphics.drawWordWrap(font, message, x0 + 2, layout.rowY(0) + 4, x1 - x0 - 4, Kit.DIM);
            ActionBarEcho.draw(graphics, font, width, height, partialTick);
            return;
        }
        int total = lines.size();
        boolean picking = picking();
        scroll = ControlLayout.clampScroll(scroll, total, picking);
        int hovered = layout.rowAt(mouseX, mouseY, scroll, total, picking);
        int shown = Math.min(ControlLayout.rowsThatFit(picking), total - scroll);
        List<Component> tooltip = new ArrayList<>();
        for (int i = 0; i < shown; i++) {
            int index = scroll + i;
            int y = layout.rowY(i);
            switch (lines.get(index)) {
                case ControlLayout.Header header ->
                        PaneHeader.draw(graphics, font, x0, y + ControlLayout.HEADER_IN_LINE, rowRight, header.title(), header.count(), header.most());
                case ControlLayout.Note note -> {
                    // One line stands in the middle; a longer one (the far list's empty line) wraps to two inside the line's 20 px.
                    int room = rowRight - x0 - 4;
                    int top = font.split(note.text(), room).size() > 1 ? y + 1 : y + 6;
                    graphics.drawWordWrap(font, note.text(), x0 + 2, top, room, Kit.DIM);
                }
                case ControlLayout.Item item -> drawRow(graphics, item, index == hovered, index == pickedIndex, y, tooltip, marks);
                case ControlLayout.DroneLine drone -> drawDrone(graphics, drone, index == hovered, y, tooltip);
            }
        }
        Kit.scrollBar(graphics, layout.left() + ControlLayout.BAR_X, layout.bar(total, picking), scroll, draggingBar);
        ControlLayout.Item item = pickedItem();
        if (item != null) {
            drawDetail(graphics, item);
            drawSettings(graphics, item, mouseX, mouseY, tooltip);
            drawPin(graphics, item, marks);
        }
        if (!tooltip.isEmpty()) {
            graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        }
        // The panel covers the action bar at GUI scale 2, where a refused rename says why (known issue control-tab-rename-refusal-hidden).
        ActionBarEcho.draw(graphics, font, width, height, partialTick);
    }

    /** The picked row's detail pane: its name on the title line beside the open button, its place, then its state lines or why there are none. */
    private void drawDetail(GuiGraphics graphics, ControlLayout.Item item) {
        FarScreenRow row = item.row();
        int x = layout.left() + ControlLayout.DETAIL_TEXT_X;
        if (nameBox == null || !nameBox.isVisible()) {
            // A row that is not renamed here (an addon's, or not loaded) shows its name as words.
            int room = item.openable() ? ControlLayout.NAME_ROOM : ControlLayout.DETAIL_ROOM;
            String name = CutLines.fit(font::width, ControlLayout.name(item, FarRowText.block(row).map(Block::getName)).getString(), room);
            graphics.drawString(font, name, x, layout.top() + ControlLayout.OPEN_Y + 3, Kit.TEXT, false);
        }
        int room = ControlLayout.detailRoom(!item.settings().isEmpty());
        graphics.drawString(font, CutLines.fit(font::width, FarRowText.where(row).getString(), room), x,
                layout.top() + ControlLayout.detailLineY(0), Kit.DIM, false);
        List<Component> state = ControlLayout.state(item);
        int color = item.state().isEmpty() ? Kit.DIM : Kit.TEXT;
        for (int i = 0; i < state.size(); i++) {
            graphics.drawString(font, CutLines.fit(font::width, state.get(i).getString(), room), x,
                    layout.top() + ControlLayout.detailLineY(i + 1), color, false);
        }
    }

    /**
     * The settings column's words: each setting's name (dim when not active; a refusal's words in its place, in caution), a number's value
     * between its - and +, and the column's scroll bar when it holds more than fits. The buttons draw themselves.
     */
    private void drawSettings(GuiGraphics graphics, ControlLayout.Item item, int mouseX, int mouseY, List<Component> tooltip) {
        List<ControlRowsPayload.Setting> settings = item.settings();
        int shown = Math.min(ControlLayout.settingsThatFit(), settings.size() - settingScroll);
        for (int i = 0; i < shown; i++) {
            ControlRowsPayload.Setting setting = settings.get(settingScroll + i);
            SettingKey key = new SettingKey(item.row().place(), setting.id());
            ControlSettingAnswerPayload answer = answers.get(key);
            boolean refused = answer != null && !answer.applied();
            Component name = refused ? answer.text() : ControlLayout.settingName(setting.id());
            String cut = CutLines.fit(font::width, name.getString(), ControlLayout.SETTING_NAME_ROOM);
            int y = layout.settingY(i);
            int x = layout.left() + ControlLayout.SETTINGS_X;
            graphics.drawString(font, cut, x, y + 1, refused ? Kit.CAUTION : setting.active() ? Kit.TEXT : Kit.DIM, false);
            if (!cut.equals(name.getString()) && mouseX >= x && mouseX < x + ControlLayout.SETTING_NAME_ROOM && mouseY >= y
                    && mouseY < y + ControlLayout.SETTING_LINE) {
                tooltip.add(name);
            }
            if (setting.kind() instanceof ControlRowsPayload.Kind.Slider) {
                int room = ControlLayout.CONTROL_WIDTH - 2 * ControlLayout.STEP_WIDTH - 4;
                String value = CutLines.fit(font::width, shown(key, setting).getString(), room);
                int middle = layout.left() + ControlLayout.CONTROL_X + ControlLayout.CONTROL_WIDTH / 2;
                graphics.drawString(font, value, middle - font.width(value) / 2, y + 1, setting.active() ? Kit.TEXT : Kit.DIM, false);
            }
        }
        if (settings.size() > ControlLayout.settingsThatFit()) {
            Kit.scrollBar(graphics, layout.left() + ControlLayout.BAR_X, layout.settingBar(settings.size()), settingScroll, false);
        }
    }

    /**
     * The pin line's words beside the switch: "n / 16 on HUD", or the cap's refusal in caution after a click it refused; and the pin mark
     * at the switch's left while the row's block shows on the HUD.
     */
    private void drawPin(GuiGraphics graphics, ControlLayout.Item item, HudMarks marks) {
        if (pinButton == null || !pinButton.visible) {
            return;
        }
        boolean refused = pinRefusedFor != null;
        Component text = refused ? ControlLayout.pinsFull() : ControlLayout.onHud(marks);
        graphics.drawString(font, CutLines.fit(font::width, text.getString(), ControlLayout.PIN_TEXT_ROOM), layout.left() + ControlLayout.PIN_TEXT_X,
                layout.top() + ControlLayout.PIN_Y + 1, refused ? Kit.CAUTION : Kit.DIM, false);
        if (ControlLayout.pinned(item, marks)) {
            pinMark(graphics, layout.left() + ControlLayout.PIN_X + 3, layout.top() + ControlLayout.PIN_Y + (ControlLayout.PIN_LINE - Kit.DOT) / 2);
        }
    }

    /** The mark of a block that shows on the HUD: a cyan dot in an outline, {@link Kit#DOT} px across, its top left at {@code x, y}. */
    private static void pinMark(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + Kit.DOT, y + Kit.DOT, Kit.OUTLINE);
        graphics.fill(x + 1, y + 1, x + Kit.DOT - 1, y + Kit.DOT - 1, Kit.CYAN);
    }

    private void drawRow(GuiGraphics graphics, ControlLayout.Item item, boolean hovered, boolean chosen, int y, List<Component> tooltip,
            HudMarks marks) {
        FarScreenRow row = item.row();
        int x0 = layout.left() + ControlLayout.ROW_LEFT;
        int x1 = layout.left() + ControlLayout.ROW_RIGHT;
        graphics.fill(x0, y + 1, x1, y + ControlLayout.ROW_HEIGHT - 1, chosen ? Kit.ROW_SELECTED : Kit.ROW);
        if (hovered && !chosen) {
            graphics.renderOutline(x0, y + 1, x1 - x0, ControlLayout.ROW_HEIGHT - 2, Kit.CYAN_DIM);
        }
        ItemStack icon = FarRowText.block(row).map(found -> new ItemStack(found.asItem())).orElse(ItemStack.EMPTY);
        if (!icon.isEmpty()) {
            graphics.renderItem(icon, layout.left() + ControlLayout.ICON_X, y + 2);
        }
        Component dimension = FarRowText.dimensionName(row.place().dimension().location());
        String whole = FarRowText.label(row, Optional.of(ControlLayout.name(item, FarRowText.block(row).map(Block::getName))), dimension).getString();
        boolean pinned = ControlLayout.pinned(item, marks);
        String shownText = CutLines.fit(font::width, whole, ControlLayout.textRoom(pinned));
        graphics.drawString(font, shownText, layout.left() + ControlLayout.TEXT_X, y + 6, row.ready() ? Kit.TEXT : Kit.DIM, false);
        if (pinned) {
            pinMark(graphics, layout.left() + ControlLayout.PIN_MARK_X, y + (ControlLayout.ROW_HEIGHT - Kit.DOT) / 2);
        }
        if (hovered) {
            // A cut label is read whole under the mouse; the place tells two machines of one kind apart.
            if (!shownText.equals(whole)) {
                tooltip.add(Component.literal(whole));
            }
            tooltip.add(FarRowText.where(row));
        }
    }

    /** A helper drone's row: its icon and words, dim when not loaded; under the mouse, the words whole if cut and its place (its last, not loaded). */
    private void drawDrone(GuiGraphics graphics, ControlLayout.DroneLine line, boolean hovered, int y, List<Component> tooltip) {
        GridDronesPayload.Drone drone = line.drone();
        graphics.fill(layout.left() + ControlLayout.ROW_LEFT, y + 1, layout.left() + ControlLayout.ROW_RIGHT, y + ControlLayout.ROW_HEIGHT - 1, Kit.ROW);
        graphics.renderItem(new ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get()), layout.left() + ControlLayout.ICON_X, y + 2);
        String whole = line.text().getString();
        String shownText = CutLines.fit(font::width, whole, ControlLayout.TEXT_ROOM);
        graphics.drawString(font, shownText, layout.left() + ControlLayout.TEXT_X, y + 6, drone.loaded() ? Kit.TEXT : Kit.DIM, false);
        if (hovered) {
            if (!shownText.equals(whole)) {
                tooltip.add(line.text());
            }
            var pos = drone.place().pos();
            tooltip.add(Component.translatable(FarRowText.KEY + "where", pos.getX(), pos.getY(), pos.getZ(),
                    FarRowText.dimensionName(drone.place().dimension().location())));
        }
    }

    @Override
    public void removed() {
        AiTabs.closedOn(AiTabs.CONTROL);
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
