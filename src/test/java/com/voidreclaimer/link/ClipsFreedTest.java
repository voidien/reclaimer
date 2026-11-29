package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import com.voidreclaimer.tether.TetherData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A broken anchor frees the saved copies a link holds (the main body's tag while linked, each outbox's body): only their {@code tether}
 * key is written again, and only where it is anchored at that anchor; the rest of the tag stays as saved.
 */
class ClipsFreedTest {
    private static final ResourceKey<Level> SPACE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse("void_reclaimer:deep_space"));
    private static final GlobalPos ANCHOR = GlobalPos.of(SPACE, new BlockPos(10, 64, -3));
    private static final GlobalPos OTHER = GlobalPos.of(SPACE, new BlockPos(16, 64, -3));
    /** LinkState first: its codecs are built from its nested records', and Place first would find LinkState's half made. */
    private static final LinkState EMPTY = LinkState.NONE;
    private static final LinkState.Place AT = new LinkState.Place(SPACE, Vec3.ZERO, 0f, 0f);

    @Test
    void aTagClippedHereIsFreedItsCooldownKeptAndTheRestRaw() {
        CompoundTag body = saved(TetherData.NONE.withClip(ANCHOR).withTeleportReadyAt(77));
        ListTag items = new ListTag();
        items.add(StringTag.valueOf("gone_mod:thing"));
        body.put("items", items);
        body.putFloat("health", 12.5f);
        CompoundTag freed = ClipsFreed.freedTag(body, ANCHOR, NbtOps.INSTANCE).orElseThrow();
        assertEquals(TetherData.NONE.withTeleportReadyAt(77), tether(freed));
        assertEquals(items, freed.get("items"));
        assertEquals(12.5f, freed.getFloat("health"));
        assertEquals(TetherData.NONE.withClip(ANCHOR).withTeleportReadyAt(77), tether(body), "the saved copy it was given is not changed");
    }

    @Test
    void aTagWithNoTetherAnotherAnchorOrOneItCantReadIsLeft() {
        assertEquals(Optional.empty(), ClipsFreed.freedTag(new CompoundTag(), ANCHOR, NbtOps.INSTANCE));
        assertEquals(Optional.empty(), ClipsFreed.freedTag(saved(TetherData.NONE.withClip(OTHER)), ANCHOR, NbtOps.INSTANCE));
        CompoundTag unreadable = new CompoundTag();
        unreadable.putString("tether", "not a tether");
        assertEquals(Optional.empty(), ClipsFreed.freedTag(unreadable, ANCHOR, NbtOps.INSTANCE));
    }

    @Test
    void anAnchoredTagNotClippedIsFreedToo() {
        CompoundTag freed = ClipsFreed.freedTag(saved(TetherData.NONE.withClip(ANCHOR).withClipped(false)), ANCHOR, NbtOps.INSTANCE).orElseThrow();
        assertEquals(TetherData.NONE, tether(freed));
    }

    @Test
    void theHomeTagAndTheOutboxesClippedHereAreFreedAndCounted() {
        LinkState.Outbox plain = new LinkState.Outbox(UUID.randomUUID(), 1L, new CompoundTag(), AT, true);
        LinkState.Outbox here = new LinkState.Outbox(UUID.randomUUID(), 2L, saved(TetherData.NONE.withClip(ANCHOR)), AT, true);
        LinkState.Outbox there = new LinkState.Outbox(UUID.randomUUID(), 3L, saved(TetherData.NONE.withClip(OTHER)), AT, true);
        LinkState.Link link = new LinkState.Link(UUID.randomUUID(), 4L, saved(TetherData.NONE.withClip(ANCHOR).withTeleportReadyAt(9)), AT);
        LinkState.Dock dock = new LinkState.Dock(UUID.randomUUID(), 5L, 20f, 0f).withFrameTether(TetherData.NONE.withClip(ANCHOR));
        LinkState state = EMPTY.withLink(link).withOutbox(plain).withOutbox(here).withOutbox(there).withDock(dock);

        ClipsFreed.Freed freed = ClipsFreed.freedIn(state, ANCHOR, NbtOps.INSTANCE);

        assertEquals(3, freed.count(), "the dock, the home tag and one outbox");
        assertEquals(TetherData.NONE.withTeleportReadyAt(9), tether(freed.state().link().orElseThrow().home()));
        List<LinkState.Outbox> outboxes = freed.state().outboxes();
        assertEquals(3, outboxes.size());
        assertSame(plain, outboxes.get(0));
        assertEquals(TetherData.NONE, tether(outboxes.get(1).body()));
        assertEquals(here.shell(), outboxes.get(1).shell());
        assertSame(there, outboxes.get(2));
        assertEquals(TetherData.NONE, freed.state().docks().get(0).frameTether());
    }

    @Test
    void aStateThatKeepsNothingHereIsTheSameObject() {
        LinkState state = EMPTY.withLink(new LinkState.Link(UUID.randomUUID(), 4L, saved(TetherData.NONE.withClip(OTHER)), AT))
                .withOutbox(new LinkState.Outbox(UUID.randomUUID(), 1L, saved(TetherData.NONE.withClip(OTHER)), AT, true));
        ClipsFreed.Freed freed = ClipsFreed.freedIn(state, ANCHOR, NbtOps.INSTANCE);
        assertEquals(0, freed.count());
        assertSame(state, freed.state());
        assertSame(EMPTY, ClipsFreed.freedIn(EMPTY, ANCHOR, NbtOps.INSTANCE).state());
    }

    private static CompoundTag saved(TetherData tether) {
        CompoundTag tag = new CompoundTag();
        tag.put("tether", TetherData.CODEC.encodeStart(NbtOps.INSTANCE, tether).getOrThrow());
        return tag;
    }

    private static TetherData tether(CompoundTag tag) {
        return TetherData.CODEC.parse(NbtOps.INSTANCE, tag.get("tether")).getOrThrow();
    }
}
