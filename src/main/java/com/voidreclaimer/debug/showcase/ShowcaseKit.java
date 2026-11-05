package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.body.Bodies;
import com.voidreclaimer.api.body.Chassis;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.DustLedger;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.energy.EnergyData;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.replicator.Milestones;
import com.voidreclaimer.replicator.Replicator;
import com.voidreclaimer.replicator.ReplicatorData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;

/**
 * The showcase's kit, for a player who asks (the owner's answer: their choice, a fresh survival player without it): a full body,
 * every milestone at once, and dust and energy filled. It changes only the player, never the world.
 */
public final class ShowcaseKit {
    private ShowcaseKit() {}

    public static void apply(ServerPlayer player, ResourceKey<Chassis> chassis) {
        // The body first: what the reserves hold follows it.
        Bodies.store(player, Bodies.preset(chassis, true));
        ReplicatorData data = Replicator.data(player);
        for (Milestones.Entry entry : Milestones.all(player.registryAccess())) {
            data = data.withUnlocked(entry.key());
        }
        Replicator.store(player, data);
        float capacity = DustData.capacity(player);
        DustData dust = player.getData(ModAttachments.DUST);
        for (DustKinds.Entry kind : DustKinds.all(player.registryAccess())) {
            dust = dust.with(kind.id(), capacity);
            DustLedger.raiseTo(player, kind.id(), capacity);
        }
        player.setData(ModAttachments.DUST, dust);
        player.syncData(ModAttachments.DUST);
        EnergyData energy = player.getData(ModAttachments.ENERGY);
        Energy.update(player, new EnergyData(energy.capacity(), energy.capacity(), false), true);
    }
}
