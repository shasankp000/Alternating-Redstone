package net.shasankp000.blocks;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockEntityProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.shasankp000.blockentity.InverterBlockEntity;
import net.shasankp000.core.ACNetworkManager;
import net.shasankp000.core.ACSignal;

public class InverterBlock extends Block implements BlockEntityProvider {
    public static final MapCodec<InverterBlock> CODEC = createCodec(InverterBlock::new);

    public InverterBlock(Settings settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> getCodec() {
        return CODEC;
    }

    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new InverterBlockEntity(pos, state);
    }

    @Override
    protected void neighborUpdate(BlockState state, World world, BlockPos pos, net.minecraft.block.Block sourceBlock, BlockPos sourcePos, boolean notify) {
        super.neighborUpdate(state, world, pos, sourceBlock, sourcePos, notify);
        if (world.isClient()) {
            return;
        }

        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof InverterBlockEntity inverter) {
            int power = world.getReceivedRedstonePower(pos);
            inverter.setInputPower(power);
            if (world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
                ACNetworkManager.getInstance(serverWorld).updateSourceSignal(
                    serverWorld,
                    pos,
                    new ACSignal(inverter.getAmplitude(), inverter.getPhase(), inverter.getFrequency())
                );
            }
        }
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, net.minecraft.entity.LivingEntity placer, net.minecraft.item.ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (!world.isClient() && world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            BlockEntity be = world.getBlockEntity(pos);
            if (be instanceof InverterBlockEntity inverter) {
                ACNetworkManager.getInstance(serverWorld).registerNode(serverWorld, pos, true);
                ACNetworkManager.getInstance(serverWorld).updateSourceSignal(
                    serverWorld,
                    pos,
                    new ACSignal(inverter.getAmplitude(), inverter.getPhase(), inverter.getFrequency())
                );
            }
        }
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient() && world instanceof net.minecraft.server.world.ServerWorld serverWorld) {
            ACNetworkManager.getInstance(serverWorld).removeNode(pos);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    @Override
    protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (world.isClient()) {
            return ActionResult.SUCCESS;
        }

        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof InverterBlockEntity inverter) {
            player.sendMessage(net.minecraft.text.Text.literal(
                String.format("Inverter | Input: %d | A: %.2f | f: %.2fHz | phi: %.2f", inverter.getInputPower(), inverter.getAmplitude(), inverter.getFrequency(), inverter.getPhase())
            ).formatted(Formatting.AQUA), true);
        }
        return ActionResult.SUCCESS;
    }
}
