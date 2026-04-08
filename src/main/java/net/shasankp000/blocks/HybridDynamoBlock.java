package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.shasankp000.blockentity.HybridDynamoBlockEntity;
import net.shasankp000.registry.ModBlockEntities;

public class HybridDynamoBlock extends Block implements BlockEntityProvider {
    public static final MapCodec<HybridDynamoBlock> CODEC = createCodec(HybridDynamoBlock::new);

    public HybridDynamoBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new HybridDynamoBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        if (world.isClient()) {
            return null;
        }
        return validateTicker(type, ModBlockEntities.HYBRID_DYNAMO_BLOCK_ENTITY, (world1, pos, state1, be) -> {
            if (world1 instanceof net.minecraft.server.world.ServerWorld serverWorld) {
                HybridDynamoBlockEntity.tick(serverWorld, pos, state1, be);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static <A extends BlockEntity, B extends BlockEntity> BlockEntityTicker<A> validateTicker(
        BlockEntityType<A> givenType,
        BlockEntityType<B> expectedType,
        BlockEntityTicker<? super B> ticker
    ) {
        return expectedType == givenType ? (BlockEntityTicker<A>) ticker : null;
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient()) {
            return ActionResult.SUCCESS;
        }

        if (world.getBlockEntity(pos) instanceof HybridDynamoBlockEntity be) {
            String message = String.format(
                "Hybrid Dynamo | Mode: %s | FE: %d/%d | FE/t: %d | Heat: %.2f (%s) | Cooling: %s | Eff: %d%%",
                be.getMode().name(),
                be.getStoredEnergy(),
                be.getCapacity(),
                be.getLastGeneratedFePerTick(),
                be.getHeat(),
                be.getHeatZone().name(),
                be.isCoolerActive() ? "COOLER_ACTIVE" : "PASSIVE",
                (int) Math.round(be.getEfficiency() * 100.0)
            );
            player.sendMessage(net.minecraft.text.Text.literal(message).formatted(Formatting.AQUA), true);
        }

        return ActionResult.SUCCESS;
    }
}
