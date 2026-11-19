package com.voidreclaimer.body;

import com.voidreclaimer.Config;
import com.voidreclaimer.api.blockwear.BlockWearStage;
import com.voidreclaimer.blockwear.SwarmMend;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.link.BodyHost;
import com.voidreclaimer.link.HostRole;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.dust.DustData;
import com.voidreclaimer.replicator.DustCost;
import java.util.Map;
import javax.annotation.Nullable;
import com.voidreclaimer.ship.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Repair Arm: mends what it is pointed at, one thing a use: a worn block (a ship's or the world's, i045) a stage, as the Nanite Swarm
 * does and at its price ({@link SwarmMend}), or the most worn section of a shell of yours, whichever is nearer along the aim; or else the
 * most worn section of your own body. A section costs what the Body tab charges, and a shell is the one body the Body tab can't reach.
 * Helper drones have no health, so they are no target yet.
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
        BlockPos worn = wornAhead(player);
        if (worn != null && (shell == null
                || Ships.worldCentre(player.level(), worn).distanceToSqr(player.getEyePosition()) < shell.position().distanceToSqr(player.getEyePosition()))) {
            // A worn block aimed at, nearer than any shell: mended a stage as the Swarm mends, which spends the arm's energy and tells a refusal.
            boolean done = SwarmMend.mend(player, worn, BlockWearStage.REPAIR_ARM, Config.REPAIR_ARM_ENERGY.get().floatValue()) == SwarmMend.Result.MENDED;
            if (done) {
                player.getCooldowns().addCooldown(module.getItem(), COOLDOWN_TICKS);
            }
            return done;
        }
        boolean mended = shell != null ? mend(player, shell) : mendOwn(player);
        if (mended) {
            Modules.spend(player, Config.REPAIR_ARM_ENERGY.get().floatValue());
            player.getCooldowns().addCooldown(module.getItem(), COOLDOWN_TICKS);
        }
        return mended;
    }

    /** The worn block the arm is aimed at ({@link Modules#aim}, a ship's block by its place in the ship), or null. */
    @Nullable
    private static BlockPos wornAhead(ServerPlayer player) {
        HitResult hit = Modules.aim(player);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && SwarmMend.worn(player.level().getBlockState(block.getBlockPos()))) {
            return block.getBlockPos();
        }
        return null;
    }

    @Nullable
    private static BodyHost shellAhead(ServerPlayer player) {
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(player.getLookAngle().scale(Config.REPAIR_ARM_REACH.get()));
        LivingEntity body = BoxCollision.bodyOnLine(player.serverLevel(), eyes, end,
                found -> found instanceof BodyHost host && host.role() == HostRole.SHELL && player.getUUID().equals(host.owner()));
        return body instanceof BodyHost host ? host : null;
    }

    /** The socket of {@code body}'s most worn section, counting the modules on it ({@link Wear#lowest}), or null if none is worn. */
    @Nullable
    public static String mostWorn(BodyData body) {
        String worst = null;
        float lowest = 1f;
        for (Map.Entry<String, ItemStack> section : body.sections().entrySet()) {
            float condition = Wear.lowest(body, section.getKey());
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
        DustCost cost = Wear.repairCost(player.serverLevel().getRecipeManager(), body, socket);
        DustData dust = player.getData(ModAttachments.DUST);
        if (!cost.canAfford(dust)) {
            player.displayClientMessage(Component.translatable("message.void_reclaimer.body.repair_dust"), true);
            return false;
        }
        player.setData(ModAttachments.DUST, cost.takeFrom(dust));
        player.syncData(ModAttachments.DUST);
        shell.wear(Wear.mended(body, socket));
        return true;
    }
}
