package com.voidreclaimer.ship;

import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.index.SableTags;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What is fixed to a vessel or stands on it without being one of its blocks: super glue, item frames, paintings, armor stands, minecarts.
 * Each is an entity in the vessel's plot (Sable keeps the types tagged {@code #sable:retain_in_sub_level} there). A vessel that is taken
 * apart and built again elsewhere has them picked up first and set down again: Sable deletes the glue with the old vessel and puts the
 * others out into the level it left.
 */
public final class AboardEntities {
    private AboardEntities() {}

    /** How far (blocks) past the vessel's blocks one is looked for: a wide painting hangs over the edge of what holds it. */
    private static final double REACH = 8.0;

    /** Sable's tag for Create's super glue, which it has no constant for. */
    private static final TagKey<EntityType<?>> SUPER_GLUE = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("sable", "super_glue"));

    /** One picked up: all it saves (its riders too), where it was from the vessel's centre block, and the same for the block it hangs in, if it hangs. */
    public record Carried(CompoundTag saved, Vec3 offset, @Nullable BlockPos hungAt) {}

    /** Whether one of {@code type} goes along: kept in a plot, and not a contraption or a seat, which go with their blocks. */
    static boolean goesAlong(EntityType<?> type) {
        return type.is(SableTags.RETAIN_IN_SUB_LEVEL) && (!type.is(SableTags.DESTROY_WITH_SUB_LEVEL) || type.is(SUPER_GLUE));
    }

    /** Takes them off {@code ship}, whose plot turns about {@code centre}; nothing drops, since each is set down again by {@link #setDown}. */
    public static List<Carried> pickUp(ServerLevel level, ServerSubLevel ship, BlockPos centre) {
        var blocks = ship.getPlot().getBoundingBox();
        if (blocks == null) {
            return List.of();
        }
        AABB box = new AABB(blocks.minX(), blocks.minY(), blocks.minZ(), blocks.maxX() + 1.0, blocks.maxY() + 1.0, blocks.maxZ() + 1.0).inflate(REACH);
        List<Carried> carried = new ArrayList<>();
        for (Entity entity : level.getEntitiesOfClass(Entity.class, box, e -> e.isAlive() && !e.isPassenger() && goesAlong(e.getType()) && Sable.HELPER.getContaining(e) == ship)) {
            CompoundTag saved = new CompoundTag();
            if (!entity.save(saved)) {
                continue;
            }
            carried.add(new Carried(saved, entity.position().subtract(Vec3.atLowerCornerOf(centre)),
                    entity instanceof BlockAttachedEntity hung ? hung.getPos().subtract(centre) : null));
            // As vanilla does for one that changes level: a chest minecart removed any other way spills what it holds.
            entity.getSelfAndPassengers().filter(e -> !(e instanceof Player)).toList().forEach(e -> e.remove(Entity.RemovalReason.CHANGED_DIMENSION));
        }
        return carried;
    }

    /** Sets them down in {@code level}, turned by {@code quarterTurns} about {@code centre}, the block the old vessel's centre block has become. */
    public static void setDown(ServerLevel level, List<Carried> carried, BlockPos centre, int quarterTurns) {
        for (Carried one : carried) {
            Entity entity = EntityType.loadEntityRecursive(one.saved(), level, e -> e);
            if (entity == null) {
                com.voidreclaimer.VoidReclaimer.LOGGER.warn("Could not set down {} aboard a vessel at {}", one.saved().getString("id"), centre);
                continue;
            }
            float yaw = entity.rotate(StationMath.blockRotation(quarterTurns));
            if (one.hungAt() != null) {
                // Placed by the block it hangs in, as a painting two blocks wide has its middle on an edge. Its facing is turned by rotate().
                entity.setPos(Vec3.atCenterOf(centre.offset(StationMath.rotateY(one.hungAt(), quarterTurns))));
            } else {
                Vec3 at = Vec3.atLowerCornerOf(centre).add(turned(one.offset(), quarterTurns));
                entity.moveTo(at.x, at.y, at.z, yaw, entity.getXRot());
                entity.getPassengers().forEach(entity::positionRider);
            }
            level.addFreshEntityWithPassengers(entity);
        }
    }

    /** {@code offset} from a block's lower corner, turned as {@link StationMath#rotateY} turns blocks, about the middle of that block. */
    static Vec3 turned(Vec3 offset, int quarterTurns) {
        double x = offset.x - 0.5, z = offset.z - 0.5;
        return switch (Math.floorMod(quarterTurns, 4)) {
            case 1 -> new Vec3(z + 0.5, offset.y, -x + 0.5);
            case 2 -> new Vec3(-x + 0.5, offset.y, -z + 0.5);
            case 3 -> new Vec3(-z + 0.5, offset.y, x + 0.5);
            default -> offset;
        };
    }
}
