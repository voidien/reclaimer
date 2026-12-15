package com.voidreclaimer.marks.display;

import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * One change to what a player's computers draw on one display, as the server tells that player's client ({@code network/DisplayScenePayload};
 * docs/design/ui.md, "Display scene API"; the {@code display-core} PR, from {@code ar-api}'s {@code ArChange}): each change a program
 * makes, or one the scene's lifetime makes, never the whole scene, so a moved layer sends its place and not its objects, and one object put
 * sends that object. Each names its display by the {@code display_target} id ({@code void_reclaimer:world}), so every kind of display
 * the client draws shares these messages; the client hands each to the display it names and applies them in order. Every change holds only
 * records that never change, so it is a snapshot of the scene as it was when the change was made, safe to write on the network thread
 * while the server draws on. Pure.
 *
 * <p>The objects are the 3D world's ({@link ArShape}) and a layer's place is an {@link ArGroup} without its shapes: the only display drawn
 * on a client yet. A 2D display adds its own object and place changes here, under tags of their own.
 */
public sealed interface DisplayChange {
    /** The display this change is to: its {@code display_target} id. */
    ResourceLocation display();

    /**
     * Computer {@code computer}'s layer {@code name} made or changed: its frame, place, turn, scale and whether it is shown, as {@code place}
     * has them; its objects stay as they are ({@code place} carries none). A new layer has none.
     */
    record Layer(ResourceLocation display, int computer, String name, ArGroup place) implements DisplayChange {
        public Layer {
            place = new ArGroup(place.frame(), place.anchor(), place.vessel(), place.x(), place.y(), place.z(), place.yaw(), place.pitch(),
                    place.roll(), place.scale(), place.shown(), Map.of());
        }
    }

    /** Computer {@code computer}'s layer {@code name} taken away with its objects. */
    record RemoveLayer(ResourceLocation display, int computer, String name) implements DisplayChange {}

    /** {@code object} put in computer {@code computer}'s layer {@code layer} as {@code id}, or in place of the one of that id. */
    record Put(ResourceLocation display, int computer, String layer, String id, ArShape object) implements DisplayChange {}

    /** The object {@code id} taken out of computer {@code computer}'s layer {@code layer}. */
    record Remove(ResourceLocation display, int computer, String layer, String id) implements DisplayChange {}

    /** Everything computer {@code computer} draws on the display taken away: its program cleared it, or it stopped or is not the player's. */
    record Clear(ResourceLocation display, int computer) implements DisplayChange {}

    /** Everything every computer draws on the display for this player taken away (the HUD Link Mk II left the core). */
    record ClearAll(ResourceLocation display) implements DisplayChange {}

    StreamCodec<ByteBuf, String> NAME = ByteBufCodecs.stringUtf8(ArScene.LONGEST_NAME * 2);

    /** Each change as its tag, its display, then its own fields. Bounded as {@link ArGroup#STREAM_CODEC} and {@link ArShape#STREAM_CODEC} are. */
    StreamCodec<ByteBuf, DisplayChange> STREAM_CODEC = StreamCodec.of(DisplayChange::write, DisplayChange::read);

    private static void write(ByteBuf buf, DisplayChange change) {
        int tag = switch (change) {
            case Layer layer -> 0;
            case RemoveLayer remove -> 1;
            case Put put -> 2;
            case Remove remove -> 3;
            case Clear clear -> 4;
            case ClearAll all -> 5;
        };
        buf.writeByte(tag);
        ResourceLocation.STREAM_CODEC.encode(buf, change.display());
        switch (change) {
            case Layer layer -> {
                ByteBufCodecs.VAR_INT.encode(buf, layer.computer);
                NAME.encode(buf, layer.name);
                ArGroup.STREAM_CODEC.encode(buf, layer.place);
            }
            case RemoveLayer remove -> {
                ByteBufCodecs.VAR_INT.encode(buf, remove.computer);
                NAME.encode(buf, remove.name);
            }
            case Put put -> {
                ByteBufCodecs.VAR_INT.encode(buf, put.computer);
                NAME.encode(buf, put.layer);
                NAME.encode(buf, put.id);
                ArShape.STREAM_CODEC.encode(buf, put.object);
            }
            case Remove remove -> {
                ByteBufCodecs.VAR_INT.encode(buf, remove.computer);
                NAME.encode(buf, remove.layer);
                NAME.encode(buf, remove.id);
            }
            case Clear clear -> ByteBufCodecs.VAR_INT.encode(buf, clear.computer);
            case ClearAll all -> {}
        }
    }

    private static DisplayChange read(ByteBuf buf) {
        byte tag = buf.readByte();
        if (tag < 0 || tag > 5) {
            throw new DecoderException("no display change " + tag);
        }
        ResourceLocation display = ResourceLocation.STREAM_CODEC.decode(buf);
        return switch (tag) {
            case 0 -> new Layer(display, ByteBufCodecs.VAR_INT.decode(buf), NAME.decode(buf), ArGroup.STREAM_CODEC.decode(buf));
            case 1 -> new RemoveLayer(display, ByteBufCodecs.VAR_INT.decode(buf), NAME.decode(buf));
            case 2 -> new Put(display, ByteBufCodecs.VAR_INT.decode(buf), NAME.decode(buf), NAME.decode(buf), ArShape.STREAM_CODEC.decode(buf));
            case 3 -> new Remove(display, ByteBufCodecs.VAR_INT.decode(buf), NAME.decode(buf), NAME.decode(buf));
            case 4 -> new Clear(display, ByteBufCodecs.VAR_INT.decode(buf));
            default -> new ClearAll(display);
        };
    }
}
