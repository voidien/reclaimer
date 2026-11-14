package com.voidreclaimer.fabricator;

import com.mojang.serialization.Codec;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.DustCost;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Dust the world owes players: a Fabricator job's dust that couldn't go back to its owner's body, because the block broke or what the
 * job makes couldn't be read back, while the owner was away. It goes to them at once if they're online, or at their next login, and is
 * saved with the overworld meanwhile. Dust is a mind's own, so it never drops as an item.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public record DustOwed(Map<UUID, DustCost> owed) {
    public static final DustOwed EMPTY = new DustOwed(Map.of());
    public static final Codec<DustOwed> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, DustCost.CODEC).xmap(DustOwed::new, DustOwed::owed);

    public DustOwed {
        owed = Map.copyOf(owed);
    }

    /** This ledger with {@code dust} more owed to {@code owner}. */
    DustOwed plus(UUID owner, DustCost dust) {
        Map<UUID, DustCost> next = new HashMap<>(owed);
        next.merge(owner, dust, DustOwed::sum);
        return new DustOwed(next);
    }

    /** {@code a} and {@code b} added up, kind by kind. */
    static DustCost sum(DustCost a, DustCost b) {
        Map<ResourceLocation, Float> amounts = new HashMap<>(a.amounts());
        b.amounts().forEach((kind, amount) -> amounts.merge(kind, amount, Float::sum));
        return new DustCost(amounts);
    }

    /**
     * Gives {@code owner} back {@code dust}: into their body now if they're online (in full, past its capacity: it is their own), or
     * at their next login.
     */
    public static void owe(MinecraftServer server, UUID owner, DustCost dust) {
        if (dust.isFree()) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(owner);
        if (player != null) {
            give(player, dust);
            return;
        }
        ServerLevel ledger = server.overworld();
        ledger.setData(ModAttachments.DUST_OWED, ledger.getData(ModAttachments.DUST_OWED).plus(owner, dust));
    }

    /** What the world owes {@code owner}, or none. */
    public static DustCost of(MinecraftServer server, UUID owner) {
        return server.overworld().getData(ModAttachments.DUST_OWED).owed().getOrDefault(owner, DustCost.NONE);
    }

    private static void give(ServerPlayer player, DustCost dust) {
        player.setData(ModAttachments.DUST, dust.giveTo(player.getData(ModAttachments.DUST), Float.MAX_VALUE));
        player.syncData(ModAttachments.DUST);
        player.displayClientMessage(Component.translatable("message.void_reclaimer.fabricator.dust_back").withStyle(ChatFormatting.GRAY), false);
    }

    /** What was owed comes back at login, and leaves the ledger. */
    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getServer() == null) {
            return;
        }
        ServerLevel ledger = player.getServer().overworld();
        DustOwed owed = ledger.getData(ModAttachments.DUST_OWED);
        DustCost dust = owed.owed().get(player.getUUID());
        if (dust != null) {
            Map<UUID, DustCost> left = new HashMap<>(owed.owed());
            left.remove(player.getUUID());
            ledger.setData(ModAttachments.DUST_OWED, new DustOwed(left));
            give(player, dust);
        }
    }
}
