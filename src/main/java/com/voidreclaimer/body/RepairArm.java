package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.replicator.DustCost;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The Repair Arm: mends the most worn section of a shell of yours it is pointed at, or else of your own body, one section a use. Each costs
 * what the Body tab charges, and a shell is the one body the Body tab can't reach. Ship blocks have no condition to mend, and helper drones no
 * health, so neither is a target yet.
 */
public final class RepairArm {
    private static final int COOLDOWN_TICKS = 20;

    private RepairArm() {}

    static boolean use(ServerPlayer player, ItemStack module) {
        if (player.getCooldowns().isOnCooldown(module.getItem())) {
            return false;
        }
        if (!Energy.canPowerSystems(player)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.repair_arm.no_power"), true);
            return false;
        }
        BodyHost shell = shellAhead(player);
        boolean mended = shell != null ? mend(player, shell) : mendOwn(player);
        if (mended) {
            Energy.consume(player, Config.REPAIR_ARM_ENERGY.get().floatValue());
            player.getCooldowns().addCooldown(module.getItem(), COOLDOWN_TICKS);
        }
        return mended;
    }

    @Nullable
    private static BodyHost shellAhead(ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(player.getLookAngle().scale(Config.REPAIR_ARM_REACH.get()));
        LivingEntity body = BoxCollision.bodyOnLine(player.serverLevel(), eyes, end,
                found -> found instanceof BodyHost host && host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()));
        return body instanceof BodyHost host ? host : null;
    }

    /** The socket of {@code body}'s most worn section, or null if none is worn. */
    @Nullable
    public static String mostWorn(BodyData body) {
        String worst = null;
        float lowest = 1f;
        for (Map.Entry<String, ItemStack> section : body.sections().entrySet()) {
            float condition = Wear.condition(section.getValue());
            if (condition < lowest) {
                lowest = condition;
                worst = section.getKey();
            }
        }
        return worst;
    }

    private static boolean mendOwn(ServerPlayer player) {
        String socket = mostWorn(Bodies.data(player));
        if (socket == null) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.repair_arm.nothing"), true);
            return false;
        }
        return Bodies.repair(player, socket);
    }

    private static boolean mend(ServerPlayer player, BodyHost shell) {
        BodyData body = Bodies.data(shell);
        String socket = mostWorn(body);
        if (socket == null) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.repair_arm.nothing"), true);
            return false;
        }
        ItemStack section = body.section(socket);
        DustCost cost = Wear.repairCost(player.serverLevel().getRecipeManager(), section);
        DustData dust = player.getData(ModAttachments.DUST);
        if (!cost.canAfford(dust)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.body.repair_dust"), true);
            return false;
        }
        player.setData(ModAttachments.DUST, cost.takeFrom(dust));
        player.syncData(ModAttachments.DUST);
        shell.wear(body.withSection(socket, Wear.withCondition(section, 1f)));
        return true;
    }
}
