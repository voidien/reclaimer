package com.voidreclaimer.client.screen;

import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.link.SeatReach;
import com.voidreclaimer.link.ShellRow;
import com.voidreclaimer.link.ShellOrder;
import com.voidreclaimer.network.HopShellPayload;
import com.voidreclaimer.network.OrderShellPayload;
import com.voidreclaimer.network.PickShellPayload;
import com.voidreclaimer.network.RecoverShellPayload;
import com.voidreclaimer.network.ShellListPayload;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Uplink Seat's list of shells: one button each, greyed out when it cannot be reached. From inside a shell (the Uplink key) it is the
 * hop picker: a pick hops, and only a shell ready to link to can be picked; orders and recovery stay at a seat.
 */
public final class ShellPickerScreen extends Screen {
    private static final int WIDTH = 300;
    private static final int ROW_HEIGHT = 22;
    private static final int ROWS_ON_A_PAGE = ShellRow.ON_A_PAGE;
    private static final int TOP_MARGIN = 24;
    private static final int BOTTOM_MARGIN = 28;
    /** One button of a row's orders. */
    private static final int ORDER_WIDTH = 18;
    /** The column left of the rows where a drone's row has the Helper Drone's icon (drone takeover). */
    private static final int ICON_WIDTH = 18;

    private final java.util.Optional<BlockPos> seat;
    private final List<ShellRow> rows;
    private final boolean hop;
    private int page;
    /** The shell whose recovery is waiting for a second click. */
    private UUID confirming;
    private int left;
    private int top;
    private int panelHeight;

    public ShellPickerScreen(ShellListPayload payload) {
        super(Component.translatable(payload.hop() ? "screen.void_reclaimer.uplink.hop_title" : "screen.void_reclaimer.uplink.title"));
        seat = payload.seat();
        rows = List.copyOf(payload.rows());
        hop = payload.hop();
    }

    @Override
    protected void init() {
        clearWidgets();
        int count = Math.min(ROWS_ON_A_PAGE, rows.size() - page * ROWS_ON_A_PAGE);
        panelHeight = TOP_MARGIN + count * ROW_HEIGHT + BOTTOM_MARGIN;
        left = (width - WIDTH) / 2;
        top = (height - panelHeight) / 2;
        int orders = hop ? 0 : ShellOrder.values().length;
        for (int i = 0; i < count; i++) {
            ShellRow row = rows.get(page * ROWS_ON_A_PAGE + i);
            int y = top + TOP_MARGIN + i * ROW_HEIGHT;
            Button button = Button.builder(label(row), b -> pick(row))
                    .bounds(left + 10 + ICON_WIDTH, y, WIDTH - 20 - ICON_WIDTH - orders * ORDER_WIDTH, 20).build(KitButton::new);
            button.active = row.ready() || (!hop && row.recoverable());
            addRenderableWidget(button);
            for (int o = 0; o < orders; o++) {
                ShellOrder order = ShellOrder.values()[o];
                String name = "screen.void_reclaimer.uplink.order." + order.id();
                Button give = Button.builder(Component.translatable(name + ".short"), b -> PacketDistributor.sendToServer(new OrderShellPayload(seat, row.shell(), order)))
                        .bounds(left + WIDTH - 10 - (ShellOrder.values().length - order.ordinal()) * ORDER_WIDTH, y, ORDER_WIDTH, 20)
                        .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(name))).build(KitButton::new);
                // A drone keeps to its job: it takes no orders (drone takeover).
                give.active = row.ready() && !row.drone();
                addRenderableWidget(give);
            }
        }
        int bottom = top + panelHeight - BOTTOM_MARGIN + 4;
        if (rows.size() > ROWS_ON_A_PAGE) {
            addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.uplink.next"), b -> nextPage())
                    .bounds(left + 10, bottom, 60, 20).build(KitButton::new));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left + WIDTH - 70, bottom, 60, 20).build(KitButton::new));
    }

    private Component label(ShellRow row) {
        // A drone is numbered among the shells, and named as what it is.
        String kind = row.drone() ? "screen.void_reclaimer.uplink.drone_" : "screen.void_reclaimer.uplink.";
        Component where = row.sameDimension()
                ? Component.translatable(kind + "here", row.number(), Math.round(row.distance()))
                : Component.translatable(kind + "elsewhere", row.number(), dimensionName(row.dimension()));
        if (row.shell().equals(confirming)) {
            return Component.translatable("screen.void_reclaimer.uplink.confirm_recover");
        }
        Component how = row.ready()
                ? Component.translatable("screen.void_reclaimer.uplink.signal", Math.round(row.strength() * 100f))
                : Component.translatable("screen.void_reclaimer.uplink." + row.status());
        Component label = Component.empty().append(where).append(": ").append(how);
        // A drone's battery stands where a shell would have nothing more to say, when the server has the drone loaded.
        return row.showsBattery() ? label.copy().append(", ").append(Component.translatable("screen.void_reclaimer.uplink.battery",
                Math.round(row.battery() * 100f))) : label;
    }

    /** The dimension's own name, as the objectives list says it; a dimension no pack names stays as its id. */
    private static Component dimensionName(String dimension) {
        net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(dimension);
        String key = id == null ? "" : "dimension." + id.getNamespace() + "." + id.getPath();
        return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key) : Component.literal(dimension);
    }

    private void pick(ShellRow row) {
        if (hop) {
            PacketDistributor.sendToServer(new HopShellPayload(row.shell()));
            onClose();
            return;
        }
        if (row.recoverable() && !row.shell().equals(confirming)) {
            confirming = row.shell();
            init();
            return;
        }
        PacketDistributor.sendToServer(row.recoverable() ? new RecoverShellPayload(seat, row.shell()) : new PickShellPayload(seat, row.shell()));
        onClose();
    }

    private void nextPage() {
        page = (page + 1) * ROWS_ON_A_PAGE < rows.size() ? page + 1 : 0;
        init();
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.SHELL_PICKER_SCREEN_TICK, started);
    }

    private void tickTimed() {
        if (minecraft == null || minecraft.player == null || seat.filter(found -> !SeatReach.inReach(minecraft.player, found)).isPresent()) {
            onClose();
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
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.panel(graphics, left, top, WIDTH, panelHeight, Kit.thinMargin(WIDTH, panelHeight, width, height));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.SHELL_PICKER_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Kit.label(graphics, font, title, left + 10, top + 8, Kit.ACCENT);
        int count = Math.min(ROWS_ON_A_PAGE, rows.size() - page * ROWS_ON_A_PAGE);
        for (int i = 0; i < count; i++) {
            if (rows.get(page * ROWS_ON_A_PAGE + i).drone()) {
                graphics.renderItem(DRONE_ICON, left + 10, top + TOP_MARGIN + i * ROW_HEIGHT + 2);
            }
        }
    }

    /** What a drone's row shows beside it: the Helper Drone item, as the player knows it. */
    private static final net.minecraft.world.item.ItemStack DRONE_ICON = new net.minecraft.world.item.ItemStack(com.voidreclaimer.registry.ModItems.HELPER_DRONE.get());

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
