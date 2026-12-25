package com.voidreclaimer.debug;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.LinkBehaviour;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.voidreclaimer.hull.HullLinkBlockEntity;
import com.voidreclaimer.ship.Ships;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /void_reclaimer debug redstonelinks [pos]}: read only, everything on the two items of the redstone link under the crosshair, or at {@code pos}
 * (Create's own, a Hull Redstone Link or another mod's): what each is, where, how far off in the world (a vessel's block from where the vessel is), whether
 * it sends or receives and how strong, and whether it is in reach. The first line of the answer to "why is this door shut".
 */
public final class RedstoneLinksReadout {
    /** How many of the others are listed, the nearest first. */
    static final int SHOWN = 12;

    private RedstoneLinksReadout() {}

    /** One other link: {@code away} is negative when it is on a vessel that is not loaded. */
    public record Other(String what, BlockPos at, @Nullable String vessel, double away, boolean receives, int strength) {
        boolean inReach(double reach) {
            return away >= 0 && away < reach;
        }
    }

    /** The link that was asked about and the others on its two items, the nearest first. */
    public record Facts(Other own, String items, double reach, List<Other> others) {}

    public static ArgumentBuilder<CommandSourceStack, ?> node() {
        return Commands.literal("redstonelinks")
                .executes(ctx -> {
                    var player = ctx.getSource().getPlayerOrException();
                    return say(ctx.getSource(), player.serverLevel(), DebugReadout.target(player.serverLevel(), player.getEyePosition(), player.getLookAngle()).pos());
                })
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> say(ctx.getSource(), ctx.getSource().getLevel(), BlockPosArgument.getBlockPos(ctx, "pos"))));
    }

    private static int say(CommandSourceStack source, ServerLevel level, @Nullable BlockPos pos) {
        Facts facts = pos == null ? null : read(level, pos);
        if (facts == null) {
            source.sendFailure(Component.literal(pos == null ? "Look at a redstone link, or give a position" : "No redstone link at " + pos.toShortString()));
            return 0;
        }
        lines(facts).forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1 + facts.others().size();
    }

    /** Null where there is no link. */
    @Nullable
    public static Facts read(ServerLevel level, BlockPos pos) {
        LinkBehaviour link = level.isLoaded(pos) ? BlockEntityBehaviour.get(level, pos, LinkBehaviour.TYPE) : null;
        if (link == null) {
            return null;
        }
        Vec3 here = Ships.worldCentre(level, pos);
        List<Other> others = new ArrayList<>();
        for (IRedstoneLinkable other : Create.REDSTONE_LINK_NETWORK_HANDLER.getNetworkOf(level, link)) {
            if (other != link && other.isAlive()) {
                others.add(other(level, other, here));
            }
        }
        others.sort(Comparator.comparingDouble(other -> other.away() < 0 ? Double.MAX_VALUE : other.away()));
        return new Facts(other(level, link, here), item(level, link, true) + " + " + item(level, link, false) + (hull(level, link) != null && hull(level, link).ownVessel() ? ", kept to its own vessel" : ""), AllConfigs.server().logistics.linkRange.get(), others);
    }

    @Nullable
    private static HullLinkBlockEntity hull(ServerLevel level, LinkBehaviour link) {
        return level.getBlockEntity(link.getLocation()) instanceof HullLinkBlockEntity ours ? ours : null;
    }

    /** One kept to its own vessel has marked items on the network: its own two are read from it. */
    private static String item(ServerLevel level, LinkBehaviour link, boolean first) {
        HullLinkBlockEntity ours = hull(level, link);
        var stack = ours != null ? ours.frequency(first) : link.getNetworkKey().get(first).getStack();
        return stack.isEmpty() ? "nothing" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static Other other(ServerLevel level, IRedstoneLinkable link, @Nullable Vec3 here) {
        BlockPos at = link.getLocation();
        Vec3 there = Ships.worldCentre(level, at);
        var ship = Ships.shipAt(level, at);
        // A Linked Controller in a hand sends from its holder's place, where there is no link block.
        String what = link instanceof LinkBehaviour ? BuiltInRegistries.BLOCK.getKey(level.getBlockState(at).getBlock()).toString() : "a controller or another mod's sender";
        int strength = link.isListening() ? heard(level, at) : link.getTransmittedStrength();
        return new Other(what, at, ship == null ? null : String.valueOf(ship.getName()), here == null || there == null ? -1 : here.distanceTo(there), link.isListening(), strength);
    }

    /** What a receiver gives out: the network doesn't keep it, so it is read off the block. */
    private static int heard(ServerLevel level, BlockPos at) {
        int most = 0;
        for (var side : net.minecraft.core.Direction.values()) {
            most = Math.max(most, level.getBlockState(at).getSignal(level, at, side));
        }
        return most;
    }

    public static List<String> lines(Facts facts) {
        List<String> lines = new ArrayList<>();
        Other own = facts.own();
        lines.add(own.what() + " at " + own.at().toShortString() + aboard(own) + ", on " + facts.items());
        lines.add("  " + does(own) + "; links reach " + (int) facts.reach() + " blocks");
        long heard = facts.others().stream().filter(other -> !other.receives() && other.strength() > 0 && other.inReach(facts.reach())).count();
        lines.add("  others on its two items: " + (facts.others().isEmpty() ? "none loaded" : facts.others().size() + ", " + heard + " of them sending in reach"));
        for (Other other : facts.others().subList(0, Math.min(SHOWN, facts.others().size()))) {
            String far = other.away() < 0 ? "its vessel is not loaded" : String.format(Locale.ROOT, "%.1f blocks away, %s", other.away(), other.inReach(facts.reach()) ? "in reach" : "OUT OF REACH");
            lines.add("  - " + other.what() + " at " + other.at().toShortString() + aboard(other) + ": " + does(other) + ", " + far);
        }
        if (facts.others().size() > SHOWN) {
            lines.add("  and " + (facts.others().size() - SHOWN) + " further off");
        }
        return lines;
    }

    private static String aboard(Other link) {
        return link.vessel() == null ? "" : " aboard " + link.vessel();
    }

    private static String does(Other link) {
        return (link.receives() ? "receives " : "sends ") + link.strength();
    }
}
