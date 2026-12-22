package com.voidreclaimer.ship;

import com.voidreclaimer.station.StationMath;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.index.SableTags;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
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
 * What is fixed to a vessel or stands on it without being one of its blocks: super glue, honey glue, item frames, paintings, armor stands, minecarts.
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

    /** Whether {@code entity} goes along: kept in a plot, and not a contraption or a seat, which go with their blocks. */
    static boolean goesAlong(Entity entity) {
        EntityType<?> type = entity.getType();
        return type.is(SableTags.RETAIN_IN_SUB_LEVEL) && (!type.is(SableTags.DESTROY_WITH_SUB_LEVEL) || isGlue(entity));
    }

    /** Create's super glue, or Simulated's honey glue: a box over the blocks it joins, which dies with its vessel. */
    private static boolean isGlue(Entity entity) {
        return entity.getType().is(SUPER_GLUE) || entity instanceof HoneyGlueEntity;
    }

    /** Takes them off {@code ship}, whose plot turns about {@code centre}; nothing drops, since each is set down again by {@link #setDown}. */
    public static List<Carried> pickUp(ServerLevel level, ServerSubLevel ship, BlockPos centre) {
        var blocks = ship.getPlot().getBoundingBox();
        if (blocks == null) {
            return List.of();
        }
        AABB box = new AABB(blocks.minX(), blocks.minY(), blocks.minZ(), blocks.maxX() + 1.0, blocks.maxY() + 1.0, blocks.maxZ() + 1.0).inflate(REACH);
        return take(level, box, e -> Sable.HELPER.getContaining(e) == ship, centre);
    }

    /**
     * Takes what goes along with {@code blocks}, which are about to become a vessel by Sable's bare assembly: the glue over any of them, and
     * what stands on or in one. What hangs on them is left, since that assembly moves it itself.
     */
    public static List<Carried> pickUpFrom(ServerLevel level, Collection<BlockPos> blocks, BlockPos centre) {
        if (blocks.isEmpty()) {
            return List.of();
        }
        Set<BlockPos> places = new HashSet<>(blocks);
        AABB box = null;
        for (BlockPos place : places) {
            box = box == null ? new AABB(place) : box.minmax(new AABB(place));
        }
        var in = Sable.HELPER.getContaining(level, centre);
        return take(level, box.inflate(1.0), e -> !(e instanceof BlockAttachedEntity) && Sable.HELPER.getContaining(e) == in
                && (isGlue(e) ? BlockPos.betweenClosedStream(e.getBoundingBox().deflate(0.1)).anyMatch(places::contains)
                        : places.contains(e.blockPosition()) || places.contains(e.getOnPos())), centre);
    }

    private static List<Carried> take(ServerLevel level, AABB box, Predicate<Entity> which, BlockPos centre) {
        List<Carried> carried = new ArrayList<>();
        for (Entity entity : level.getEntitiesOfClass(Entity.class, box, e -> e.isAlive() && !e.isPassenger() && goesAlong(e) && which.test(e))) {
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
                Vec3 at = Vec3.atLowerCornerOf(centre).add(StationMath.rotatePoint(one.offset(), quarterTurns));
                entity.moveTo(at.x, at.y, at.z, yaw, entity.getXRot());
                entity.getPassengers().forEach(entity::positionRider);
            }
            level.addFreshEntityWithPassengers(entity);
            if (entity instanceof HoneyGlueEntity honey) {
                // Moving one leaves the blocks it notes for itself, and what the players see, where they were.
                honey.setBoundsAndSync(honey.getBoundingBox());
            }
        }
    }
}
