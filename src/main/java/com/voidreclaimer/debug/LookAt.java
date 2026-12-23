package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.ArgumentBuilder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug lookat <entity>}: turns your eyes to the middle of an entity's hit box, from the eyes and not the feet as
 * {@code tp ... facing} does, and says what a click would meet: how far the box is against your reach, and the block or the other entity in
 * the way. For a look in the test client, where a click on a parked body needed exact coordinates. Moves nothing but the way you look.
 */
public final class LookAt {
    private LookAt() {}

    /** Yaw and pitch, in degrees. */
    public record Angles(float yaw, float pitch) {
        /** The way to look from {@code eyes} at {@code target}; straight ahead for one inside the other. */
        public static Angles of(Vec3 eyes, Vec3 target) {
            Vec3 way = target.subtract(eyes);
            if (way.lengthSqr() < 1.0e-12) {
                return new Angles(0f, 0f);
            }
            return new Angles((float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        }
    }

    public static ArgumentBuilder<CommandSourceStack, ?> node() {
        return Commands.literal("lookat").then(Commands.argument("entity", EntityArgument.entity()).executes(ctx -> {
            List<String> lines = look(ctx.getSource().getPlayerOrException(), EntityArgument.getEntity(ctx, "entity"));
            lines.forEach(line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
            return lines.size();
        }));
    }

    /** Turns {@code player} to {@code target} and gives the lines the command prints. */
    public static List<String> look(ServerPlayer player, Entity target) {
        if (target == player) {
            return List.of("That is you: nothing to look at");
        }
        if (target.level() != player.level()) {
            return List.of(name(target) + " is in another dimension, " + target.level().dimension().location());
        }
        Vec3 eyes = player.getEyePosition();
        AABB box = target.getBoundingBox();
        Vec3 middle = box.getCenter();
        Angles angles = Angles.of(eyes, middle);
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), angles.yaw(), angles.pitch(), EnumSet.of(RelativeMovement.X, RelativeMovement.Y, RelativeMovement.Z));
        Vec3 edge = box.contains(eyes) ? eyes : box.clip(eyes, middle).orElse(middle);
        double far = eyes.distanceTo(edge);
        double reach = player.entityInteractionRange();
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "Looking at %s: yaw %.1f, pitch %.1f, its box %.2f blocks from your eyes, %s your reach of %.1f", name(target), angles.yaw(),
                angles.pitch(), far, far <= reach ? "within" : "past", reach));
        BlockHitResult block = player.level().clip(new ClipContext(eyes, edge, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        EntityHitResult other = ProjectileUtil.getEntityHitResult(player, eyes, edge, new AABB(eyes, edge).inflate(1.0),
                found -> found != target && found.isPickable() && !found.isSpectator(), far * far);
        double blockFar = block.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : block.getLocation().distanceTo(eyes);
        double otherFar = other == null ? Double.MAX_VALUE : other.getLocation().distanceTo(eyes);
        if (otherFar < blockFar) {
            lines.add(String.format(Locale.ROOT, "  In the way: %s, %.2f blocks off", name(other.getEntity()), otherFar));
        } else if (blockFar < Double.MAX_VALUE) {
            lines.add(String.format(Locale.ROOT, "  In the way: %s at %s, %.2f blocks off", BuiltInRegistries.BLOCK.getKey(player.level().getBlockState(block.getBlockPos()).getBlock()),
                    block.getBlockPos().toShortString(), blockFar));
        } else {
            lines.add("  Nothing in the way: a click there meets it" + (far <= reach ? "" : " once you are nearer"));
        }
        return lines;
    }

    private static String name(Entity entity) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()) + " " + entity.getUUID().toString().substring(0, 8);
    }
}
