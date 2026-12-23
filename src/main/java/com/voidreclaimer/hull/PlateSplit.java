package com.voidreclaimer.hull;

import com.voidreclaimer.VoidReclaimer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * The other half of a hull plate cut into a crafted slab (the owner's answer of 2026-12-23): it goes to the player as a second slab, dropped at
 * them when there is no room, and to nobody who builds for free.
 *
 * <p>A placed slab's other half waits for the end of the place event: a claim that refuses the block puts it back and the plate into the hand, and
 * a slab given before that would be one from nothing.
 */
@EventBusSubscriber(modid = VoidReclaimer.MOD_ID)
public final class PlateSplit {
    /** The slab just placed from a plate, until its place event, which follows within the same click. On the server's thread only. */
    private record Placed(ServerPlayer player, BlockPos pos, PlateFamily family) {}

    @Nullable
    private static Placed waiting;

    private PlateSplit() {}

    /** Gives {@code player} the second slab of a plate of {@code family}. */
    static void giveOther(ServerPlayer player, PlateFamily family) {
        if (!player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(new ItemStack(family.slab().get()));
        }
    }

    /** {@code player} placed a slab at {@code pos} from a whole plate: they get the other once no one refuses it. */
    static void placed(ServerPlayer player, BlockPos pos, PlateFamily family) {
        Level level = player.level();
        if (level.captureBlockSnapshots) {
            waiting = new Placed(player, pos.immutable(), family);
        } else {
            // Placed by code, past the click that posts the event.
            giveOther(player, family);
        }
    }

    /**
     * Last of all listeners, and told of a refused place too, so that nothing waits on for a later one. Another block's event in between is let by: Create's
     * Wand of Symmetry posts one for each mirrored block from inside its own listener, before this one hears of the slab.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        Placed placed = waiting;
        if (placed == null || event.getEntity() != placed.player() || !event.getPos().equals(placed.pos())) {
            return;
        }
        waiting = null;
        if (!event.isCanceled()) {
            giveOther(placed.player(), placed.family());
        }
    }
}
