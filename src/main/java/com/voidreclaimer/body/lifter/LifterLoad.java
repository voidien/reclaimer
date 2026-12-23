package com.voidreclaimer.body.lifter;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The block a Lifter carries: its state, its block entity as it saved itself, and its id. It is kept as the tag it was read from, so nothing in
 * it is lost because it can't be read now: a load always loads, and is read when it is set down. While a move is on its way to the disk it
 * also says where the block's other copy may be ({@link #at}); see {@link Lifters}.
 *
 * <p>A client is sent the state and the id only: a chest's contents stay on the server.
 *
 * @param saved the whole of it; never changed once made
 */
public record LifterLoad(CompoundTag saved) {
    private static final String STATE = "state";
    private static final String BLOCK = "block";
    private static final String ID = "id";
    private static final String AT = "at";

    public static final Codec<LifterLoad> CODEC = CompoundTag.CODEC.xmap(LifterLoad::new, LifterLoad::saved);
    public static final StreamCodec<ByteBuf, LifterLoad> STREAM_CODEC = ByteBufCodecs.COMPOUND_TAG.map(LifterLoad::new, load -> load.shown().saved());

    /** The block {@code state} with the block entity saved as {@code block}, known by {@code id}. */
    static LifterLoad of(BlockState state, CompoundTag block, UUID id) {
        CompoundTag saved = new CompoundTag();
        saved.put(STATE, NbtUtils.writeBlockState(state));
        saved.put(BLOCK, block.copy());
        saved.putUUID(ID, id);
        return new LifterLoad(saved);
    }

    /** What a client is sent. */
    LifterLoad shown() {
        CompoundTag shown = saved.copy();
        shown.remove(BLOCK);
        shown.remove(AT);
        return new LifterLoad(shown);
    }

    /** The carried block's state, or null when this world can't read it: no such block, or a property or value it does not have. */
    @Nullable
    public BlockState state() {
        CompoundTag written = saved.getCompound(STATE);
        ResourceLocation name = ResourceLocation.tryParse(written.getString("Name"));
        if (name == null || !BuiltInRegistries.BLOCK.containsKey(name)) {
            return null;
        }
        HolderGetter<Block> blocks = BuiltInRegistries.BLOCK.asLookup();
        BlockState state = NbtUtils.readBlockState(blocks, written);
        CompoundTag had = written.getCompound("Properties");
        CompoundTag has = NbtUtils.writeBlockState(state).getCompound("Properties");
        // One it has gained since is at its default; one it has lost would be gone for good.
        return had.getAllKeys().stream().allMatch(key -> had.getString(key).equals(has.getString(key))) ? state : null;
    }

    /** The block's name in words, or its id when no loaded mod has it. */
    public net.minecraft.network.chat.Component name() {
        BlockState state = state();
        return state != null ? state.getBlock().getName() : net.minecraft.network.chat.Component.literal(saved.getCompound(STATE).getString("Name"));
    }

    /** What the block entity saved, a copy; empty on a client ({@link LifterHand} gives it back to a pack a creative client moves). */
    Optional<CompoundTag> block() {
        return saved.contains(BLOCK, Tag.TAG_COMPOUND) ? Optional.of(saved.getCompound(BLOCK).copy()) : Optional.empty();
    }

    Optional<UUID> id() {
        return saved.hasUUID(ID) ? Optional.of(saved.getUUID(ID)) : Optional.empty();
    }

    /** Where the block may stand as well, if a crash cut a move in two; empty once that is settled. */
    Optional<GlobalPos> at() {
        return saved.contains(AT) ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, saved.get(AT)).result() : Optional.empty();
    }

    LifterLoad withAt(@Nullable GlobalPos at) {
        CompoundTag changed = saved.copy();
        if (at == null) {
            changed.remove(AT);
        } else {
            changed.put(AT, GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, at).getOrThrow());
        }
        return new LifterLoad(changed);
    }

    /**
     * How many stacks {@code tag} holds, of items or fluids, at any depth: every compound with an {@code id} and a count or an amount. A block
     * entity that reads a tag and writes fewer has lost some, so it is not one that can be moved.
     */
    static int stacks(@Nullable Tag tag) {
        int stacks = 0;
        if (tag instanceof CompoundTag compound) {
            boolean counted = compound.contains("count", Tag.TAG_ANY_NUMERIC) || compound.contains("Count", Tag.TAG_ANY_NUMERIC)
                    || compound.contains("amount", Tag.TAG_ANY_NUMERIC) || compound.contains("Amount", Tag.TAG_ANY_NUMERIC);
            stacks += counted && compound.contains("id", Tag.TAG_STRING) ? 1 : 0;
            for (String key : compound.getAllKeys()) {
                stacks += stacks(compound.get(key));
            }
        } else if (tag instanceof ListTag list) {
            for (Tag entry : list) {
                stacks += stacks(entry);
            }
        }
        return stacks;
    }
}
