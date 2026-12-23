package com.voidreclaimer.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.relic.RelicField;
import com.voidreclaimer.relic.Relics;
import com.voidreclaimer.relic.SignalWords;
import com.voidreclaimer.relic.WreckWake;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** {@code /void_reclaimer relic}: finding wrecks, and building one to look at; and {@code debug signalwords}, a signal's words as heard. */
final class RelicCommand {
    private static final int DEFAULT_RANGE = 8_000;
    private static final int MOST_LISTED = 6;
    private static final int BUILD_AHEAD = 40;
    /** The closenesses {@code debug signalwords} shows when given none. */
    private static final double[] WORDS_STEPS = {0.0, 0.25, 0.5, 0.75, 1.0};

    private RelicCommand() {}

    static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("relic")
                .then(Commands.literal("near")
                        .executes(ctx -> near(ctx.getSource(), DEFAULT_RANGE))
                        .then(Commands.argument("range", IntegerArgumentType.integer(1, 200_000))
                                .executes(ctx -> near(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "range")))))
                .then(Commands.literal("build")
                        .then(Commands.argument("design", ResourceLocationArgument.id())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                        Relics.designs(ctx.getSource().registryAccess()).stream().map(Relics.Entry::id), builder))
                                .executes(ctx -> build(ctx.getSource(), ResourceLocationArgument.getId(ctx, "design")))))
                .then(Commands.literal("wake").executes(ctx -> wake(ctx.getSource())));
    }

    /** How far {@code relic wake} looks for doors where no region's wreck is: a built one lies {@link #BUILD_AHEAD} blocks ahead. */
    private static final int WAKE_BUILT = 100;

    /**
     * {@code /void_reclaimer relic wake} (wreck-locked-room): wakes the wreck you are at through the game's own {@link WreckWake#wake}, once
     * for good. At none, as beside one from {@code relic build}, it opens the wreck doors near you in the loaded chunks and saves nothing.
     */
    private static int wake(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos here = BlockPos.containing(source.getPosition());
        WreckWake.Wake wake = WreckWake.wake(level, here);
        if (wake.wreck() == null) {
            int doors = WreckWake.openDoors(level, here, WAKE_BUILT, door -> true);
            source.sendSuccess(() -> Component.literal("No region's wreck here: opened " + doors + " wreck doors within " + WAKE_BUILT + " blocks, saved nothing"), false);
            return doors;
        }
        String name = wake.wreck().id().getPath();
        source.sendSuccess(() -> Component.literal(wake.first() ? name + " is awake: " + wake.doors() + " doors opened in the loaded chunks, any other opens as it loads"
                : name + " was awake already"), false);
        return wake.first() ? 1 : 0;
    }

    private static int near(CommandSourceStack source, int range) {
        ServerLevel level = source.getLevel();
        RelicField field = Relics.fieldOf(level);
        if (field == null) {
            source.sendFailure(Component.literal("No wrecks are placed in this level"));
            return 0;
        }
        Vec3 here = source.getPosition();
        List<RelicField.Spot> spots = field.near((int) here.x, (int) here.z, range);
        List<Relics.Entry> designs = Relics.designs(level);
        spots.stream().limit(MOST_LISTED).forEach(spot -> {
            Relics.Entry entry = Relics.designOf(spot, field.distance(spot.at()), designs);
            String name = entry == null ? "nothing can lie here" : entry.id().getPath() + " (" + entry.design().kind().getPath() + ")";
            int away = (int) Math.sqrt(spot.at().distToCenterSqr(here));
            String dark = (level.getData(ModAttachments.RELICS_CLEARED).has(spot.regionX(), spot.regionZ()) ? ", dark" : "")
                    + (level.getData(ModAttachments.WRECKS_AWAKE).has(spot.regionX(), spot.regionZ()) ? ", awake" : "");
            source.sendSuccess(() -> Component.literal(name + " at " + spot.at().toShortString() + ", " + away + " blocks away, "
                    + (int) field.distance(spot.at()) + " from spawn" + dark), false);
        });
        if (spots.isEmpty()) {
            source.sendFailure(Component.literal("No wreck within " + range + " blocks"));
        }
        return spots.size();
    }

    private static int build(CommandSourceStack source, ResourceLocation typed) {
        ServerLevel level = source.getLevel();
        List<Relics.Entry> designs = Relics.designs(level.registryAccess());
        // "skiff", as relic near prints it, is ours.
        ResourceLocation design = BareIds.ours(typed, id -> designs.stream().anyMatch(known -> known.id().equals(id)));
        Relics.Entry entry = designs.stream().filter(known -> known.id().equals(design)).findFirst().orElse(null);
        if (entry == null) {
            source.sendFailure(Component.literal("No design " + design));
            return 0;
        }
        Vec3 ahead = source.getPosition().add(Vec3.directionFromRotation(0f, source.getRotation().y).scale(BUILD_AHEAD));
        RelicField.Spot spot = new RelicField.Spot(0, 0, BlockPos.containing(ahead), level.getRandom().nextLong(), 0);
        List<Relics.Placed> blocks = Relics.build(level.getServer(), spot, entry);
        Relics.write(level, entry, blocks, at -> true);
        source.sendSuccess(() -> Component.literal(design.getPath() + " built at " + spot.at().toShortString() + ", " + blocks.size() + " blocks"), false);
        // Where its caches, its locked room's door and its heavy parts stand, so a look need not probe for them (relic-build-says-where).
        for (Relics.Placed mark : Relics.landmarks(entry, blocks)) {
            String name = Relics.landmarkName(entry, mark);
            Component what = name != null ? Component.literal(name)
                    : Component.literal("heavy part ").append(mark.state().getBlock().getName());
            source.sendSuccess(() -> Component.literal("  ").append(what).append(" at " + mark.at().toShortString()), false);
        }
        return 1;
    }

    /**
     * {@code /void_reclaimer debug signalwords <kind> [closeness]} (debug-signal-words): a signal kind's broken words as the Signal Map
     * shows them at that closeness (0 at the Relic Scanner's range, 1 on the wreck), through the game's own {@link SignalWords}, or at
     * five closenesses from 0 to 1 when none is given; so the words can be tuned without flying to a wreck. Read only.
     */
    static LiteralArgumentBuilder<CommandSourceStack> signalWordsNode() {
        return Commands.literal("signalwords")
                .then(Commands.argument("kind", ResourceLocationArgument.id())
                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(ctx.getSource().registryAccess()
                                .registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.RELIC_SIGNAL).keySet(), builder))
                        .executes(ctx -> signalWords(ctx.getSource(), ResourceLocationArgument.getId(ctx, "kind"), WORDS_STEPS))
                        .then(Commands.argument("closeness", DoubleArgumentType.doubleArg(0.0, 1.0))
                                .executes(ctx -> signalWords(ctx.getSource(), ResourceLocationArgument.getId(ctx, "kind"),
                                        new double[] {DoubleArgumentType.getDouble(ctx, "closeness")}))));
    }

    private static int signalWords(CommandSourceStack source, ResourceLocation typed, double[] closenesses) {
        Language language = Language.getInstance();
        // "distress" is ours.
        ResourceLocation kind = BareIds.ours(typed, id -> language.has(SignalWords.key(id)));
        String key = SignalWords.key(kind);
        if (!language.has(key)) {
            source.sendFailure(Component.literal("No words for " + kind + ": no lang line " + key));
            return 0;
        }
        String marked = language.getOrDefault(key);
        for (double closeness : closenesses) {
            String heard = SignalWords.heard(marked, closeness);
            source.sendSuccess(() -> Component.literal(kind + " at " + String.format(java.util.Locale.ROOT, "%.2f", closeness) + ": " + heard), false);
        }
        return closenesses.length;
    }
}
