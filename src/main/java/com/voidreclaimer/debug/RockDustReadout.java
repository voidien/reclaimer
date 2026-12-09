package com.voidreclaimer.debug;

import com.voidreclaimer.api.body.ToolModuleType;
import com.voidreclaimer.api.dust.RockDust;
import com.voidreclaimer.asteroid.Drilling;
import com.voidreclaimer.body.Modules;
import com.voidreclaimer.Config;
import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.energy.Energy;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.registry.ModDataMaps;
import com.voidreclaimer.registry.ModRegistries;
import com.voidreclaimer.registry.ModTags;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@code /void_reclaimer debug rockdust <pos>} and {@code debug rockdust id <block>}: read-only, how a block is mined and what dust it
 * gives: its tags (needs a drill, ore, rich rock, asteroid rock), its {@code rock_dust} data map entry ({@link RockDust}) and whether a
 * pack registers its kind, the dust one grind gives with the config's multipliers, and what the running player's active tool does to it
 * (ground to dust, taken whole, or refused), all as {@link Drilling#onBreak} decides it. A pack maker sees why a block gives what it gives
 * without drilling it (idea n1201d-debug-rockdust, built under the standing yes for read-only debug aids, 2026-12-09).
 */
public final class RockDustReadout {
    private RockDustReadout() {
    }

    /** What the running player's tool is, for the verdict line; {@code id} is null when no tool module is active. */
    record Tool(@Nullable String id, boolean digs, boolean grinds, boolean takesOreWhole, boolean powered) {
    }

    /**
     * The readout's lines. {@code tool} is null when the command has no player (a console or a command block). {@code kindKnown}: whether
     * a pack registers the entry's dust kind; an unknown kind is ground for no dust.
     */
    static List<String> lines(String block, boolean needsDrill, boolean ore, boolean rich, boolean asteroidRock, @Nullable RockDust rock,
                              boolean kindKnown, float drillDustYield, float richRockDust, @Nullable Tool tool) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "%s: needs a drill %s, ore %s, rich rock %s, asteroid rock %s",
                block, yes(needsDrill), yes(ore), yes(rich), yes(asteroidRock)));
        float dust = 0f;
        if (rock == null) {
            lines.add("rock_dust entry: none, so grinding it gives no dust");
        } else {
            lines.add(String.format(Locale.ROOT, "rock_dust entry: %s, yield %s%s", rock.kind(), num(rock.yield()),
                    kindKnown ? "" : " (no pack registers this kind: grinding it gives no dust)"));
            if (kindKnown) {
                dust = Drilling.dustYield(drillDustYield, rock.yield(), rich, richRockDust);
                lines.add(String.format(Locale.ROOT, "One grind gives %s %s (drillDustYield %s x yield %s%s)", num(dust), rock.kind(),
                        num(drillDustYield), num(rock.yield()), rich ? " x richRockDust " + num(richRockDust) : ""));
            }
        }
        if (!needsDrill) {
            lines.add("Not drill rock (#void_reclaimer:needs_drill): it breaks as any block does, and its entry is never read");
            return lines;
        }
        if (tool == null) {
            lines.add("No player ran this, so no tool to judge");
            return lines;
        }
        if (tool.id() == null) {
            lines.add("Your tool: none active (an empty hand and a tool module are needed), so you can't break it");
            return lines;
        }
        String verdict;
        if (!tool.digs()) {
            verdict = "refused: this tool does not dig asteroid rock";
        } else if (!tool.powered()) {
            verdict = "refused: your body has no energy to power it";
        } else if (Drilling.ground(ore, rich, asteroidRock, tool.grinds(), tool.takesOreWhole())) {
            verdict = rock != null && kindKnown ? "ground to dust, " + num(dust) + " " + rock.kind() : "ground to nothing (no dust)";
        } else {
            verdict = "comes out whole";
        }
        lines.add(String.format(Locale.ROOT, "Your tool %s (grinds rock %s, takes ore whole %s): %s",
                tool.id(), yes(tool.grinds()), yes(tool.takesOreWhole()), verdict));
        return lines;
    }

    private static String yes(boolean b) {
        return b ? "yes" : "no";
    }

    private static String num(float f) {
        return f == Math.rint(f) ? String.format(Locale.ROOT, "%.0f", f) : String.format(Locale.ROOT, "%.3f", f).replaceAll("0+$", "");
    }

    public static int command(CommandSourceStack source, BlockPos pos) {
        BlockState state = source.getLevel().getBlockState(pos);
        String what = BuiltInRegistries.BLOCK.getKey(state.getBlock()) + String.format(Locale.ROOT, " at %d %d %d", pos.getX(), pos.getY(), pos.getZ());
        return send(source, what, state);
    }

    public static int command(CommandSourceStack source, ResourceLocation id) {
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            source.sendFailure(Component.literal("No block " + id));
            return 0;
        }
        return send(source, id.toString(), BuiltInRegistries.BLOCK.get(id).defaultBlockState());
    }

    private static int send(CommandSourceStack source, String what, BlockState state) {
        RockDust rock = state.getBlockHolder().getData(ModDataMaps.ROCK_DUST);
        boolean known = rock != null && DustKinds.get(source.registryAccess(), rock.kind()) != null;
        Tool tool = null;
        if (source.getEntity() instanceof ServerPlayer player) {
            ToolModuleType type = Modules.activeType(player);
            ResourceLocation key = type == null ? null : ModRegistries.TOOL_MODULE_TYPES.getKey(type);
            tool = new Tool(type == null ? null : String.valueOf(key), Drilling.digs(type), Drilling.grindsRock(type),
                    type != null && type.takesOreWhole(), Energy.canPowerSystems(player));
        }
        lines(what, state.is(ModTags.NEEDS_DRILL), state.is(ModBlocks.ASTEROID_ORES), state.is(ModBlocks.RICH_ROCK),
                state.is(ModBlocks.ASTEROID_BLOCKS), rock, known, Config.DRILL_DUST_YIELD.get().floatValue(),
                Config.RICH_ROCK_DUST.get().floatValue(), tool)
                .forEach(line -> source.sendSuccess(() -> Component.literal(line), false));
        return 1;
    }
}
