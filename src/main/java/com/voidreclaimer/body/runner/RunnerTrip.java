package com.voidreclaimer.body.runner;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.voidreclaimer.registry.ModCodecs;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Where a Runner's bot is while it is not simply in its cradle ({@code runner_trip} on the pack), and the one place the stack it carries is:
 * it left the inventory or the storage in the tick it came here, and leaves here in the tick it is put in the other. Everyone who sees the
 * body is sent it, and draws the bot from it.
 *
 * @param leg       which way it flies, or {@link Leg#HELD}
 * @param carried   what it carries, empty for empty hooks
 * @param dimension where it flies: a body that is elsewhere has it back at once
 * @param home      the Fabricator it flies to or from
 * @param from      where in the world this leg began
 * @param left      the game time this leg began
 * @param arrives   the game time it ends
 */
public record RunnerTrip(Leg leg, ItemStack carried, ResourceKey<Level> dimension, BlockPos home, Vec3 from, long left, long arrives) {
    /** Fixed by design: a trip is there and back, and after it the bot may be left holding a stack. */
    public enum Leg implements StringRepresentable {
        /** From the body to its home. */
        OUT,
        /** From its home to the body. */
        BACK,
        /** In its cradle, with a stack the inventory has no room for. */
        HELD;

        /** A leg this version doesn't know reads as held, so the stack is handed over and not flown. */
        static final Codec<Leg> CODEC = Codec.STRING.xmap(name -> {
            for (Leg leg : values()) {
                if (leg.getSerializedName().equals(name)) {
                    return leg;
                }
            }
            return HELD;
        }, Leg::getSerializedName);
        static final StreamCodec<ByteBuf, Leg> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[Math.floorMod(id, values().length)], Enum::ordinal);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<RunnerTrip> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Leg.CODEC.optionalFieldOf("leg", Leg.HELD).forGetter(RunnerTrip::leg),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("carried", ItemStack.EMPTY).forGetter(RunnerTrip::carried),
            ModCodecs.ID.xmap(id -> ResourceKey.create(Registries.DIMENSION, id), ResourceKey::location).fieldOf("dimension").forGetter(RunnerTrip::dimension),
            BlockPos.CODEC.fieldOf("home").forGetter(RunnerTrip::home),
            Vec3.CODEC.fieldOf("from").forGetter(RunnerTrip::from),
            Codec.LONG.fieldOf("left").forGetter(RunnerTrip::left),
            Codec.LONG.fieldOf("arrives").forGetter(RunnerTrip::arrives)
    ).apply(instance, RunnerTrip::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RunnerTrip> STREAM_CODEC = StreamCodec.of((buf, trip) -> {
        Leg.STREAM_CODEC.encode(buf, trip.leg);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, trip.carried);
        buf.writeResourceKey(trip.dimension);
        buf.writeBlockPos(trip.home);
        buf.writeVec3(trip.from);
        buf.writeVarLong(trip.left);
        buf.writeVarLong(trip.arrives);
    }, buf -> new RunnerTrip(Leg.STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readResourceKey(Registries.DIMENSION),
            buf.readBlockPos(), buf.readVec3(), buf.readVarLong(), buf.readVarLong()));

    public RunnerTrip {
        carried = carried.copy();
        home = home.immutable();
    }

    /** What it carries, a copy. */
    @Override
    public ItemStack carried() {
        return carried.copy();
    }

    public boolean loaded() {
        return !carried.isEmpty();
    }

    /** Whether the bot is away from its cradle. */
    public boolean flying() {
        return leg != Leg.HELD;
    }

    /** The same trip, back in its cradle with {@code stack} still on its hooks. */
    RunnerTrip held(ItemStack stack) {
        return new RunnerTrip(Leg.HELD, stack, dimension, home, from, left, left);
    }

    /** The same trip carrying {@code stack} now. */
    RunnerTrip carrying(ItemStack stack) {
        return new RunnerTrip(leg, stack, dimension, home, from, left, arrives);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof RunnerTrip trip && leg == trip.leg && ItemStack.matches(carried, trip.carried) && dimension.equals(trip.dimension)
                && home.equals(trip.home) && from.equals(trip.from) && left == trip.left && arrives == trip.arrives;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * leg.hashCode() + ItemStack.hashItemAndComponents(carried)) + Long.hashCode(left) + 7 * Long.hashCode(arrives);
    }
}
