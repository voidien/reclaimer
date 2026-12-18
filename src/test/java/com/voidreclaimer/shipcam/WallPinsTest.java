package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

/** The Feed Card's wall pins ({@code cam-card-wall}): the save and its kept unread pins, the wire, the cap and the panel's frame. */
class WallPinsTest {
    private static final UUID VESSEL = new UUID(1, 2);

    private static GlobalPos at(int x) {
        return GlobalPos.of(Level.OVERWORLD, new BlockPos(x, 64, 0));
    }

    private static WallPins.Pin pin(int x, Direction face, int camera) {
        return new WallPins.Pin(at(x), face, Direction.UP, camera, Optional.empty());
    }

    private static WallPins saveAndLoad(WallPins pins) {
        Tag saved = WallPins.CODEC.encodeStart(NbtOps.INSTANCE, pins).getOrThrow();
        return WallPins.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
    }

    @Test
    void pinsComeBackFromASaveWithTheirVesselAndAGoneModsDimension() {
        GlobalPos far = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("gone_mod", "moon")),
                new BlockPos(-5, 300, 12));
        WallPins pins = new WallPins(List.of(pin(1, Direction.NORTH, 3),
                new WallPins.Pin(far, Direction.UP, Direction.WEST, 9, Optional.of(VESSEL))), List.of());
        assertEquals(pins, saveAndLoad(pins));
        assertEquals(WallPins.NONE, WallPins.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow());
    }

    @Test
    void aPinThatCantBeReadIsKeptAsSavedAndWrittenBack() {
        CompoundTag saved = (CompoundTag) WallPins.CODEC.encodeStart(NbtOps.INSTANCE, new WallPins(List.of(pin(1, Direction.NORTH, 3)), List.of()))
                .getOrThrow();
        CompoundTag alongItsFace = ((CompoundTag) saved.getList("pins", Tag.TAG_COMPOUND).get(0)).copy();
        alongItsFace.putString("up", "south");
        CompoundTag noCamera = ((CompoundTag) saved.getList("pins", Tag.TAG_COMPOUND).get(0)).copy();
        noCamera.putInt("camera", 0);
        CompoundTag later = new CompoundTag();
        later.putString("face", "sideways");
        ListTag list = saved.getList("pins", Tag.TAG_COMPOUND);
        list.add(alongItsFace);
        list.add(noCamera);
        list.add(later);
        WallPins read = WallPins.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(pin(1, Direction.NORTH, 3)), read.pins());
        assertEquals(List.of(alongItsFace, noCamera, later), read.unread());
        assertEquals(read, saveAndLoad(read));
    }

    @Test
    void theWireCarriesTheReadPinsOnlyAndAtMostItsBound() {
        List<WallPins.Pin> many = new ArrayList<>();
        for (int i = 0; i < WallPins.MOST_SENT + 3; i++) {
            many.add(new WallPins.Pin(at(i), Direction.EAST, Direction.UP, i + 1, i % 2 == 0 ? Optional.of(VESSEL) : Optional.empty()));
        }
        ByteBuf buf = Unpooled.buffer();
        WallPins.STREAM_CODEC.encode(buf, new WallPins(many, List.of(new CompoundTag())));
        WallPins sent = WallPins.STREAM_CODEC.decode(buf);
        assertEquals(many.subList(0, WallPins.MOST_SENT), sent.pins());
        assertTrue(sent.unread().isEmpty());
    }

    @Test
    void aNewPinPastTheCapIsRefusedAndAPinnedFaceChangesItsCamera() {
        WallPins pins = WallPins.NONE;
        WallPins.Pinned first = pins.with(pin(1, Direction.NORTH, 3), 2);
        assertEquals(WallPins.Outcome.PINNED, first.outcome());
        WallPins.Pinned same = first.after().with(pin(1, Direction.NORTH, 3), 2);
        assertEquals(WallPins.Outcome.SAME, same.outcome());
        assertSame(first.after(), same.after());
        WallPins two = first.after().with(pin(1, Direction.SOUTH, 3), 2).after();
        assertEquals(2, two.pins().size());
        WallPins.Pinned full = two.with(pin(2, Direction.NORTH, 3), 2);
        assertEquals(WallPins.Outcome.FULL, full.outcome());
        assertSame(two, full.after());
        WallPins.Pinned changed = two.with(pin(1, Direction.SOUTH, 5), 2);
        assertEquals(WallPins.Outcome.CHANGED, changed.outcome());
        assertEquals(List.of(pin(1, Direction.NORTH, 3), pin(1, Direction.SOUTH, 5)), changed.after().pins());
        WallPins down = changed.after().without(at(1), Direction.NORTH);
        assertEquals(List.of(pin(1, Direction.SOUTH, 5)), down.pins());
        assertNull(down.at(at(1), Direction.NORTH));
        assertSame(down, down.without(at(9), Direction.NORTH));
        assertEquals(WallPins.Outcome.PINNED, down.with(pin(2, Direction.NORTH, 3), 2).outcome());
    }

    @Test
    void unreadPinsTakeNoRoomAndStayWhenOthersGo() {
        WallPins pins = new WallPins(List.of(pin(1, Direction.NORTH, 3)), List.of(new CompoundTag(), new CompoundTag()));
        assertEquals(WallPins.Outcome.PINNED, pins.with(pin(2, Direction.NORTH, 3), 2).outcome());
        WallPins none = pins.keeping(pin -> false);
        assertTrue(none.pins().isEmpty());
        assertEquals(2, none.unread().size());
    }

    /** The panel stands just off its face's middle, its picture (the layer's -z) looking out of the face with its top edge up the pin's up. */
    @Test
    void aPanelLooksOutOfItsFaceWithItsTopUp() {
        for (Direction face : Direction.values()) {
            for (Direction up : Direction.values()) {
                if (up.getAxis() == face.getAxis()) {
                    continue;
                }
                WallPins.Pin pin = new WallPins.Pin(GlobalPos.of(Level.OVERWORLD, new BlockPos(10, 20, 30)), face, up, 1, Optional.empty());
                Matrix4d frame = pin.toFrame(new Matrix4d());
                Vector3d middle = frame.transformPosition(new Vector3d());
                double out = 0.5 + WallPins.OFF_FACE;
                assertEquals(new Vector3d(10.5 + face.getStepX() * out, 20.5 + face.getStepY() * out, 30.5 + face.getStepZ() * out), middle, face + " " + up);
                assertEquals(unit(face), frame.transformDirection(new Vector3d(0, 0, -1)), face + " " + up);
                assertEquals(unit(up), frame.transformDirection(new Vector3d(0, 1, 0)), face + " " + up);
                // A turn, not a mirror: a viewer in front sees the picture's x (the layer's -x) to their right.
                assertEquals(1.0, frame.determinant(), 1e-9, face + " " + up);
            }
        }
        // A wall facing north, seen from the north looking south: the viewer's right is west.
        Matrix4d north = new WallPins.Pin(at(0), Direction.NORTH, Direction.UP, 1, Optional.empty()).toFrame(new Matrix4d());
        assertEquals(unit(Direction.WEST), north.transformDirection(new Vector3d(-1, 0, 0)));
    }

    @Test
    void whatAUseOfTheCardDoes() {
        assertEquals(WallPinning.Use.PIN, WallPinning.use(false, false, true, true));
        assertEquals(WallPinning.Use.PIN, WallPinning.use(false, true, true, true));
        assertEquals(WallPinning.Use.NEEDS_MK2, WallPinning.use(false, false, false, true));
        assertEquals(WallPinning.Use.LINK_FIRST, WallPinning.use(false, false, true, false));
        assertEquals(WallPinning.Use.PASS, WallPinning.use(false, false, false, false));
        assertEquals(WallPinning.Use.TAKE_DOWN, WallPinning.use(true, true, false, false));
        assertEquals(WallPinning.Use.PASS, WallPinning.use(true, false, true, true));
    }

    private static Vector3d unit(Direction way) {
        return new Vector3d(way.getStepX(), way.getStepY(), way.getStepZ());
    }
}
