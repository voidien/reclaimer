package com.voidreclaimer.client.screen;

import com.voidreclaimer.core.BackupCoreBlockEntity;
import com.voidreclaimer.core.CoreCharging;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.network.CoreActionPayload;
import com.voidreclaimer.registry.ModAttachments;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Backup Core UI: rename the core, see its charges and sunlight progress, and charge it instantly with dust. It says why it can't charge
 * (docs/design/ui.md, "Why not"), and a typed name is kept: through a resize, and on closing, which renames the core as a sign keeps its text.
 */
public final class BackupCoreScreen extends Screen {
    private static final int WIDTH = 220;
    private static final int HEIGHT = 132;
    /** The two lines under the sunlight bar: why the Charge button is grey, then why the bar is still. */
    private static final int WHY_TOP = 78;
    /** The room a line under the bar has: the panel less ten pixels at each side. */
    static final int REASON_ROOM = WIDTH - 20;
    /** Sunlight gets its own colour, not energy's cyan (the owner's answer of 2026-11-07). */
    private static final int SUNLIGHT = 0xFFFFE08A;

    private final BlockPos pos;
    /** A made-up core to show in place of the world's (the picture of {@code /vrphoto screen}), or null for the real screen. */
    private BackupCoreBlockEntity shown;
    /** The sky light to read in place of the one at the core's place (the picture's "dark" and "sunlit" looks), or null to read the place's own. */
    @javax.annotation.Nullable
    private Integer shownSkyLight;
    /** What the player holds, in place of the real body's (the picture's "short" and "no_room" looks), or null to read the player's own. */
    @javax.annotation.Nullable
    private Purse shownPurse;
    private EditBox nameBox;
    /** The name as typed, kept when the screen is laid out again (a resize); null until the player types. */
    private String typed;
    private Button chargeButton;
    private int left;
    private int top;

    public BackupCoreScreen(BlockPos pos) {
        super(Component.translatable("block.void_reclaimer.backup_core"));
        this.pos = pos;
    }

    /**
     * The screen over a core that stands in no world, as {@code /vrphoto screen backup_core} shows it (i072): it reads this core, not the
     * one at its place, and stays open without one. The Rename and Charge buttons still send their orders, for a core that does not exist.
     * With {@code skyLight}, the line that says why the bar is still reads that light, not the place's (which may not be loaded, and so is dark).
     */
    public static BackupCoreScreen picture(BackupCoreBlockEntity core, @javax.annotation.Nullable Integer skyLight) {
        return picture(core, skyLight, null);
    }

    /** What a body holds of dust and how much of each kind it can hold: the two things the line that says why the Charge button is grey reads. */
    public record Purse(DustData dust, float capacity) {}

    /** As {@link #picture(BackupCoreBlockEntity, Integer)}, with the dust the player holds and the room for it read from {@code purse} when it is not null. */
    public static BackupCoreScreen picture(BackupCoreBlockEntity core, @javax.annotation.Nullable Integer skyLight, @javax.annotation.Nullable Purse purse) {
        BackupCoreScreen screen = new BackupCoreScreen(core.getBlockPos());
        screen.shown = core;
        screen.shownSkyLight = skyLight;
        screen.shownPurse = purse;
        return screen;
    }

    private DustData dust() {
        return shownPurse != null ? shownPurse.dust() : minecraft.player.getData(ModAttachments.DUST);
    }

    private float capacity() {
        return shownPurse != null ? shownPurse.capacity() : DustData.capacity(minecraft.player);
    }

    private BackupCoreBlockEntity core() {
        if (shown != null) {
            return shown;
        }
        return minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(pos) instanceof BackupCoreBlockEntity core ? core : null;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        BackupCoreBlockEntity core = core();
        nameBox = addRenderableWidget(new EditBox(font, left + 10, top + 22, WIDTH - 80, 16, Component.translatable("screen.void_reclaimer.core.name")));
        nameBox.setMaxLength(BackupCoreBlockEntity.MAX_NAME_LENGTH);
        nameBox.setValue(typed != null ? typed : core == null ? "" : core.name());
        nameBox.setResponder(value -> typed = value);
        addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.core.rename"), b -> rename())
                .bounds(left + WIDTH - 66, top + 20, 56, 20).build(KitButton::new));
        chargeButton = addRenderableWidget(Button.builder(Component.translatable("screen.void_reclaimer.core.charge",
                        Math.round(CoreCharging.CHARGE_COST.get(DustKinds.METALLIC)), Math.round(CoreCharging.CHARGE_COST.get(DustKinds.SILICATE))),
                b -> PacketDistributor.sendToServer(CoreActionPayload.charge(pos)))
                .bounds(left + 10, top + HEIGHT - 28, 130, 20).build(KitButton::new));
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(left + WIDTH - 70, top + HEIGHT - 28, 60, 20).build(KitButton::new));
    }

    private void rename() {
        BackupCoreBlockEntity core = core();
        String name = BackupCoreBlockEntity.cleanName(nameBox.getValue());
        if (core != null && !name.isEmpty() && !name.equals(core.name())) {
            PacketDistributor.sendToServer(CoreActionPayload.rename(pos, name));
        }
    }

    /** A name typed but not yet sent goes when the screen closes, whichever way: Done, Esc or walking away. */
    @Override
    public void removed() {
        if (typed != null) {
            rename();
        }
        super.removed();
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.BACKUP_CORE_SCREEN_TICK, started);
    }

    private void tickTimed() {
        BackupCoreBlockEntity core = core();
        // A picture has no core to reach, so only the real screen asks whether the player is still within reach of one.
        if (core == null || minecraft.player == null
                || shown == null && !minecraft.player.canInteractWithBlock(pos, com.voidreclaimer.core.BackupCores.REACH)) {
            onClose();
            return;
        }
        chargeButton.active = core.charges() < CoreCharging.MAX_CHARGES && CoreCharging.CHARGE_COST.canAfford(dust());
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (nameBox.isFocused() && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            rename();
            nameBox.setFocused(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.BACKUP_CORE_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        BackupCoreBlockEntity core = core();
        if (core == null) {
            return;
        }
        graphics.drawString(font, title, left + 10, top + 8, Kit.ACCENT, false);
        int y = top + 48;
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.core.charges"), left + 10, y, Kit.TEXT, false);
        for (int i = 0; i < CoreCharging.MAX_CHARGES; i++) {
            int x = left + 70 + i * 14;
            graphics.fill(x, y, x + 10, y + 8, i < core.charges() ? Kit.CYAN : Kit.OUTLINE);
            graphics.renderOutline(x, y, 10, 8, Kit.RIM);
        }
        y += 16;
        graphics.drawString(font, Component.translatable("screen.void_reclaimer.core.sunlight"), left + 10, y, Kit.DIM, false);
        int barX = left + 70;
        graphics.fill(barX, y + 2, barX + 100, y + 6, Kit.OUTLINE);
        int filled = Mth.clamp(Math.round(core.sunFraction() * 100), 0, 100);
        if (filled > 0) {
            graphics.fill(barX, y + 2, barX + filled, y + 6, SUNLIGHT);
        }
        // The reasons, under the bar: why the Charge button is grey (dim when it is only full), then why the bar is still.
        y = top + WHY_TOP;
        var access = minecraft.level.registryAccess();
        var charge = CoreCharging.whyNoCharge(core.charges(), DustKinds.ordered(access, CoreCharging.CHARGE_COST.amounts().keySet()),
                dust(), capacity(), kind -> DustKinds.name(access, kind));
        // A reason wider than the panel (the storage line is a sentence and a half) is cut with an ellipsis and read whole under the mouse.
        if (charge.isPresent()) {
            drawReason(graphics, charge.get(), y, core.charges() >= CoreCharging.MAX_CHARGES ? Kit.DIM : Kit.CAUTION, mouseX, mouseY);
            y += 10;
        }
        var dark = CoreCharging.whyNoSun(core.charges(),
                shownSkyLight != null ? shownSkyLight : com.voidreclaimer.machine.Sunlight.at(minecraft.level, pos));
        if (dark.isPresent()) {
            drawReason(graphics, dark.get(), y, Kit.CAUTION, mouseX, mouseY);
        }
    }

    /** One line under the bar, cut to {@link #REASON_ROOM}, with the whole of it in a tooltip while the mouse is over a cut line. */
    private void drawReason(GuiGraphics graphics, Component reason, int y, int colour, int mouseX, int mouseY) {
        graphics.drawString(font, CutLines.fit(font::width, reason.getString(), REASON_ROOM), left + 10, y, colour, false);
        if (font.width(reason) > REASON_ROOM && mouseX >= left + 10 && mouseX < left + 10 + REASON_ROOM && mouseY >= y && mouseY < y + font.lineHeight) {
            graphics.renderTooltip(font, font.split(reason, 190), mouseX, mouseY);
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        Kit.frame(graphics, left, top, WIDTH, HEIGHT, Kit.margin(WIDTH, HEIGHT, width, height));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
