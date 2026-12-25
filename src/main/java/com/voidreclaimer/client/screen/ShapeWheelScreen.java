package com.voidreclaimer.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.client.input.ModKeyMappings;
import com.voidreclaimer.debug.FrameCost;
import com.voidreclaimer.hull.PlateFamily;
import com.voidreclaimer.hull.PlateItem;
import com.voidreclaimer.hull.PlateShape;
import com.voidreclaimer.hull.PlateShapeChoice;
import com.voidreclaimer.hull.Reshape;
import com.voidreclaimer.hull.ShapedBlock;
import com.voidreclaimer.network.PlateShapePayload;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The shape wheel (the owner's answer n1222b-q-pick, 2026-12-22): hold its key with a hull plate in hand, point at a shape and release (or click) to
 * have the next plates go in as it. A right-click gives the shape to the placed plate the crosshair is on instead, and leaves the wheel open: on
 * the shape that plate has, it turns it. A block that comes in more shapes than one ring holds has two (the owner's answer n1225d-wheel,
 * 2026-12-25): the whole block and the flat shapes inside, the slopes and rounds outside. Doesn't pause the game.
 */
public final class ShapeWheelScreen extends Screen {
    /** From the middle to the middle of a cell on the only ring or the outer one; with the cells it fits the smallest window the game gives, 240 high. */
    static final int RADIUS = 108;
    /** The same on the inner ring: as far in as a cell beside another corner to corner needs. */
    static final int INNER_RADIUS = 76;
    static final int CELL = 22;
    /** The most places one ring holds; a block with more has two. */
    static final int ONE_RING = 19;
    /** The shapes on the inner ring, clockwise after the whole block at its top; the others are on the outer one. */
    static final List<PlateShape> INSIDE = List.of(PlateShape.SLAB, PlateShape.STAIRS, PlateShape.FLOOR_PANEL, PlateShape.HALF_BEAM, PlateShape.HALF_CUBE, PlateShape.POST,
            PlateShape.ROUND_PILLAR, PlateShape.THIN_WALL, PlateShape.PANEL, PlateShape.HALF_WALL);
    /** The shapes on the outer ring, clockwise from the top: each slope with its corners, then the rounds and the fins. */
    static final List<PlateShape> OUTSIDE = List.of(PlateShape.SLOPE, PlateShape.CORNER, PlateShape.INNER_CORNER, PlateShape.UPRIGHT_SLOPE,
            PlateShape.LOW_SLOPE, PlateShape.LOW_CORNER, PlateShape.LOW_INNER_CORNER, PlateShape.HIGH_SLOPE, PlateShape.HIGH_CORNER, PlateShape.HIGH_INNER_CORNER,
            PlateShape.LOW_STEEP_SLOPE, PlateShape.HIGH_STEEP_SLOPE, PlateShape.HOLLOW_EDGE, PlateShape.ROUND_EDGE, PlateShape.ROUND_CORNER, PlateShape.UPRIGHT_ROUND_EDGE,
            PlateShape.FIN, PlateShape.WING);
    /** Nothing is pointed at within this of the middle, where the name and the large picture are. */
    static final int DEAD_ZONE = 24;
    /** The widest a line of words in the middle of one ring may be. */
    private static final int WORDS = 2 * (RADIUS - CELL / 2) - 16;
    /** The same within the inner of two rings, where the name, a smaller picture and the words are closer together. */
    static final int WORDS_INSIDE = 88;
    static final int WORDS_INSIDE_TOP = 1;
    static final int NAME_INSIDE_TOP = -48;

    private final PlateFamily family;
    /** The family's shapes in the order of the wheel's places after the first. */
    private final List<PlateShape> shapes;
    /** How many of the places are on the inner ring; 0 with one ring. */
    private final int inside;
    /** Whether letting go of the key picks and closes; the look at it with no key held ({@code /vrphoto screen shape_wheel}) stays open. */
    private final boolean untilRelease;
    private int hovered = -1;
    /** Whether this wheel was used on a placed plate: letting go of the key then closes it and picks nothing. */
    private boolean reshaped;

    public ShapeWheelScreen(PlateFamily family, boolean untilRelease) {
        super(Component.translatable("screen.void_reclaimer.shape_wheel"));
        this.family = family;
        this.shapes = order(family.shapes());
        this.inside = inside(family.shapes());
        this.untilRelease = untilRelease;
    }

    /**
     * Whether its key opens it for a player who holds a plate: on the Module Wheel's key it leaves the key to that wheel when the main hand is
     * empty (the plate is in the other, as for the Nanite Swarm) and the body has tools to pick, for a tool works from an empty main hand.
     */
    public static boolean comesFirst(boolean mainHandEmpty, boolean hasTools, boolean sharedKey) {
        return !sharedKey || !mainHandEmpty || !hasTools;
    }

    /** How many places the wheel has for a block that comes in {@code shapes}: the whole block, then each shape. */
    static int places(List<PlateShape> shapes) {
        return shapes.size() + 1;
    }

    /** {@code shapes} as the wheel shows them: those of the inner ring, then those of the outer one; on one ring the same, one after the other. */
    static List<PlateShape> order(List<PlateShape> shapes) {
        return Stream.concat(INSIDE.stream(), OUTSIDE.stream()).filter(shapes::contains).toList();
    }

    /** How many places are on the inner ring for a block that comes in {@code shapes}: the whole block and the flat shapes, or 0 when one ring holds all. */
    static int inside(List<PlateShape> shapes) {
        return places(shapes) <= ONE_RING ? 0 : 1 + (int) INSIDE.stream().filter(shapes::contains).count();
    }

    /** The shape at a place of the wheel, clockwise from the top, {@code shapes} in the wheel's {@link #order}; null for the first, the whole block. */
    @Nullable
    static PlateShape shapeAt(int place, List<PlateShape> shapes) {
        return place == 0 ? null : shapes.get(place - 1);
    }

    /** The middle of a place's cell from the wheel's, x and y: the first {@code inside} of the {@code places} are on the inner ring, the rest on the outer. */
    static int[] middle(int place, int places, int inside) {
        boolean inner = place < inside;
        double a = -Math.PI / 2 + (inner ? place : place - inside) * Math.PI * 2 / (inner ? inside : places - inside);
        int radius = inner ? INNER_RADIUS : RADIUS;
        return new int[] {(int) Math.round(Math.cos(a) * radius), (int) Math.round(Math.sin(a) * radius)};
    }

    /** The one of {@code places} on a single ring the mouse points at, by its way from the middle; -1 near the middle. */
    static int placeAt(double dx, double dy, int places) {
        return placeAt(dx, dy, places, 0);
    }

    /** The one of {@code places} the mouse points at: on the ring it is nearer to, by its way from the middle; -1 near the middle. */
    static int placeAt(double dx, double dy, int places, int inside) {
        double away = dx * dx + dy * dy;
        if (away <= DEAD_ZONE * DEAD_ZONE) {
            return -1;
        }
        double between = (INNER_RADIUS + RADIUS) / 2.0;
        boolean inner = inside > 0 && away < between * between;
        int ring = inner ? inside : places - inside;
        double each = Math.PI * 2 / ring;
        return (inner ? 0 : inside) + Math.floorMod((int) Math.floor((Math.atan2(dy, dx) + Math.PI / 2 + each / 2) / each), ring);
    }

    private static Component nameOf(@Nullable PlateShape shape) {
        return Component.translatable(shape == null ? "plate_shape.void_reclaimer.whole" : shape.nameKey());
    }

    /** The placed plate under the crosshair, which a right-click reshapes; null when there is none in reach. */
    @Nullable
    private static BlockHitResult aimed(Minecraft mc) {
        return mc.level != null && mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && PlateFamily.of(mc.level.getBlockState(hit.getBlockPos())) != null ? hit : null;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        long started = FrameCost.start();
        tickTimed();
        FrameCost.end(FrameCost.SHAPE_WHEEL_SCREEN_TICK, started);
    }

    private void tickTimed() {
        if (!untilRelease) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || PlateItem.held(mc.player) == null) {
            onClose();
            return;
        }
        InputConstants.Key key = ModKeyMappings.SHAPE_WHEEL.getKey();
        if (key.getType() == InputConstants.Type.KEYSYM && !InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue())) {
            if (!reshaped) {
                choose();
            }
            onClose();
        }
    }

    /** The shape pointed at becomes the one the next plates go in as, here and on the server. */
    private void choose() {
        if (hovered < 0) {
            return;
        }
        PlateShape shape = shapeAt(hovered, shapes);
        PlateShapeChoice.setClient(shape);
        PacketDistributor.sendToServer(new PlateShapePayload(Optional.ofNullable(shape), Optional.empty()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            BlockHitResult aim = aimed(Minecraft.getInstance());
            if (aim != null && hovered >= 0) {
                PacketDistributor.sendToServer(new PlateShapePayload(Optional.ofNullable(shapeAt(hovered, shapes)), Optional.of(aim)));
                reshaped = true;
            }
            return true;
        }
        choose();
        onClose();
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        long started = FrameCost.start();
        renderTimed(graphics, mouseX, mouseY, partialTick);
        FrameCost.end(FrameCost.SHAPE_WHEEL_SCREEN, started);
    }

    private void renderTimed(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        Minecraft mc = Minecraft.getInstance();
        int cx = width / 2;
        int cy = height / 2;
        int places = places(shapes);
        hovered = placeAt(mouseX - cx, mouseY - cy, places, inside);
        PlateShape chosen = mc.player == null ? null : family.next(PlateShapeChoice.of(mc.player));
        for (int i = 0; i < places; i++) {
            PlateShape shape = shapeAt(i, shapes);
            int[] middle = middle(i, places, inside);
            int x = cx + middle[0];
            int y = cy + middle[1];
            Kit.thin(graphics, x - CELL / 2, y - CELL / 2, x + CELL / 2, y + CELL / 2, ModuleWheelScreen.cellLook(shape == chosen, i == hovered),
                    ClientConfig.SCREEN_OPACITY.get());
            draw(graphics, shape, x, y, 19);
        }
        // The middle: the shape pointed at, or the one picked, large, with its name over it and what a click does under it.
        PlateShape shown = hovered >= 0 ? shapeAt(hovered, shapes) : chosen;
        Component name = nameOf(shown);
        boolean narrow = inside > 0;
        Kit.label(graphics, font, name, cx - font.width(name) / 2, cy + (narrow ? NAME_INSIDE_TOP : -46), hovered >= 0 ? Kit.ACCENT : Kit.TEXT);
        draw(graphics, shown, cx, cy - (narrow ? 20 : 6), narrow ? 32 : 40);
        int y = cy + (narrow ? WORDS_INSIDE_TOP : 24);
        // A wheel used on a placed plate picks nothing when its key is let go.
        if (hovered >= 0 && untilRelease && !reshaped) {
            y = words(graphics, Component.translatable("screen.void_reclaimer.shape_wheel.let_go"), cx, y);
        }
        BlockHitResult aim = aimed(mc);
        if (aim != null) {
            BlockState at = mc.level.getBlockState(aim.getBlockPos());
            PlateFamily placed = PlateFamily.of(at);
            boolean same = placed.shapeOf(at) == shown;
            Component refusal = Reshape.refusal(at, placed, shown);
            Component says = refusal != null ? refusal : Component.translatable(Reshape.splits(at, placed, shown) ? "screen.void_reclaimer.shape_wheel.split" : same ? shown == null ? "screen.void_reclaimer.shape_wheel.placed_whole" : "screen.void_reclaimer.shape_wheel.turn"
                    : "screen.void_reclaimer.shape_wheel.reshape");
            words(graphics, says, cx, y);
        }
    }

    /** {@code text} in the middle of the wheel from {@code y} down, in lines about as long as each other, each on a dark plate; the next free y. */
    private int words(GuiGraphics graphics, Component text, int cx, int y) {
        for (FormattedCharSequence line : font.split(text, evenWidth(inside > 0 ? WORDS_INSIDE : WORDS, wide -> font.split(text, wide).size()))) {
            Kit.label(graphics, font, line, cx - font.width(line) / 2, y, Kit.TEXT);
            y += font.lineHeight + 2;
        }
        return y + 2;
    }

    /** The least width that breaks a text into no more lines than {@code most} does ({@code lines}: how many it takes at a width), so no word is left alone on the last. */
    static int evenWidth(int most, IntUnaryOperator lines) {
        int least = lines.applyAsInt(most);
        int low = 1;
        int high = most;
        while (low < high) {
            int middle = (low + high) / 2;
            if (lines.applyAsInt(middle) <= least) {
                high = middle;
            } else {
                low = middle + 1;
            }
        }
        return high;
    }

    /** The held plate in a shape (null for the whole block), {@code size} pixels, as an item's picture of a block is turned. */
    private void draw(GuiGraphics graphics, @Nullable PlateShape shape, int x, int y, int size) {
        // A slope from its side; a corner from in front of its tip, where both its slopes show and an inner one's bend.
        Direction facing = shape != null && shape.way() == PlateShape.Way.CORNER ? Direction.SOUTH : Direction.EAST;
        BlockState state = shape == null ? family.state(null) : family.state(shape).trySetValue(ShapedBlock.FACING, facing);
        PoseStack poses = graphics.pose();
        poses.pushPose();
        poses.translate(x, y, 100);
        poses.scale(size, -size, size);
        poses.mulPose(Axis.XP.rotationDegrees(30));
        poses.mulPose(Axis.YP.rotationDegrees(135));
        poses.scale(0.625f, 0.625f, 0.625f);
        poses.translate(-0.5, -0.5, -0.5);
        Lighting.setupFor3DItems();
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, poses, graphics.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY, null);
        graphics.flush();
        poses.popPose();
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the world visible, and the plate a right-click changes; no blur or dimming.
    }
}
