package com.voidreclaimer.datagen;

import com.voidreclaimer.VoidReclaimer;
import com.voidreclaimer.registry.ModTags;
import java.util.concurrent.CompletableFuture;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public final class ModEntityTypeTagsProvider extends EntityTypeTagsProvider {
    public ModEntityTypeTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries, @Nullable ExistingFileHelper helper) {
        super(output, registries, VoidReclaimer.MOD_ID, helper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        // What a Gravity Generator's field pulls besides living things: loose items, XP, and blocks falling where one can stand.
        tag(ModTags.PULLED_BY_GRAVITY_FIELDS).add(EntityType.ITEM, EntityType.EXPERIENCE_ORB, EntityType.FALLING_BLOCK);
        // Kept out by default: what builds its own box (overriding makeBoundingBox, so the hold's turned box never reaches it) and would
        // stand upright on a tilted deck (known issue L37, the owner's answer n1201c-ki-never-held-three). A pack adds what its own movement
        // code must keep.
        tag(ModTags.NEVER_HELD).add(EntityType.SHULKER, EntityType.INTERACTION, EntityType.WIND_CHARGE, EntityType.BREEZE_WIND_CHARGE);
        // What climbs any wall it walks into while held in a frame, as vanilla's spiders climb the world's (known issue L38).
        tag(ModTags.HELD_WALL_CLIMBERS).add(EntityType.SPIDER, EntityType.CAVE_SPIDER);
        // What feels G-force besides living things (the owner's answer of 2026-11-13: bodies, shells, mobs and helper drones).
        tag(ModTags.FEELS_G_FORCE).add(com.voidreclaimer.registry.ModEntities.HELPER_DRONE.get());
        // What a black hole pulls besides bodies and vessels: loose items and storm rocks (the owner's answer of 2026-11-08), with XP and
        // falling blocks, as a Gravity Generator's field pulls them.
        tag(ModTags.PULLED_BY_BLACK_HOLES).add(EntityType.ITEM, EntityType.EXPERIENCE_ORB, EntityType.FALLING_BLOCK,
                com.voidreclaimer.registry.ModEntities.DEBRIS_ROCK.get());
        // What a black hole's edge leaves alone: the parts of a build, the Helm's seat (its ship's crossing decides), and a cargo crate,
        // whose railgun rows a removal would leave behind (railgun/CLAUDE.md).
        tag(ModTags.BLACK_HOLE_IGNORES).add(EntityType.MARKER, EntityType.BLOCK_DISPLAY, EntityType.ITEM_DISPLAY, EntityType.TEXT_DISPLAY,
                EntityType.INTERACTION, com.voidreclaimer.registry.ModEntities.HELM_SEAT.get(), com.voidreclaimer.registry.ModEntities.CARGO_CRATE.get());
        // What a vessel's jump leaves where it is, though inside the hull's box: what is fixed to world blocks, the parts of a build, and the
        // Helm's seat, which goes with its Helm (jump drive PR 4a review).
        tag(ModTags.JUMP_IGNORES).add(EntityType.ITEM_FRAME, EntityType.GLOW_ITEM_FRAME, EntityType.PAINTING, EntityType.LEASH_KNOT,
                        EntityType.MARKER, EntityType.BLOCK_DISPLAY, EntityType.ITEM_DISPLAY, EntityType.TEXT_DISPLAY, EntityType.INTERACTION,
                        com.voidreclaimer.registry.ModEntities.HELM_SEAT.get())
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "super_glue"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "contraption"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "stationary_contraption"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "gantry_contraption"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "carriage_contraption"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "seat"))
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "crafting_blueprint"));
    }
}
