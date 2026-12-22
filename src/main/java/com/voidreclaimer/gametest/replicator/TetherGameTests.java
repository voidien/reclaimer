package com.voidreclaimer.gametest.replicator;

import com.voidreclaimer.gametest.WaitSpots;
import com.voidreclaimer.Config;
import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.flight.FlightInput;
import com.voidreclaimer.flight.ThrusterFlight;
import com.voidreclaimer.gametest.TestAreas;
import com.voidreclaimer.gametest.TestPlayers;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.registry.ModBlocks;
import com.voidreclaimer.tether.Tether;
import com.voidreclaimer.tether.TetherData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Phase 4b: Tether Anchor clip, leash, recall pull and recall teleport. */
@GameTestHolder(VoidReclaimer.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TetherGameTests {
    private TetherGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void clipUnclipAndLoseAnchor(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(53_000, 80, 0);
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 2.5);
            try {
                Tether.toggleClip(player, anchor);
                TetherData data = Tether.data(player);
                helper.assertTrue(data.clipped() && data.isAnchoredAt(GlobalPos.of(space.dimension(), anchor)), "not clipped");
                Tether.toggleClip(player, anchor);
                helper.assertFalse(Tether.data(player).clipped(), "still clipped");
                helper.assertTrue(Tether.data(player).anchor().isPresent(), "recall point forgotten on unclip");

                Tether.toggleClip(player, anchor);
                space.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(Tether.data(player).anchor().isEmpty() && !Tether.data(player).clipped(), "anchor removal not noticed");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A broken anchor frees the bodies nobody is in that were clipped to it, as it frees the player: a loaded shell and a docked frame's
     * own tether, each with its recall point forgotten; a shell clipped to another anchor keeps its clip (the owner's answer of
     * 2026-11-28, {@code n1128p-anchor-removed-offline}). So are the saved copies the player's link holds, the main body's tag while
     * linked and an outbox's body clipped here, only their tether rewritten; outboxes with no tether or clipped elsewhere are left
     * (known issue {@code anchor-removed-saved-copies}).
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aBrokenAnchorFreesTheShellsAndFramesClippedToIt(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(53_400, 80, 0);
        BlockPos other = anchor.east(6);
        TestAreas.inLoadedArea(helper, anchor, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            space.setBlock(other, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 2.5);
            com.voidreclaimer.link.BodyHost shell = null;
            com.voidreclaimer.link.BodyHost kept = null;
            try {
                GlobalPos here = GlobalPos.of(space.dimension(), anchor);
                TetherData clipped = TetherData.NONE.withClip(here).withTeleportReadyAt(77L);
                TetherData elsewhere = TetherData.NONE.withClip(GlobalPos.of(space.dimension(), other));
                shell = com.voidreclaimer.link.BodyHost.spawn(space, Vec3.atCenterOf(anchor.south(4)), com.voidreclaimer.link.HostRole.SHELL,
                        com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
                kept = com.voidreclaimer.link.BodyHost.spawn(space, Vec3.atCenterOf(other.south(4)), com.voidreclaimer.link.HostRole.SHELL,
                        com.voidreclaimer.body.Bodies.preset(com.voidreclaimer.body.BuiltinBodies.DRONE), player.getUUID());
                shell.setData(ModAttachments.TETHER, clipped);
                kept.setData(ModAttachments.TETHER, elsewhere);
                // The rest of the player's link stays as it was: its known shells, an outbox, and a frame docked outside clipped elsewhere.
                com.voidreclaimer.link.LinkState.Dock outer = new com.voidreclaimer.link.LinkState.Dock(java.util.UUID.randomUUID(), 1L, 8f, 3f,
                        elsewhere.withTeleportReadyAt(55L), java.util.List.of((net.minecraft.nbt.CompoundTag) new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.LUCK, 100).save()));
                com.voidreclaimer.link.LinkState.Dock inner = new com.voidreclaimer.link.LinkState.Dock(java.util.UUID.randomUUID(), 2L, 10f, 4f,
                        clipped, java.util.List.of((net.minecraft.nbt.CompoundTag) new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.LUCK, 100).save()));
                // And the saved copies of a body it holds: the main body's tag while linked and an outbox's body clipped here (each with
                // something no mod can read beside, which must stay as saved), an outbox's body clipped elsewhere, and one with no tether.
                com.voidreclaimer.link.LinkState.Place place = new com.voidreclaimer.link.LinkState.Place(space.dimension(), Vec3.atCenterOf(anchor), 0f, 0f);
                net.minecraft.nbt.CompoundTag home = savedBody(clipped);
                net.minecraft.nbt.CompoundTag boxedHere = savedBody(clipped);
                net.minecraft.nbt.CompoundTag boxedElsewhere = savedBody(elsewhere);
                com.voidreclaimer.link.LinkState.Outbox plain = new com.voidreclaimer.link.LinkState.Outbox(java.util.UUID.randomUUID(), 3L,
                        new net.minecraft.nbt.CompoundTag(), place, false);
                com.voidreclaimer.link.LinkState.Outbox boxHere = new com.voidreclaimer.link.LinkState.Outbox(java.util.UUID.randomUUID(), 6L, boxedHere, place, true);
                com.voidreclaimer.link.LinkState.Outbox boxThere = new com.voidreclaimer.link.LinkState.Outbox(java.util.UUID.randomUUID(), 7L, boxedElsewhere, place, false);
                com.voidreclaimer.link.LinkState before = com.voidreclaimer.link.Links.state(player)
                        .withLink(new com.voidreclaimer.link.LinkState.Link(java.util.UUID.randomUUID(), 4L, home, place))
                        .withOutbox(plain).withOutbox(boxHere).withOutbox(boxThere)
                        .withDock(outer).withDock(inner);
                player.setData(ModAttachments.LINK, before);

                space.setBlock(anchor, Blocks.AIR.defaultBlockState(), 3);
                TetherData shellNow = shell.getData(ModAttachments.TETHER);
                helper.assertTrue(!shellNow.clipped() && shellNow.anchor().isEmpty() && shellNow.teleportReadyAt() == 77L,
                        "the shell clipped to the broken anchor keeps " + shellNow);
                com.voidreclaimer.link.LinkState after = com.voidreclaimer.link.Links.state(player);
                helper.assertTrue(after.docks().size() == 2 && after.docks().get(0).equals(outer), "the outer dock, clipped elsewhere, became " + after.docks());
                helper.assertTrue(after.docks().get(1).equals(inner.withFrameTether(TetherData.NONE.withTeleportReadyAt(77L))),
                        "the docked frame clipped to it keeps " + after.docks().get(1));
                TetherData homeNow = savedTether(after.link().orElseThrow().home());
                helper.assertTrue(TetherData.NONE.withTeleportReadyAt(77L).equals(homeNow), "the main body's saved tag keeps " + homeNow);
                helper.assertTrue(after.link().orElseThrow().withHome(home).equals(before.link().orElseThrow())
                        && java.util.Objects.equals(after.link().orElseThrow().home().get("items"), home.get("items")),
                        "the main body's saved tag changed past its tether: " + after.link());
                helper.assertTrue(after.outboxes().size() == 3 && after.outboxes().get(0).equals(plain) && after.outboxes().get(2).equals(boxThere),
                        "an outbox not clipped here changed: " + after.outboxes());
                TetherData boxNow = savedTether(after.outboxes().get(1).body());
                helper.assertTrue(TetherData.NONE.withTeleportReadyAt(77L).equals(boxNow)
                        && after.outboxes().get(1).withBody(boxedHere).equals(boxHere)
                        && java.util.Objects.equals(after.outboxes().get(1).body().get("items"), boxedHere.get("items")),
                        "the outbox clipped here keeps " + boxNow + " or changed past its tether: " + after.outboxes().get(1));
                helper.assertTrue(!before.shells().isEmpty() && after.shells().equals(before.shells()), "the known shells changed: " + before + " became " + after);
                helper.assertTrue(kept.getData(ModAttachments.TETHER).equals(elsewhere), "a shell clipped elsewhere lost its clip: " + kept.getData(ModAttachments.TETHER));
                helper.succeed();
            } finally {
                if (shell != null) {
                    shell.discard();
                }
                if (kept != null) {
                    kept.discard();
                }
                space.setBlock(other, Blocks.AIR.defaultBlockState(), 3);
                player.setData(ModAttachments.LINK, com.voidreclaimer.link.LinkState.NONE);
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void leashPullsBackPastItsLength(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(54_000, 80, 0);
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            double past = Config.TETHER_LENGTH.get() + 3;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5 + past, anchor.getY(), anchor.getZ() + 0.5);
            try {
                player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), anchor)));
                Vec3 velocity = ThrusterFlight.step(player, new Vec3(0.3, 0, 0), FlightInput.NONE);
                helper.assertTrue(velocity.x < 0, "leash did not pull back: " + velocity);
                // Unclipped, the same drift continues outward (dampener braking only).
                player.setData(ModAttachments.TETHER, TetherData.NONE);
                helper.assertTrue(ThrusterFlight.step(player, new Vec3(0.3, 0, 0), FlightInput.NONE).x > 0, "pulled without a tether");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void recallHoldStartsWinchThatCostsEnergyAndStopsOnArrival(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(55_000, 80, 0);
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 40.5, anchor.getY(), anchor.getZ() + 0.5);
            try {
                player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), anchor)).withClipped(false));
                Tether.setRecallHeld(player, true);
                for (int i = 0; i < Tether.PULL_HOLD_TICKS - 1; i++) {
                    player.doTick();
                }
                helper.assertFalse(Tether.data(player).recalling(), "winch started before the hold finished");
                player.doTick();
                helper.assertTrue(Tether.data(player).recalling(), "winch did not start");
                Vec3 velocity = ThrusterFlight.step(player, Vec3.ZERO, FlightInput.NONE);
                helper.assertTrue(velocity.x < 0, "winch does not pull toward the anchor: " + velocity);

                // Sunlight charging and idle drain also run; compare against a second without the winch.
                float before = player.getData(ModAttachments.ENERGY).energy();
                for (int i = 0; i < 20; i++) {
                    player.doTick();
                }
                float usedWinching = before - player.getData(ModAttachments.ENERGY).energy();
                player.setData(ModAttachments.TETHER, Tether.data(player).withRecalling(false));
                Tether.setRecallHeld(player, false);
                before = player.getData(ModAttachments.ENERGY).energy();
                for (int i = 0; i < 20; i++) {
                    player.doTick();
                }
                float usedIdle = before - player.getData(ModAttachments.ENERGY).energy();
                double winchCost = usedWinching - usedIdle;
                helper.assertTrue(Math.abs(winchCost - Config.RECALL_PULL_ENERGY.get()) < 0.3,
                        "winch cost " + winchCost + " per second, expected " + Config.RECALL_PULL_ENERGY.get());
                Tether.setRecallHeld(player, true);
                for (int i = 0; i < Tether.PULL_HOLD_TICKS; i++) {
                    player.doTick();
                }
                helper.assertTrue(Tether.data(player).recalling(), "winch did not restart");

                player.teleportTo(space, anchor.getX() + 0.5, anchor.getY() + 1, anchor.getZ() + 0.5, 0f, 0f);
                player.doTick();
                helper.assertFalse(Tether.data(player).recalling(), "winch kept pulling on arrival");

                // Releasing the key stops it immediately.
                player.teleportTo(space, anchor.getX() + 30.5, anchor.getY(), anchor.getZ() + 0.5, 0f, 0f);
                Tether.setRecallHeld(player, true);
                for (int i = 0; i < Tether.PULL_HOLD_TICKS; i++) {
                    player.doTick();
                }
                Tether.setRecallHeld(player, false);
                helper.assertFalse(Tether.data(player).recalling(), "release did not stop the winch");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /**
     * A recall hold toward a clip whose Tether Anchor is gone, in a chunk that is not loaded (broken while nobody was near, or the clip woken
     * back from a saved copy, so {@code validate} could not see it), drops the clip and never starts the winch toward empty space (known
     * issue anchor-removed-saved-copies).
     */
    @GameTest(template = "empty", timeoutTicks = 80)
    public static void aRecallHoldTowardAGoneAnchorInAnUnloadedChunkDropsTheClipAndNeverWinches(GameTestHelper helper) {
        BlockPos here = new BlockPos(55_000, 80, 9_000);
        // Within the winch's range (recallPullRange, 256) and past the test server's view distance, so its chunk is not loaded.
        BlockPos gone = here.offset(250, 0, 0);
        TestAreas.inLoadedArea(helper, here, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, here.getX() + 0.5, here.getY(), here.getZ() + 0.5);
            try {
                WaitSpots.waitsOn(helper, space, gone, "gone anchor");
                helper.assertFalse(space.isLoaded(gone), "the gone anchor's chunk is loaded, so this test does not show the unloaded case");
                player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), gone)).withClipped(false).withTeleportReadyAt(77L));
                Tether.setRecallHeld(player, true);
                for (int i = 0; i < Tether.PULL_HOLD_TICKS + 5; i++) {
                    player.doTick();
                    helper.assertFalse(Tether.data(player).recalling(), "the winch started toward an anchor that is gone, at hold tick " + (i + 1));
                }
                helper.assertTrue(Tether.data(player).equals(TetherData.NONE.withTeleportReadyAt(77L)),
                        "the clip to an anchor that is gone was kept: " + Tether.data(player));
                Tether.setRecallHeld(player, false);
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void farRecallTeleportsWithCooldown(GameTestHelper helper) {
        BlockPos anchor = new BlockPos(56_000, 80, 0);
        TestAreas.inLoadedArea(helper, anchor, 3, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            space.setBlock(anchor, ModBlocks.TETHER_ANCHOR.get().defaultBlockState(), 3);
            double far = Config.RECALL_PULL_RANGE.get() + 50;
            ServerPlayer player = TestPlayers.survivalInDeepSpace(helper, anchor.getX() + 0.5 + far, anchor.getY(), anchor.getZ() + 0.5);
            try {
                player.setData(ModAttachments.TETHER, TetherData.NONE.withClip(GlobalPos.of(space.dimension(), anchor)).withClipped(false));
                float before = player.getData(ModAttachments.ENERGY).energy();
                Tether.setRecallHeld(player, true);
                for (int i = 0; i < Tether.TELEPORT_HOLD_TICKS; i++) {
                    player.doTick();
                }
                double distance = player.position().distanceTo(Vec3.atCenterOf(anchor));
                helper.assertTrue(distance < 3, "not teleported to the anchor, " + distance + " away");
                helper.assertFalse(Tether.data(player).recalling(), "teleport started the winch");
                float used = before - player.getData(ModAttachments.ENERGY).energy();
                // Sunlight charge over the hold offsets a little of the cost.
                helper.assertTrue(used >= Config.RECALL_TELEPORT_ENERGY.get() - 1.0, "teleport cost " + used);
                Tether.setRecallHeld(player, false);

                // Immediately again: on cooldown.
                player.teleportTo(space, anchor.getX() + 0.5 + far, anchor.getY(), anchor.getZ() + 0.5, 0f, 0f);
                Tether.setRecallHeld(player, true);
                for (int i = 0; i < Tether.TELEPORT_HOLD_TICKS; i++) {
                    player.doTick();
                }
                helper.assertTrue(player.position().distanceTo(Vec3.atCenterOf(anchor)) > far - 1, "teleported during cooldown");
                helper.succeed();
            } finally {
                TestPlayers.remove(player);
            }
        });
    }

    /** A saved body's tag as far as these tests go: its tether as {@code BodySnapshot.save} writes it, and an item of a gone mod's. */
    private static net.minecraft.nbt.CompoundTag savedBody(TetherData tether) {
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.put("tether", TetherData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, tether).getOrThrow());
        net.minecraft.nbt.ListTag items = new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.CompoundTag gone = new net.minecraft.nbt.CompoundTag();
        gone.putString("id", "gone_mod:part");
        gone.putInt("count", 1);
        items.add(gone);
        tag.put("items", items);
        tag.putFloat("health", 7f);
        return tag;
    }

    /** The tether a saved body's tag keeps, or null if it keeps none it can read. */
    private static TetherData savedTether(net.minecraft.nbt.CompoundTag body) {
        net.minecraft.nbt.Tag tether = body.get("tether");
        return tether == null ? null : TetherData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tether).result().orElse(null);
    }

    /**
     * A free spot is never in fire or lava (L135, narrowed): a core's respawn, a wake and a recall put a player in the first free spot
     * beside a block, above first. Lava at the head of the spot above, the next side is taken; fire at the feet of that one, the next;
     * water is free; and with lava in every spot, there is none.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aFreeSpotIsNeverInFireOrLava(GameTestHelper helper) {
        BlockPos pos = new BlockPos(467_000, 80, 0);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Runnable clear = () -> BlockPos.betweenClosed(pos.offset(-2, -3, -2), pos.offset(2, 3, 2))
                    .forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            clear.run();
            try {
                space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                helper.assertTrue(pos.above().equals(Tether.freeSpotNear(space, pos)), "with nothing about the block, its spot is " + Tether.freeSpotNear(space, pos));
                space.setBlock(pos.above(2), Blocks.LAVA.defaultBlockState(), 3);
                helper.assertTrue(pos.north().equals(Tether.freeSpotNear(space, pos)),
                        "with lava at the head of the spot above, the spot is " + Tether.freeSpotNear(space, pos) + ", not north");
                space.setBlock(pos.north().below(), Blocks.STONE.defaultBlockState(), 3);
                space.setBlock(pos.north(), Blocks.FIRE.defaultBlockState(), 3);
                helper.assertTrue(space.getBlockState(pos.north()).is(Blocks.FIRE), "the fire went out before the test read it");
                helper.assertTrue(pos.south().equals(Tether.freeSpotNear(space, pos)),
                        "with fire at the feet of the spot north, the spot is " + Tether.freeSpotNear(space, pos) + ", not south");
                // core list says the same spot and why the sides before it were refused (n1130y-core-list-spot).
                String spotLine = Tether.spotLine(space, pos);
                helper.assertTrue(spotLine.equals("respawn spot: " + pos.south().toShortString() + " (south); refused: above (head: fluid minecraft:lava), north (feet: fire)"),
                        "core list's spot line reads: " + spotLine);
                space.setBlock(pos.south(), Blocks.WATER.defaultBlockState(), 3);
                helper.assertTrue(pos.south().equals(Tether.freeSpotNear(space, pos)),
                        "water at the feet of the spot south is free, but the spot is " + Tether.freeSpotNear(space, pos));
                for (BlockPos feet : new BlockPos[] {pos.south(), pos.above(), pos.north(), pos.east(), pos.west(), pos.below(2)}) {
                    space.setBlock(feet, Blocks.LAVA.defaultBlockState(), 3);
                }
                helper.assertTrue(Tether.freeSpotNear(space, pos) == null, "with lava in every spot, the spot is " + Tether.freeSpotNear(space, pos));
                helper.assertTrue(Tether.spotLine(space, pos).startsWith("respawn spot: NONE free; refused: above (feet: fluid minecraft:lava), north (feet: "),
                        "with lava in every spot, core list's spot line reads: " + Tether.spotLine(space, pos));
                helper.succeed();
            } finally {
                clear.run();
            }
        });
    }

    /**
     * A spot fits the body that will stand there (relief-when-boxed-2): a body over two blocks tall (0.72 by 2.16) recalled or woken beside a block under a
     * ceiling three blocks up is not set into that ceiling but beside the block, where a Mech (the size class's scale, 1.8 tall) gets the spot above; a
     * fence's top in the cell under the feet refuses the spot above for any body; and where no spot fits the body at all, it gets the
     * two-block spot, as before.
     */
    @GameTest(template = "empty", timeoutTicks = 60)
    public static void aSpotFitsTheBodyThatWillStandThere(GameTestHelper helper) {
        BlockPos pos = new BlockPos(467_000, 80, 3_000);
        TestAreas.inLoadedArea(helper, pos, 2, () -> {
            ServerLevel space = TestPlayers.deepSpace(helper);
            Runnable clear = () -> BlockPos.betweenClosed(pos.offset(-2, -4, -2), pos.offset(2, 4, 2))
                    .forEach(at -> space.setBlock(at, Blocks.AIR.defaultBlockState(), 3));
            clear.run();
            try {
                EntityDimensions tall = EntityDimensions.scalable(0.72f, 2.16f);
                EntityDimensions mech = net.minecraft.world.entity.player.Player.STANDING_DIMENSIONS.scale((float) space.registryAccess()
                        .registryOrThrow(com.voidreclaimer.api.VoidReclaimerRegistries.SIZE_CLASS).getOrThrow(com.voidreclaimer.body.BuiltinBodies.MECH_SIZE).scale());
                space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                space.setBlock(pos.above(3), Blocks.STONE.defaultBlockState(), 3);
                helper.assertTrue(pos.above().equals(Tether.freeSpotNear(space, pos, mech)), "a Mech's spot under a ceiling three blocks up is "
                        + Tether.freeSpotNear(space, pos, mech) + ", not the one above");
                helper.assertTrue(pos.north().equals(Tether.freeSpotNear(space, pos, tall)), "a tall body's spot under a ceiling three blocks up is "
                        + Tether.freeSpotNear(space, pos, tall) + ", not north, beside the block");
                space.setBlock(pos.above(3), Blocks.AIR.defaultBlockState(), 3);
                space.setBlock(pos, Blocks.OAK_FENCE.defaultBlockState(), 3);
                helper.assertTrue(pos.north().equals(Tether.freeSpotNear(space, pos, mech)), "on a fence's top, a Mech's spot is "
                        + Tether.freeSpotNear(space, pos, mech) + ", not north, clear of the fence");
                space.setBlock(pos, Blocks.STONE.defaultBlockState(), 3);
                for (BlockPos wall : new BlockPos[] {pos.above(3), pos.north(), pos.south(), pos.east(), pos.west(), pos.below(3), pos.below(2)}) {
                    space.setBlock(wall, Blocks.STONE.defaultBlockState(), 3);
                }
                helper.assertTrue(pos.above().equals(Tether.freeSpotNear(space, pos, tall)), "with no spot that fits a tall body, its spot is "
                        + Tether.freeSpotNear(space, pos, tall) + ", not the two-block one above");
                helper.succeed();
            } finally {
                clear.run();
            }
        });
    }
}
