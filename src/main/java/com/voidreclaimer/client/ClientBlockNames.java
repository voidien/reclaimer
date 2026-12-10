package com.voidreclaimer.client;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.voidreclaimer.network.AskBlockNamePayload;
import com.voidreclaimer.network.BlockNamePayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The client's few-second memory of the names of blocks looked at (names-look-sync, the Control Panel plan's PR 24): a block's own name
 * lives on the server ({@code control/BlockNames}), so a goggle tooltip asks for it ({@link AskBlockNamePayload}) and shows what came
 * back. It asks only while the player wears goggles and the block shows goggle information, never twice for one place within {@link
 * #RESEND_MILLIS}, and keeps an answer for {@link #KEEP_MILLIS}. An answer for a place it did not ask for is dropped. Everything is
 * forgotten on leaving the world ({@link ClientResets}) and when the level changes (a dimension, a rejoin).
 */
public final class ClientBlockNames {
    /** How long an answer is kept before the place is asked for again. */
    public static final long KEEP_MILLIS = 3_000;
    /** How long an ask waits for its answer before the same place is asked for again (the server drops asks past its limit). */
    public static final long RESEND_MILLIS = 500;
    /** The most places remembered at once; past it, the old ones go first. */
    public static final int MOST = 64;

    private static final Cache CACHE = new Cache();
    @Nullable
    private static ClientLevel level;

    static {
        ClientResets.register("block names looked at", CACHE::size, ClientBlockNames::clear);
    }

    private ClientBlockNames() {}

    /**
     * The own name of the block at {@code pos} in the player's level, as last answered: empty while unknown or when it has none. Asks the
     * server when the answer is missing or old, and only while goggles are worn and the block there shows goggle information.
     */
    public static Optional<String> name(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return Optional.empty();
        }
        sameLevel(minecraft.level);
        long now = Util.getMillis();
        if (CACHE.shouldAsk(pos, now) && GogglesItem.isWearingGoggles(minecraft.player)
                && minecraft.level.getBlockEntity(pos) instanceof IHaveGoggleInformation) {
            CACHE.asked(pos, now);
            PacketDistributor.sendToServer(new AskBlockNamePayload(pos.immutable()));
        }
        return CACHE.known(pos, now);
    }

    /** The server's answer, installed as {@link BlockNamePayload}'s handler. */
    public static void onAnswer(BlockNamePayload answer) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        sameLevel(minecraft.level);
        CACHE.answered(answer.pos(), answer.name(), Util.getMillis());
    }

    private static void sameLevel(ClientLevel now) {
        if (level != now) {
            CACHE.clear();
            level = now;
        }
    }

    private static void clear() {
        CACHE.clear();
        level = null;
    }

    /** What the cache knows of each place, by real time; no game classes but {@link BlockPos}, so it is unit tested. */
    static final class Cache {
        private record Entry(long askedAt, long answeredAt, Optional<String> name) {
            boolean answered() {
                return answeredAt >= 0;
            }
        }

        private final Map<BlockPos, Entry> entries = new HashMap<>();

        /** Whether {@code pos} should be asked for now: never asked, an answer older than the keep, or an ask with no answer for a while. */
        boolean shouldAsk(BlockPos pos, long now) {
            Entry entry = entries.get(pos);
            if (entry == null) {
                return true;
            }
            long since = now - Math.max(entry.askedAt(), entry.answeredAt());
            return entry.answered() && entry.answeredAt() >= entry.askedAt() ? since >= KEEP_MILLIS : since >= RESEND_MILLIS;
        }

        /** Notes an ask for {@code pos}; an answer already known is kept until the new one comes. */
        void asked(BlockPos pos, long now) {
            Entry old = entries.get(pos);
            put(pos.immutable(), new Entry(now, old == null ? -1 : old.answeredAt(), old == null ? Optional.empty() : old.name()));
        }

        /** The server's answer for {@code pos}, taken only when it was asked for. */
        void answered(BlockPos pos, Optional<String> name, long now) {
            Entry old = entries.get(pos);
            if (old != null) {
                entries.put(pos.immutable(), new Entry(old.askedAt(), now, name));
            }
        }

        /** The name last answered for {@code pos}, while not older than twice the keep; empty when none. */
        Optional<String> known(BlockPos pos, long now) {
            Entry entry = entries.get(pos);
            return entry == null || !entry.answered() || now - entry.answeredAt() >= 2 * KEEP_MILLIS ? Optional.empty() : entry.name();
        }

        private void put(BlockPos pos, Entry entry) {
            entries.put(pos, entry);
            if (entries.size() > MOST) {
                BlockPos oldest = null;
                long at = Long.MAX_VALUE;
                for (Iterator<Map.Entry<BlockPos, Entry>> it = entries.entrySet().iterator(); it.hasNext(); ) {
                    Map.Entry<BlockPos, Entry> e = it.next();
                    long seen = Math.max(e.getValue().askedAt(), e.getValue().answeredAt());
                    if (seen < at) {
                        at = seen;
                        oldest = e.getKey();
                    }
                }
                entries.remove(oldest);
            }
        }

        int size() {
            return entries.size();
        }

        void clear() {
            entries.clear();
        }
    }
}
