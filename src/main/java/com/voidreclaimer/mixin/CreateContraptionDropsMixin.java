package com.voidreclaimer.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.api.contraption.storage.item.MountedItemStorage;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.MountedStorageManager;
import com.voidreclaimer.hull.DropsWhole;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A contraption that stops with a block of it where an unbreakable one stands (it breaks any other to make room) drops that block with no block entity, though it has the saved one at hand: a
 * Carved Block came out with no pieces and a Cover Frame without its cover. Those that ask for it ({@link DropsWhole}) get theirs back here.
 */
@Mixin(Contraption.class)
abstract class CreateContraptionDropsMixin {
    @Shadow
    protected MountedStorageManager storage;

    @WrapOperation(method = "addBlocksToWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V"))
    private void void_reclaimer$dropWhole(BlockState state, LevelAccessor level, BlockPos pos, BlockEntity entity, Operation<Void> original,
            @Local StructureTemplate.StructureBlockInfo info) {
        BlockEntity rode = entity == null && level instanceof ServerLevel server ? DropsWhole.read(state, pos, info.nbt(), server.registryAccess()) : null;
        if (rode == null) {
            original.call(state, level, pos, entity);
            return;
        }
        ServerLevel server = (ServerLevel) level;
        rode.setLevel(server); // the loot reads what it can't read by the level's registries
        MountedItemStorage carried = storage.getAllItemStorages().get(info.pos());
        if (carried != null) {
            ((DropsWhole) rode).carried(carried);
        }
        original.call(state, level, pos, rode);
        ((DropsWhole) rode).dropBeside(stack -> Block.popResource(server, pos, stack));
    }
}
