package com.voidreclaimer.debug.showcase;

import com.voidreclaimer.debug.TestScenes;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Getting about the showcase: to an exhibit, or the next or last one in the catalog's order from the one the player is nearest. */
public final class Tour {
    private Tour() {}

    /** The exhibit nearest {@code player} in their dimension, by where it was built (or would be); the hub if none is. */
    public static Exhibit nearest(ServerPlayer player) {
        return Showcase.all().stream().filter(exhibit -> exhibit.dimension() == player.level().dimension())
                .min(Comparator.comparingDouble(exhibit -> {
                    Site site = site(player, exhibit);
                    return site == null ? Double.MAX_VALUE : site.anchor().distSqr(player.blockPosition());
                }))
                .orElse(HubExhibit.INSTANCE);
    }

    /** The exhibit {@code step} after the nearest in catalog order, wrapping round. */
    public static Exhibit step(ServerPlayer player, int step) {
        List<Exhibit> all = Showcase.all();
        int at = all.indexOf(nearest(player));
        return all.get(Math.floorMod(at + step, all.size()));
    }

    /** Where {@code exhibit} stands for {@code player}: where it was built if it was, else where it would be. */
    @Nullable
    public static Site site(ServerPlayer player, Exhibit exhibit) {
        return site(player.getServer(), exhibit, player.getUUID());
    }

    /** Where {@code exhibit} stands: where it was built if it was, else where it would be. */
    @Nullable
    public static Site site(net.minecraft.server.MinecraftServer server, Exhibit exhibit, @Nullable java.util.UUID owner) {
        Optional<ShowcaseState.Built> built = ShowcaseState.of(server).of(exhibit.id());
        Site planned = Showcase.site(server, exhibit, ShowcaseGrid.WORLD, owner, Set.of());
        if (planned == null) {
            return null;
        }
        return built.map(b -> new Site(planned.level(), b.anchor(), exhibit, owner, Set.of())).orElse(planned);
    }

    /** Takes {@code player} to {@code exhibit}'s view and reads them its label. False if its level isn't there. */
    public static boolean go(ServerPlayer player, Exhibit exhibit) {
        Site site = site(player, exhibit);
        if (site == null) {
            return false;
        }
        TestScenes.View view = exhibit.view(site);
        ServerLevel level = site.level();
        player.teleportTo(level, view.at().x, view.at().y, view.at().z, view.yaw(), view.pitch());
        boolean built = ShowcaseState.of(player.getServer()).of(exhibit.id()).isPresent();
        player.sendSystemMessage(Component.literal("Showcase: " + exhibit.id() + " (" + exhibit.wing().title() + ")" + (built ? "" : ", not built yet")));
        for (String line : exhibit.label()) {
            player.sendSystemMessage(Component.literal("  " + line));
        }
        return true;
    }
}
