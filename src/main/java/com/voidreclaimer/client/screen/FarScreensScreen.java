package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.FarScreenRow;
import com.voidreclaimer.network.OpenFarScreenPayload;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The far screens list (far machine screens, PR 3c; the Antenna page's four rows): every machine on the player's list, its icon and name,
 * how far and how strong the signal there is, or why it can't be reached. A machine the network reaches is a lit button that opens its
 * screen from afar ({@link OpenFarScreenPayload}); the server reads it all again before it opens anything. Opened by the Far Screens key,
 * from the server's answer ({@code network/FarScreenListPayload}), as it was then: it is not read again while open.
 */
public final class FarScreensScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int ROW_HEIGHT = 22;
    /** Rows on a page; past it a More button pages on, as the shell picker does. */
    static final int ON_A_PAGE = 8;
    private static final int TOP_MARGIN = 24;
    private static final int BOTTOM_MARGIN = 28;
    private static final int ICON = 16;
    private static final int EMPTY_HEIGHT = 2 * ROW_HEIGHT;
    private static final String KEY = "screen.void_reclaimer.far_screens.";

    private final List<FarScreenRow> rows;
    private int page;
    private int left;
    private int top;
    private int panelHeight;

    public FarScreensScreen(List<FarScreenRow> rows) {
        super(Component.translatable(KEY + "title"));
        this.rows = List.copyOf(rows);
    }

    private int shown() {
        return Math.min(ON_A_PAGE, rows.size() - page * ON_A_PAGE);
    }

    @Override
    protected void init() {
        clearWidgets();
        int count = shown();
        panelHeight = TOP_MARGIN + (rows.isEmpty() ? EMPTY_HEIGHT : count * ROW_HEIGHT) + BOTTOM_MARGIN;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        for (int i = 0; i < count; i++) {
            FarScreenRow row = rows.get(page * ON_A_PAGE + i);
            int y = top + TOP_MARGIN + i * ROW_HEIGHT;
            Button button = Button.builder(label(row), b -> open(row)).bounds(left + 10 + ICON + 4, y, WIDTH - 20 - ICON - 4, 20)
                    .tooltip(Tooltip.create(where(row))).build(KitButton::new);
            button.active = row.ready();
            addRenderableWidget(button);
        }
        int bottom = top + panelHeight - BOTTOM_MARGIN + 4;
        if (rows.size() > ON_A_PAGE) {
            addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.uplink.next"), b -> nextPage())
                    .bounds(left + 10, bottom, 60, 20).build(KitButton::new));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left + WIDTH - 70, bottom, 60, 20).build(KitButton::new));
    }

    /** The machine's block, or none when its kind is not known yet or names a block no mod here has. */
    private static Optional<Block> block(FarScreenRow row) {
        return row.kind().flatMap(id -> BuiltInRegistries.BLOCK.getOptional(id)).filter(found -> found != Blocks.AIR);
    }

    /** "Station Core, 1240 blocks: 80%", or what keeps it out of reach. */
    static Component label(FarScreenRow row) {
        Component name = block(row).<Component>map(Block::getName).orElseGet(() -> Component.translatable(KEY + (row.kind().isPresent() ? "unknown" : "machine")));
        Component far = row.sameDimension() ? Component.translatable(KEY + "blocks", name, Math.round(row.distance()))
                : row.status().equals(FarScreenRow.NOT_LOADED) ? name : Component.translatable(KEY + "elsewhere", name, dimensionName(row.place().dimension().location()));
        Component how = row.ready() ? Component.translatable("screen.void_reclaimer.uplink.signal", Math.round(row.strength() * 100f))
                : Component.translatable(KEY + row.status());
        return Component.empty().append(far).append(": ").append(how);
    }

    /** Its place and dimension, for the tooltip: two machines of one kind are told apart by it. */
    private static Component where(FarScreenRow row) {
        var pos = row.place().pos();
        return Component.translatable(KEY + "where", pos.getX(), pos.getY(), pos.getZ(), dimensionName(row.place().dimension().location()));
    }

    /** The dimension's own name, as the shell picker says it; a dimension no pack names stays as its id. */
    private static Component dimensionName(ResourceLocation id) {
        String key = "dimension." + id.getNamespace() + "." + id.getPath();
        return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(id.toString());
    }

    private void open(FarScreenRow row) {
        PacketDistributor.sendToServer(new OpenFarScreenPayload(row.place()));
        // The machine's screen takes this one's place when the server opens it; a refusal is said on the action bar, which shows once this
        // screen is gone.
        onClose();
    }

    private void nextPage() {
        page = (page + 1) * ON_A_PAGE < rows.size() ? page + 1 : 0;
        init();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.frame(graphics, left, top, WIDTH, panelHeight, Kit.margin(WIDTH, panelHeight, width, height));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.FAR_SCREENS_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Kit.label(graphics, font, title, left + 10, top + 8, Kit.ACCENT);
        if (rows.isEmpty()) {
            graphics.drawWordWrap(font, Component.translatable(KEY + "empty"), left + 10, top + TOP_MARGIN + 4, WIDTH - 20, Kit.DIM);
            return;
        }
        int count = shown();
        for (int i = 0; i < count; i++) {
            FarScreenRow row = rows.get(page * ON_A_PAGE + i);
            ItemStack icon = block(row).map(found -> new ItemStack(found.asItem())).orElse(ItemStack.EMPTY);
            if (!icon.isEmpty()) {
                graphics.renderItem(icon, left + 10, top + TOP_MARGIN + i * ROW_HEIGHT + 2);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
